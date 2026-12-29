package su.nightexpress.sunlight.moduleImpl.economy.data;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.bukkit.Bukkit;
import su.nightexpress.sunlight.data.serialize.EnumSetSerializer;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.nightcore.db.config.DatabaseType;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public class EconomyDataManager {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(EnumSet.class, new EnumSetSerializer())
            .disableHtmlEscaping()
            .create();

    private final EconomyModule module;
    private final DataHandler dataHandler;

    // Caches (currencies/banks are small and fully cached; accounts are cached by
    // id and also fully preloaded for compat).
    private final Map<String, Currency> currencies = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerAccount> accounts = new ConcurrentHashMap<>();
    private final Map<UUID, BankAccount> banks = new ConcurrentHashMap<>();

    // Caffeine caches for expensive read endpoints (bounded + TTL + automatic
    // eviction).
    private final Cache<String, Object> queryCache = Caffeine.newBuilder()
            .maximumSize(4_000)
            .expireAfterWrite(Duration.ofSeconds(30))
            .build();
    private final Cache<String, List<Map.Entry<UUID, BigDecimal>>> baltopCache;

    private volatile Currency primaryCurrency;
    private volatile boolean active = false;

    public EconomyDataManager(final EconomyModule module, final DataHandler dataHandler) {
        this.module = module;
        this.dataHandler = dataHandler;
        final int baltopTtl = Math.max(30, module.settings().baltopRefreshInterval());
        this.baltopCache = Caffeine.newBuilder()
                .maximumSize(256)
                .expireAfterWrite(Duration.ofSeconds(baltopTtl))
                .build();
        this.active = true;

        this.initSchema();
        this.loadCurrencies();
        this.loadBanks();
        this.loadAccounts();
    }

    public void shutdown() {
        try {
            // Sync shutdown boundary: flush pending saves before disabling the manager.
            this.saveAccounts(true).join();
        } catch (final Throwable ignored) {
        }
        try {
            // Sync shutdown boundary: flush pending saves before disabling the manager.
            this.saveBanks(true).join();
        } catch (final Throwable ignored) {
        }
        this.active = false;
        this.flushQueryCache();
    }

    private boolean isInactive() {
        return !this.active;
    }

    // -------------------------
    // Currencies
    // -------------------------

    public void loadCurrencies() {
        final List<Currency> list = this.callDb(c -> this.queryList(c,
                "SELECT payload FROM eco_currencies",
                null,
                rs -> fromJson(rs.getString("payload"), Currency.class)));

        this.currencies.clear();
        Currency primary = null;
        for (final Currency currency : list) {
            if (currency == null || currency.id() == null || currency.id().isBlank()) {
                continue;
            }
            currency.sanitize(module);
            this.currencies.put(currency.id(), currency);
            if (currency.isPrimary()) {
                if (primary != null) {
                    primary.setPrimary(false);
                }
                primary = currency;
            }
        }
        this.primaryCurrency = primary;
        this.remapLoadedAccountCurrencies();
        this.remapLoadedBankCurrencies();
        this.flushQueryCache();
    }

    public CompletableFuture<Void> saveCurrencies() {
        return CompletableFuture.allOf(this.currencies.values().stream()
                .map(this::upsertCurrency)
                .toArray(CompletableFuture[]::new));
    }

    public CompletableFuture<Void> upsertCurrency(final Currency currency) {
        if (currency == null || this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        currency.sanitize(module);
        this.currencies.put(currency.id(), currency);
        if (currency.isPrimary()) {
            if (this.primaryCurrency != null && !this.primaryCurrency.id().equals(currency.id())) {
                this.primaryCurrency.setPrimary(false);
            }
            this.primaryCurrency = currency;
        }
        this.remapLoadedAccountCurrencies();
        this.remapLoadedBankCurrencies();
        this.flushQueryCache();
        final String payload = toJson(currency);
        final long now = System.currentTimeMillis();
        return this.dataHandler.runDb(c -> this.upsertCurrencyRow(c, currency.id(), payload, now));
    }

    public CompletableFuture<Void> deleteCurrency(final Currency currency) {
        if (currency == null) {
            return CompletableFuture.completedFuture(null);
        }
        this.currencies.remove(currency.id());
        if (this.primaryCurrency != null && this.primaryCurrency.id().equals(currency.id())) {
            this.primaryCurrency = null;
        }
        this.flushQueryCache();
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(c -> this.executeUpdate(c,
                "DELETE FROM eco_currencies WHERE currency_id=?",
                ps -> ps.setString(1, currency.id())));
    }

    private void upsertCurrencyRow(final Connection c, final String id, final String payload, final long now)
            throws SQLException {
        final String sql = (this.dataHandler.databaseType() == DatabaseType.MYSQL)
                ? "INSERT INTO eco_currencies(currency_id,payload,updated_at,version) VALUES(?,?,?,1) " +
                        "ON DUPLICATE KEY UPDATE payload=VALUES(payload), updated_at=VALUES(updated_at), version=version+1"
                : "INSERT INTO eco_currencies(currency_id,payload,updated_at,version) VALUES(?,?,?,1) " +
                        "ON CONFLICT(currency_id) DO UPDATE SET payload=excluded.payload, updated_at=excluded.updated_at, version=eco_currencies.version+1";
        this.executeUpdate(c, sql, ps -> {
            ps.setString(1, id);
            ps.setString(2, payload);
            ps.setLong(3, now);
        });
    }

    // -------------------------
    // Accounts
    // -------------------------

    public void loadAccounts() {
        final List<PlayerAccount> list = this.callDb(this::loadAllAccounts);
        this.accounts.clear();
        for (final PlayerAccount acc : list) {
            if (acc != null && acc.id() != null) {
                this.accounts.put(acc.id(), acc);
            }
        }
        this.flushQueryCache();
    }

    private List<PlayerAccount> loadAllAccounts(final Connection c) throws SQLException {
        final List<AccountRow> rows = this.queryList(c,
                "SELECT player_id,name,payload,version FROM eco_accounts",
                null,
                rs -> new AccountRow(rs.getString("player_id"), rs.getString("name"), rs.getString("payload"),
                        rs.getLong("version")));

        final Map<String, Map<String, BigDecimal>> balances = this.loadBalanceMap(c, "eco_account_balances",
                "account_id");
        final List<PlayerAccount> out = new ArrayList<>(rows.size());
        for (final AccountRow row : rows) {
            final PlayerAccount account = fromJson(row.payload(), PlayerAccount.class);
            if (account == null || account.id() == null) {
                continue;
            }
            if (account.name() == null || account.name().isBlank()) {
                account.setName(row.name());
                account.markClean();
            }
            account.setStorageVersion(row.version());
            this.applyBalances(account, balances.get(row.playerId()));
            account.pruneOldDaily();
            account.markClean();
            out.add(account);
        }
        return out;
    }

    public CompletableFuture<Void> saveAccounts(final boolean onlyDirty) {
        final List<PlayerAccount> snapshot = new ArrayList<>();
        final Map<UUID, Long> mutationSnapshots = new LinkedHashMap<>();
        for (final PlayerAccount acc : this.accounts.values()) {
            if (acc == null || (onlyDirty && !acc.isDirty())) {
                continue;
            }
            snapshot.add(acc);
            mutationSnapshots.put(acc.id(), acc.mutationVersion());
        }
        if (snapshot.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(c -> this.inTransaction(c, conn -> {
            for (final PlayerAccount acc : snapshot) {
                this.upsertAccountRow(conn, acc);
            }
        })).whenComplete((v, ex) -> {
            if (ex != null) {
                snapshot.forEach(PlayerAccount::markDirty);
                this.module.plugin().warn("[Economy] Failed to batch-save accounts: " + ex.getMessage());
            } else {
                for (final PlayerAccount acc : snapshot) {
                    final Long snap = mutationSnapshots.get(acc.id());
                    if (snap != null) {
                        acc.markCleanIfUnchanged(snap);
                    }
                }
                this.baltopCache.invalidateAll();
            }
        });
    }

    public CompletableFuture<Void> upsertAccount(final PlayerAccount account) {
        return this.saveAccount(account);
    }

    public CompletableFuture<Void> saveAccount(final PlayerAccount account) {
        if (account == null || this.isInactive()) {
            if (account != null && this.isInactive()) {
                account.markDirty();
            }
            return CompletableFuture.completedFuture(null);
        }
        final long expectedVersion = account.storageVersion();
        final long mutationSnapshot = account.mutationVersion();
        final String payload = toJson(account);
        final String name = account.name();
        final UUID id = account.id();
        final Map<String, BigDecimal> balancesSnapshot = snapshotBalances(account);
        return this.dataHandler.runDb(c -> this.inTransaction(c, conn -> {
            this.upsertAccountRow(conn, id, name, payload, expectedVersion, balancesSnapshot, account);
        })).whenComplete((v, ex) -> {
            if (ex != null) {
                account.markDirty();
                this.module.plugin().warn("[Economy] Failed to save account " + id + ": " + ex.getMessage());
            } else {
                account.markCleanIfUnchanged(mutationSnapshot);
                this.baltopCache.invalidateAll();
            }
        });
    }

    private void upsertAccountRow(final Connection c, final PlayerAccount account) throws SQLException {
        final long expectedVersion = account.storageVersion();
        final String payload = toJson(account);
        this.upsertAccountRow(c, account.id(), account.name(), payload, expectedVersion, snapshotBalances(account),
                account);
    }

    private void upsertAccountRow(final Connection c, final UUID id, final String name, final String payload,
            final long expectedVersion, final Map<String, BigDecimal> balances, final PlayerAccount account)
            throws SQLException {
        final long now = System.currentTimeMillis();
        final String sql = (this.dataHandler.databaseType() == DatabaseType.MYSQL)
                ? "INSERT INTO eco_accounts(player_id,name,payload,updated_at,version) VALUES(?,?,?,?,1) " +
                        "ON DUPLICATE KEY UPDATE name=VALUES(name), payload=VALUES(payload), updated_at=VALUES(updated_at), version=version+1"
                : "INSERT INTO eco_accounts(player_id,name,payload,updated_at,version) VALUES(?,?,?,?,1) " +
                        "ON CONFLICT(player_id) DO UPDATE SET name=excluded.name, payload=excluded.payload, updated_at=excluded.updated_at, version=eco_accounts.version+1";
        this.executeUpdate(c, sql, ps -> {
            ps.setString(1, id.toString());
            ps.setString(2, safeName(name));
            ps.setString(3, payload);
            ps.setLong(4, now);
        });
        this.replaceBalances(c, "eco_account_balances", "account_id", id.toString(), balances);
        account.setStorageVersion(expectedVersion + 1);
    }

    public CompletableFuture<Void> deleteAccount(final PlayerAccount account) {
        if (account == null) {
            return CompletableFuture.completedFuture(null);
        }
        this.accounts.remove(account.id());
        this.flushQueryCache();
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        final String id = account.id().toString();
        return this.dataHandler.runDb(c -> this.inTransaction(c, conn -> {
            this.executeUpdate(conn, "DELETE FROM eco_account_balances WHERE account_id=?",
                    ps -> ps.setString(1, id));
            this.executeUpdate(conn, "DELETE FROM eco_accounts WHERE player_id=?", ps -> ps.setString(1, id));
        }));
    }

    public PlayerAccount getOrCreateAccount(final UUID id, final String name) {
        final PlayerAccount existing = this.accounts.get(id);
        if (existing != null) {
            this.refreshName(existing, name);
            return existing;
        }

        synchronized (this.accountLock(id)) {
            final PlayerAccount again = this.accounts.get(id);
            if (again != null) {
                this.refreshName(again, name);
                return again;
            }

            final PlayerAccount loaded = this.callDb(c -> this.loadAccount(c, id));
            if (loaded != null) {
                this.accounts.put(id, loaded);
                this.refreshName(loaded, name);
                return loaded;
            }

            final PlayerAccount created = new PlayerAccount(id, name);
            for (final Currency ccy : this.currencies.values()) {
                created.setBalance(ccy, ccy.startBalance());
            }
            created.markDirty();
            this.accounts.put(id, created);
            this.saveAccount(created);
            return created;
        }
    }

    private PlayerAccount loadAccount(final Connection c, final UUID id) throws SQLException {
        final AccountRow row = this.queryOne(c,
                "SELECT player_id,name,payload,version FROM eco_accounts WHERE player_id=?",
                ps -> ps.setString(1, id.toString()),
                rs -> new AccountRow(rs.getString("player_id"), rs.getString("name"), rs.getString("payload"),
                        rs.getLong("version")));
        if (row == null) {
            return null;
        }
        final PlayerAccount account = fromJson(row.payload(), PlayerAccount.class);
        if (account == null || account.id() == null) {
            return null;
        }
        if (account.name() == null || account.name().isBlank()) {
            account.setName(row.name());
        }
        account.setStorageVersion(row.version());
        final Map<String, BigDecimal> balances = this.loadBalancesFor(c, "eco_account_balances", "account_id",
                id.toString());
        this.applyBalances(account, balances);
        account.pruneOldDaily();
        account.markClean();
        return account;
    }

    private void refreshName(final PlayerAccount account, final String name) {
        if (name != null && !name.isBlank() && !name.equals(account.name())) {
            account.setName(name);
            this.saveAccount(account);
        }
    }

    private Object accountLock(final UUID id) {
        // striped lock to avoid global contention while keeping per-account creation
        // safe
        return this.accountLocks[Math.floorMod(id.hashCode(), this.accountLocks.length)];
    }

    private final Object[] accountLocks = createLocks(64);

    private static Object[] createLocks(final int size) {
        final Object[] locks = new Object[size];
        for (int i = 0; i < size; i++) {
            locks[i] = new Object();
        }
        return locks;
    }

    // -------------------------
    // Banks
    // -------------------------

    public void loadBanks() {
        final List<BankAccount> list = this.callDb(this::loadAllBanks);
        this.banks.clear();
        for (final BankAccount bank : list) {
            if (bank != null && bank.id() != null) {
                this.banks.put(bank.id(), bank);
            }
        }
        this.flushQueryCache();
    }

    private List<BankAccount> loadAllBanks(final Connection c) throws SQLException {
        final List<BankRow> rows = this.queryList(c,
                "SELECT bank_id,owner_id,name,type,payload,version FROM eco_banks",
                null,
                rs -> new BankRow(rs.getString("bank_id"), rs.getString("owner_id"), rs.getString("name"),
                        rs.getString("type"), rs.getString("payload"), rs.getLong("version")));
        final Map<String, Map<String, BigDecimal>> balances = this.loadBalanceMap(c, "eco_bank_balances", "bank_id");
        final List<BankAccount> out = new ArrayList<>(rows.size());
        for (final BankRow row : rows) {
            final BankAccount bank = fromJson(row.payload(), BankAccount.class);
            if (bank == null || bank.id() == null) {
                continue;
            }
            bank.setStorageVersion(row.version());
            this.applyBalances(bank, balances.get(row.bankId()));
            bank.pruneExpired();
            bank.markClean();
            out.add(bank);
        }
        return out;
    }

    public CompletableFuture<Void> saveBanks(final boolean onlyDirty) {
        final List<BankAccount> snapshot = new ArrayList<>();
        final Map<UUID, Long> mutationSnapshots = new LinkedHashMap<>();
        for (final BankAccount bank : this.banks.values()) {
            if (bank == null || (onlyDirty && !bank.isDirty())) {
                continue;
            }
            snapshot.add(bank);
            mutationSnapshots.put(bank.id(), bank.mutationVersion());
        }
        if (snapshot.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(c -> this.inTransaction(c, conn -> {
            for (final BankAccount bank : snapshot) {
                this.upsertBankRow(conn, bank);
            }
        })).whenComplete((v, ex) -> {
            if (ex != null) {
                snapshot.forEach(BankAccount::markDirty);
                this.module.plugin().warn("[Economy] Failed to batch-save banks: " + ex.getMessage());
            } else {
                for (final BankAccount bank : snapshot) {
                    final Long snap = mutationSnapshots.get(bank.id());
                    if (snap != null) {
                        bank.markCleanIfUnchanged(snap);
                    }
                }
            }
        });
    }

    public CompletableFuture<Void> upsertBank(final BankAccount bank) {
        return this.saveBank(bank);
    }

    public CompletableFuture<Void> saveBank(final BankAccount bank) {
        if (bank == null || this.isInactive()) {
            if (bank != null && this.isInactive()) {
                bank.markDirty();
            }
            return CompletableFuture.completedFuture(null);
        }
        final long expectedVersion = bank.storageVersion();
        final long mutationSnapshot = bank.mutationVersion();
        final String payload = toJson(bank);
        final Map<String, BigDecimal> balancesSnapshot = snapshotBalances(bank);
        return this.dataHandler.runDb(c -> this.inTransaction(c, conn -> {
            this.upsertBankRow(conn, bank, expectedVersion, payload, balancesSnapshot);
        })).whenComplete((v, ex) -> {
            if (ex != null) {
                bank.markDirty();
                this.module.plugin().warn("[Economy] Failed to save bank " + bank.id() + ": " + ex.getMessage());
            } else {
                bank.markCleanIfUnchanged(mutationSnapshot);
            }
        });
    }

    private void upsertBankRow(final Connection c, final BankAccount bank) throws SQLException {
        this.upsertBankRow(c, bank, bank.storageVersion(), toJson(bank), snapshotBalances(bank));
    }

    private void upsertBankRow(final Connection c, final BankAccount bank, final long expectedVersion,
            final String payload, final Map<String, BigDecimal> balances) throws SQLException {
        final long now = System.currentTimeMillis();
        final String sql = (this.dataHandler.databaseType() == DatabaseType.MYSQL)
                ? "INSERT INTO eco_banks(bank_id,owner_id,name,type,payload,updated_at,version) VALUES(?,?,?,?,?,?,1) "
                        +
                        "ON DUPLICATE KEY UPDATE owner_id=VALUES(owner_id), name=VALUES(name), type=VALUES(type), payload=VALUES(payload), updated_at=VALUES(updated_at), version=version+1"
                : "INSERT INTO eco_banks(bank_id,owner_id,name,type,payload,updated_at,version) VALUES(?,?,?,?,?,?,1) "
                        +
                        "ON CONFLICT(bank_id) DO UPDATE SET owner_id=excluded.owner_id, name=excluded.name, type=excluded.type, payload=excluded.payload, updated_at=excluded.updated_at, version=eco_banks.version+1";
        this.executeUpdate(c, sql, ps -> {
            ps.setString(1, bank.id().toString());
            ps.setString(2, bank.ownerId() == null ? "" : bank.ownerId().toString());
            ps.setString(3, safeName(bank.name()));
            ps.setString(4, bank.type() == null ? "PERSONAL" : bank.type().name());
            ps.setString(5, payload);
            ps.setLong(6, now);
        });
        this.replaceBalances(c, "eco_bank_balances", "bank_id", bank.id().toString(), balances);
        bank.setStorageVersion(expectedVersion + 1);
    }

    public CompletableFuture<Void> deleteBank(final BankAccount bank) {
        if (bank == null) {
            return CompletableFuture.completedFuture(null);
        }
        this.banks.remove(bank.id());
        this.flushQueryCache();
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        final String id = bank.id().toString();
        return this.dataHandler.runDb(c -> this.inTransaction(c, conn -> {
            this.executeUpdate(conn, "DELETE FROM eco_bank_balances WHERE bank_id=?", ps -> ps.setString(1, id));
            this.executeUpdate(conn, "DELETE FROM eco_banks WHERE bank_id=?", ps -> ps.setString(1, id));
        }));
    }

    // -------------------------
    // Transactions (append-only, paged)
    // -------------------------

    public CompletableFuture<Void> insertTransaction(final TransactionRecord record) {
        if (record == null || this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(c -> this.insertTransactionRow(c, record))
                .whenComplete((v, ex) -> {
                    if (ex != null) {
                        this.module.plugin()
                                .warn("[Economy] Failed to insert transaction " + record.id() + ": " + ex.getMessage());
                    } else {
                        // Invalidate lightweight tx caches; baltop has its own TTL.
                        this.queryCache.asMap().keySet().removeIf(k -> k.startsWith("tx:"));
                    }
                });
    }

    private void insertTransactionRow(final Connection c, final TransactionRecord record) throws SQLException {
        final String sql = "INSERT INTO eco_transactions(tx_id,ts,server,type,currency_id,from_id,from_name,to_id,to_name,gross,fee,tax,net,note) "
                +
                "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        this.executeUpdate(c, sql, ps -> {
            ps.setString(1, record.id().toString());
            ps.setLong(2, record.timestamp() == null ? 0L : record.timestamp().toEpochMilli());
            ps.setString(3, safe(record.server()));
            ps.setString(4, record.type() == null ? TransactionType.OTHER.name() : record.type().name());
            ps.setString(5, safe(record.currencyId()));
            ps.setString(6, record.fromId() == null ? null : record.fromId().toString());
            ps.setString(7, safe(record.fromName()));
            ps.setString(8, record.toId() == null ? null : record.toId().toString());
            ps.setString(9, safe(record.toName()));
            ps.setBigDecimal(10, decimal(record.gross()));
            ps.setBigDecimal(11, decimal(record.fee()));
            ps.setBigDecimal(12, decimal(record.tax()));
            ps.setBigDecimal(13, decimal(record.net()));
            ps.setString(14, record.note() == null ? "" : record.note());
        });
    }

    public List<TransactionRecord> getPlayerTransactions(final UUID playerId) {
        if (playerId == null) {
            return List.of();
        }
        final String key = "tx:player:" + playerId;
        return this.queryCached(key, 5, TimeUnit.SECONDS, () -> this.callDb(c -> this.queryList(c,
                "SELECT * FROM eco_transactions WHERE from_id=? OR to_id=? ORDER BY ts DESC LIMIT 500",
                ps -> {
                    final String id = playerId.toString();
                    ps.setString(1, id);
                    ps.setString(2, id);
                },
                this::mapTransaction)));
    }

    public List<TransactionRecord> getAllTransactions() {
        return this.callDb(c -> this.queryList(c,
                "SELECT * FROM eco_transactions ORDER BY ts DESC LIMIT 5000",
                null,
                this::mapTransaction));
    }

    public List<TransactionRecord> queryTransactions(final TransactionQuery query, final int limit, final int offset) {
        final String key = "tx:q:" + (query == null ? "all" : query.cacheKey()) + ":" + limit + ":" + offset;
        return this.queryCached(key, 30, TimeUnit.SECONDS, () -> {
            final SqlQuery built = buildTransactionQuery("SELECT * FROM eco_transactions", query,
                    " ORDER BY ts DESC LIMIT ? OFFSET ?", limit, offset);
            return this.callDb(c -> this.queryList(c, built.sql(), built.binder(), this::mapTransaction));
        });
    }

    public int countTransactions(final TransactionQuery query) {
        final String key = "tx:count:" + (query == null ? "all" : query.cacheKey());
        return this.queryCached(key, 30, TimeUnit.SECONDS, () -> {
            final SqlQuery built = buildTransactionQuery("SELECT COUNT(*) AS cnt FROM eco_transactions", query, "",
                    null,
                    null);
            final Integer count = this.callDb(c -> this.queryOne(c, built.sql(), built.binder(), rs -> rs.getInt("cnt")));
            return count == null ? 0 : count;
        });
    }

    public void purgeTransactionsOlderThan(final long olderThanEpochMs) {
        if (olderThanEpochMs <= 0L) {
            return;
        }
        this.runDbSync(c -> this.executeUpdate(c,
                "DELETE FROM eco_transactions WHERE ts < ?",
                ps -> ps.setLong(1, olderThanEpochMs)));
        this.flushQueryCache();
    }

    // Binder helper for dynamic WHERE building.
    private interface Binder {
        void bind(PreparedStatement ps, int index) throws SQLException;
    }

    private record SqlQuery(String sql, List<Binder> binders, Integer limit, Integer offset) {
        SqlConsumer<PreparedStatement> binder() {
            return ps -> {
                int i = 1;
                for (final Binder b : binders) {
                    b.bind(ps, i++);
                }
                if (limit != null) {
                    ps.setInt(i++, limit);
                }
                if (offset != null) {
                    ps.setInt(i, offset);
                }
            };
        }
    }

    private static SqlQuery buildTransactionQuery(final String select, final TransactionQuery q, final String suffix,
            final Integer limit, final Integer offset) {
        final StringBuilder sql = new StringBuilder(select);
        final List<Binder> binders = new ArrayList<>();
        final List<String> where = new ArrayList<>();
        if (q != null) {
            if (q.owner() != null) {
                where.add("(from_id=? OR to_id=?)");
                final String id = q.owner().toString();
                binders.add((ps, i) -> ps.setString(i, id));
                binders.add((ps, i) -> ps.setString(i, id));
            }
            if (q.fromId() != null) {
                where.add("from_id=?");
                final String id = q.fromId().toString();
                binders.add((ps, i) -> ps.setString(i, id));
            }
            if (q.toId() != null) {
                where.add("to_id=?");
                final String id = q.toId().toString();
                binders.add((ps, i) -> ps.setString(i, id));
            }
            if (q.currencyId() != null && !q.currencyId().isBlank()) {
                where.add("currency_id=?");
                final String cur = q.currencyId();
                binders.add((ps, i) -> ps.setString(i, cur));
            }
            if (q.type() != null) {
                where.add("type=?");
                final String type = q.type().name();
                binders.add((ps, i) -> ps.setString(i, type));
            }
            if (q.bankOnly()) {
                where.add("type IN ('BANK_DEPOSIT','BANK_WITHDRAW')");
            }
            if (q.fromTs() != null) {
                final long fromTs = q.fromTs();
                where.add("ts>=?");
                binders.add((ps, i) -> ps.setLong(i, fromTs));
            }
            if (q.toTs() != null) {
                final long toTs = q.toTs();
                where.add("ts<=?");
                binders.add((ps, i) -> ps.setLong(i, toTs));
            }
        }
        if (!where.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", where));
        }
        sql.append(suffix);
        return new SqlQuery(sql.toString(), binders, limit, offset);
    }

    private TransactionRecord mapTransaction(final ResultSet rs) throws SQLException {
        final UUID id = parseUuid(rs.getString("tx_id"));
        if (id == null) {
            return null;
        }
        final long ts = rs.getLong("ts");
        return new TransactionRecord(
                id,
                ts > 0L ? Instant.ofEpochMilli(ts) : Instant.EPOCH,
                safe(rs.getString("server")),
                parseType(rs.getString("type")),
                safe(rs.getString("currency_id")),
                parseUuid(rs.getString("from_id")),
                safe(rs.getString("from_name")),
                parseUuid(rs.getString("to_id")),
                safe(rs.getString("to_name")),
                decimalOrZero(rs.getBigDecimal("gross")),
                decimalOrZero(rs.getBigDecimal("fee")),
                decimalOrZero(rs.getBigDecimal("tax")),
                decimalOrZero(rs.getBigDecimal("net")),
                safe(rs.getString("note")));
    }

    // -------------------------
    // Baltop (SQL-backed, cached)
    // -------------------------

    public List<Map.Entry<UUID, BigDecimal>> topBalances(final Currency currency, final int limit) {
        if (currency == null) {
            return List.of();
        }
        final int lim = Math.max(1, limit);
        final String key = currency.id().toLowerCase(Locale.ROOT) + ":" + lim;
        final List<Map.Entry<UUID, BigDecimal>> cached = this.baltopCache.getIfPresent(key);
        if (cached != null) {
            return cached;
        }
        final List<Map.Entry<UUID, BigDecimal>> computed = this.callDb(c -> {
            final List<Map.Entry<UUID, BigDecimal>> out = new ArrayList<>();
            final String sql = "SELECT b.account_id, b.amount FROM eco_account_balances b " +
                    "INNER JOIN eco_accounts a ON a.player_id = b.account_id " +
                    "WHERE b.currency_id=? " +
                    "ORDER BY b.amount DESC LIMIT ?";
            final List<AccountBalanceRow> rows = this.queryList(c, sql, ps -> {
                ps.setString(1, currency.id());
                ps.setInt(2, Math.max(lim * 3, lim)); // overfetch; filter hidden/frozen in memory
            }, rs -> new AccountBalanceRow(rs.getString("account_id"), decimalOrZero(rs.getBigDecimal("amount"))));

            for (final AccountBalanceRow row : rows) {
                final UUID id = parseUuid(row.accountId());
                if (id == null) {
                    continue;
                }
                final PlayerAccount acc = this.accounts.get(id);
                if (acc == null || acc.isBaltopHidden() || acc.isFrozen()) {
                    continue;
                }
                out.add(Map.entry(id, row.amount()));
                if (out.size() >= lim) {
                    break;
                }
            }
            return out;
        });
        final List<Map.Entry<UUID, BigDecimal>> safe = computed == null ? List.of() : List.copyOf(computed);
        this.baltopCache.put(key, safe);
        return safe;
    }

    private void initSchema() {
        // Sync boundary: schema migration must complete during module init.
        this.dataHandler.runDb(connection -> {
            try (Statement st = connection.createStatement()) {
                st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_currencies (" +
                        "currency_id VARCHAR(64) PRIMARY KEY," +
                        "payload TEXT NOT NULL," +
                        "updated_at BIGINT NOT NULL DEFAULT 0," +
                        "version BIGINT NOT NULL DEFAULT 0" +
                        ")");

                st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_accounts (" +
                        "player_id VARCHAR(36) PRIMARY KEY," +
                        "name VARCHAR(64) NOT NULL DEFAULT ''," +
                        "payload TEXT NOT NULL," +
                        "updated_at BIGINT NOT NULL DEFAULT 0," +
                        "version BIGINT NOT NULL DEFAULT 0" +
                        ")");

                st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_account_balances (" +
                        "account_id VARCHAR(36) NOT NULL," +
                        "currency_id VARCHAR(64) NOT NULL," +
                        "amount NUMERIC(32,8) NOT NULL DEFAULT 0," +
                        "PRIMARY KEY(account_id, currency_id)" +
                        ")");

                st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_banks (" +
                        "bank_id VARCHAR(36) PRIMARY KEY," +
                        "owner_id VARCHAR(36) NOT NULL DEFAULT ''," +
                        "name VARCHAR(64) NOT NULL DEFAULT ''," +
                        "type VARCHAR(32) NOT NULL DEFAULT 'PERSONAL'," +
                        "payload TEXT NOT NULL," +
                        "updated_at BIGINT NOT NULL DEFAULT 0," +
                        "version BIGINT NOT NULL DEFAULT 0" +
                        ")");

                st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_bank_balances (" +
                        "bank_id VARCHAR(36) NOT NULL," +
                        "currency_id VARCHAR(64) NOT NULL," +
                        "amount NUMERIC(32,8) NOT NULL DEFAULT 0," +
                        "PRIMARY KEY(bank_id, currency_id)" +
                        ")");

                st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_transactions (" +
                        "tx_id VARCHAR(36) PRIMARY KEY," +
                        "ts BIGINT NOT NULL," +
                        "server VARCHAR(64) NOT NULL DEFAULT ''," +
                        "type VARCHAR(32) NOT NULL DEFAULT 'OTHER'," +
                        "currency_id VARCHAR(64) NOT NULL DEFAULT ''," +
                        "from_id VARCHAR(36)," +
                        "from_name VARCHAR(64) NOT NULL DEFAULT ''," +
                        "to_id VARCHAR(36)," +
                        "to_name VARCHAR(64) NOT NULL DEFAULT ''," +
                        "gross NUMERIC(32,8) NOT NULL DEFAULT 0," +
                        "fee NUMERIC(32,8) NOT NULL DEFAULT 0," +
                        "tax NUMERIC(32,8) NOT NULL DEFAULT 0," +
                        "net NUMERIC(32,8) NOT NULL DEFAULT 0," +
                        "note TEXT NOT NULL" +
                        ")");

                createIndex(st, "CREATE INDEX idx_eco_tx_from_ts ON eco_transactions(from_id, ts)");
                createIndex(st, "CREATE INDEX idx_eco_tx_to_ts ON eco_transactions(to_id, ts)");
                createIndex(st, "CREATE INDEX idx_eco_tx_ts ON eco_transactions(ts)");
                createIndex(st, "CREATE INDEX idx_eco_tx_currency_ts ON eco_transactions(currency_id, ts)");
                createIndex(st, "CREATE INDEX idx_eco_acc_bal_currency ON eco_account_balances(currency_id, amount)");
                createIndex(st, "CREATE INDEX idx_eco_bank_owner ON eco_banks(owner_id)");
                createIndex(st, "CREATE INDEX idx_eco_accounts_name ON eco_accounts(name)");
            }
        }).join();
    }

    private static void createIndex(final Statement st, final String sql) {
        try {
            st.executeUpdate(sql);
        } catch (final SQLException ignored) {
            // Index already exists (or DB doesn't support IF NOT EXISTS for indexes in this form) - safe to ignore.
        }
    }

    // -------------------------
    // Helpers
    // -------------------------

    private void replaceBalances(final Connection c, final String table, final String idColumn, final String id,
            final Map<String, BigDecimal> balances) throws SQLException {
        this.executeUpdate(c, "DELETE FROM " + table + " WHERE " + idColumn + "=?", ps -> ps.setString(1, id));
        if (balances.isEmpty()) {
            return;
        }
        final String sql = "INSERT INTO " + table + "(" + idColumn + ",currency_id,amount) VALUES(?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (final Map.Entry<String, BigDecimal> e : balances.entrySet()) {
                if (e.getKey() == null || e.getKey().isBlank()) {
                    continue;
                }
                ps.setString(1, id);
                ps.setString(2, e.getKey());
                ps.setBigDecimal(3, decimal(e.getValue()));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private Map<String, Map<String, BigDecimal>> loadBalanceMap(final Connection c, final String table,
            final String idColumn) throws SQLException {
        final Map<String, Map<String, BigDecimal>> out = new ConcurrentHashMap<>();
        this.queryList(c, "SELECT " + idColumn + " AS owner_id, currency_id, amount FROM " + table, null, rs -> {
            final String owner = rs.getString("owner_id");
            final String currency = rs.getString("currency_id");
            if (owner == null || currency == null) {
                return null;
            }
            out.computeIfAbsent(owner, k -> new ConcurrentHashMap<>()).put(currency,
                    decimalOrZero(rs.getBigDecimal("amount")));
            return owner;
        });
        return out;
    }

    private Map<String, BigDecimal> loadBalancesFor(final Connection c, final String table, final String idColumn,
            final String id) throws SQLException {
        final Map<String, BigDecimal> out = new ConcurrentHashMap<>();
        this.queryList(c, "SELECT currency_id, amount FROM " + table + " WHERE " + idColumn + "=?",
                ps -> ps.setString(1, id), rs -> {
                    final String currency = rs.getString("currency_id");
                    if (currency != null) {
                        out.put(currency, decimalOrZero(rs.getBigDecimal("amount")));
                    }
                    return currency;
                });
        return out;
    }

    private void applyBalances(final su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount account,
            final Map<String, BigDecimal> balances) {
        account.balances().clear();
        account.unknownCurrencyBalances().clear();
        if (balances == null || balances.isEmpty()) {
            return;
        }
        for (final Map.Entry<String, BigDecimal> e : balances.entrySet()) {
            final String currencyId = e.getKey();
            final Currency currency = currencyId == null ? null : this.currencies.get(currencyId);
            if (currency == null) {
                if (currencyId != null && !currencyId.isBlank()) {
                    account.unknownCurrencyBalances().put(currencyId, decimalOrZero(e.getValue()));
                }
                continue;
            }
            account.balances().put(currency, decimalOrZero(e.getValue()));
        }
    }

    private void remapLoadedAccountCurrencies() {
        if (this.accounts.isEmpty()) {
            return;
        }
        for (final PlayerAccount account : this.accounts.values()) {
            if (account != null) {
                this.remapBalancesToCanonical(account);
            }
        }
    }

    private void remapLoadedBankCurrencies() {
        if (this.banks.isEmpty()) {
            return;
        }
        for (final BankAccount bank : this.banks.values()) {
            if (bank != null) {
                this.remapBalancesToCanonical(bank);
            }
        }
    }

    private void remapBalancesToCanonical(
            final EconomyAccount account) {
        final Map<Currency, BigDecimal> source = new HashMap<>(account.balances());
        final Map<String, BigDecimal> unknown = new HashMap<>(account.unknownCurrencyBalances());
        account.balances().clear();
        account.unknownCurrencyBalances().clear();

        // Re-apply known entries by canonical currency instance.
        for (final Map.Entry<Currency, BigDecimal> e : source.entrySet()) {
            final Currency key = e.getKey();
            final String currencyId = key == null ? null : key.id();
            final Currency canonical = currencyId == null ? null : this.currencies.get(currencyId);
            if (canonical == null) {
                if (currencyId != null && !currencyId.isBlank()) {
                    unknown.merge(currencyId, decimalOrZero(e.getValue()), BigDecimal::add);
                }
                continue;
            }
            account.balances().merge(canonical, decimalOrZero(e.getValue()), BigDecimal::add);
        }

        // Preserve previously unknown balances (and also rebind if currency now
        // exists).
        for (final Map.Entry<String, BigDecimal> e : unknown.entrySet()) {
            final String currencyId = e.getKey();
            if (currencyId == null || currencyId.isBlank()) {
                continue;
            }
            final Currency canonical = this.currencies.get(currencyId);
            if (canonical == null) {
                account.unknownCurrencyBalances().put(currencyId, decimalOrZero(e.getValue()));
            } else {
                account.balances().merge(canonical, decimalOrZero(e.getValue()), BigDecimal::add);
            }
        }
    }

    private static Map<String, BigDecimal> snapshotBalances(
            final EconomyAccount account) {
        final Map<String, BigDecimal> out = new LinkedHashMap<>();
        for (final Map.Entry<Currency, BigDecimal> e : account.balances().entrySet()) {
            final Currency currency = e.getKey();
            if (currency == null || currency.id() == null || currency.id().isBlank()) {
                continue;
            }
            out.put(currency.id(), decimalOrZero(e.getValue()));
        }
        // Preserve unknown-currency rows so they are not deleted on save.
        for (final Map.Entry<String, BigDecimal> e : account.unknownCurrencyBalances().entrySet()) {
            final String id = e.getKey();
            if (id != null && !id.isBlank()) {
                out.putIfAbsent(id, decimalOrZero(e.getValue()));
            }
        }
        return out;
    }


    private <T> T callDb(final SqlFunction<Connection, T> work) {
        try {
            return this.dataHandler.supplyDb(connection -> work.apply(connection)).join();
        } catch (final java.util.concurrent.CompletionException e) {
            final Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new RuntimeException(cause == null ? e : cause);
        }
    }

    private void runDbSync(final SqlConsumer<Connection> work) {
        try {
            this.dataHandler.runDb(connection -> work.accept(connection)).join();
        } catch (final java.util.concurrent.CompletionException e) {
            final Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new RuntimeException(cause == null ? e : cause);
        }
    }

    private int executeUpdate(final Connection c, final String sql, final SqlConsumer<PreparedStatement> binder)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            binder.accept(ps);
            return ps.executeUpdate();
        }
    }

    private <T> List<T> queryList(final Connection c, final String sql, final SqlConsumer<PreparedStatement> binder,
            final SqlFunction<ResultSet, T> mapper) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (binder != null) {
                binder.accept(ps);
            }
            try (ResultSet rs = ps.executeQuery()) {
                final List<T> out = new ArrayList<>();
                while (rs.next()) {
                    final T value = mapper.apply(rs);
                    if (value != null) {
                        out.add(value);
                    }
                }
                return out;
            }
        }
    }

    private <T> T queryOne(final Connection c, final String sql, final SqlConsumer<PreparedStatement> binder,
            final SqlFunction<ResultSet, T> mapper) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (binder != null) {
                binder.accept(ps);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return mapper.apply(rs);
            }
        }
    }

    @FunctionalInterface
    private interface SqlFunction<T, R> {
        R apply(T value) throws SQLException;
    }

    @FunctionalInterface
    private interface SqlConsumer<T> {
        void accept(T value) throws SQLException;
    }
    private void inTransaction(final Connection c, final SqlTxWork work) throws SQLException {
        final boolean oldAutoCommit = c.getAutoCommit();
        c.setAutoCommit(false);
        try {
            work.run(c);
            c.commit();
        } catch (final Exception e) {
            try {
                c.rollback();
            } catch (final SQLException ignored) {
            }
            if (e instanceof final SQLException se) {
                throw se;
            }
            throw new SQLException(e);
        } finally {
            try {
                c.setAutoCommit(oldAutoCommit);
            } catch (final SQLException ignored) {
            }
        }
    }

    @FunctionalInterface
    private interface SqlTxWork {
        void run(Connection c) throws SQLException;
    }

    @SuppressWarnings("unchecked")
    private <T> T queryCached(final String key, final long ttl, final TimeUnit unit,
            final Supplier<T> loader) {
        if (ttl <= 0) {
            return loader.get();
        }
        return (T) this.queryCache.get(key, k -> {
            final T loaded = loader.get();
            return loaded == null ? NULL_MARKER : loaded;
        });
    }

    private void flushQueryCache() {
        this.queryCache.invalidateAll();
        if (this.baltopCache != null) {
            this.baltopCache.invalidateAll();
        }
    }

    private static final Object NULL_MARKER = new Object();

    public Map<String, Currency> getCurrencies() {
        return this.currencies;
    }

    public Map<UUID, PlayerAccount> getAccounts() {
        return this.accounts;
    }

    public Map<UUID, BankAccount> getBanks() {
        return this.banks;
    }

    public Currency getCurrency(String id) {
        id = Currency.prepare(id);
        if (id == null) {
            return this.primaryCurrency;
        }
        return this.currencies.get(id);
    }

    public Currency getPrimaryCurrency() {
        return this.primaryCurrency;
    }


    public static Gson gson() {
        return GSON;
    }

    private static <T> T fromJson(final String json, final Class<T> type) {
        if (json == null || json.isBlank())
            return null;
        try {
            return GSON.fromJson(json, type);
        } catch (final Exception e) {
            Bukkit.getLogger().warning("[Economy] Failed to parse " + type.getSimpleName() + ": " + e.getMessage());
            return null;
        }
    }

    private static String toJson(final Object value) {
        return GSON.toJson(value);
    }

    private static UUID parseUuid(final String raw) {
        if (raw == null || raw.isBlank())
            return null;
        try {
            return UUID.fromString(raw);
        } catch (final Exception ignored) {
            return null;
        }
    }

    private static TransactionType parseType(final String raw) {
        if (raw == null || raw.isBlank())
            return TransactionType.OTHER;
        try {
            return TransactionType.valueOf(raw);
        } catch (final Exception ignored) {
            return TransactionType.OTHER;
        }
    }

    private static BigDecimal decimal(final BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal decimalOrZero(final BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String safe(final String value) {
        return value == null ? "" : value;
    }

    private static String safeName(final String value) {
        return (value == null || value.isBlank()) ? "Unknown" : value;
    }

    private record AccountRow(String playerId, String name, String payload, long version) {
    }

    private record BankRow(String bankId, String ownerId, String name, String type, String payload, long version) {
    }

    private record AccountBalanceRow(String accountId, BigDecimal amount) {
    }

    public record TransactionQuery(UUID owner, String currencyId, UUID fromId, UUID toId, TransactionType type,
            boolean bankOnly, Long fromTs, Long toTs) {
        public static TransactionQuery forOwner(final UUID owner) {
            return new TransactionQuery(owner, null, null, null, null, false, null, null);
        }

        public String cacheKey() {
            return String.join("|",
                    owner == null ? "" : owner.toString(),
                    currencyId == null ? "" : currencyId.toLowerCase(Locale.ROOT),
                    fromId == null ? "" : fromId.toString(),
                    toId == null ? "" : toId.toString(),
                    type == null ? "" : type.name(),
                    String.valueOf(bankOnly),
                    fromTs == null ? "" : String.valueOf(fromTs),
                    toTs == null ? "" : String.valueOf(toTs));
        }
    }
}
