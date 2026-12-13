package su.nightexpress.sunlight.moduleImpl.economy.data;

import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import static su.nightexpress.sunlight.moduleImpl.economy.data.EconomyColumns.*;
import static su.nightexpress.sunlight.moduleImpl.economy.data.EconomyQueries.*;

public class EconomyDataManager {

    private final EconomyModule module;
    private final DataHandler dataHandler;

    private final Table tableCurrencies;
    private final Table tableAccounts;
    private final Table tableBanks;
    private final Table tableTransactions;

    private final Map<String, Currency> currencies = new ConcurrentHashMap<>();
    private final Map<UUID, EconomyAccount> accounts = new ConcurrentHashMap<>();
    private final Map<String, BankAccount> banks = new ConcurrentHashMap<>();
    private final List<TransactionRecord> history = Collections.synchronizedList(new ArrayList<>());

    private Currency primaryCurrency;
    private volatile boolean historyLoaded = false;
    private volatile boolean active = false;

    public EconomyDataManager(final EconomyModule module) {
        this.module = module;
        this.dataHandler = module.plugin().dataHandler();

        this.active = true;
        this.tableCurrencies = Table.builder("sunlight_eco_currencies")
                .withColumn(CURRENCY_ID, CURRENCY_DATA)
                .build();
        this.tableAccounts = Table.builder(
                "sunlight_eco_accounts")
                .withColumn(ACCOUNT_ID, ACCOUNT_DATA)
                .build();
        this.tableBanks = Table.builder(
                "sunlight_eco_banks")
                .withColumn(BANK_ID, BANK_DATA)
                .build();
        this.tableTransactions = Table.builder(
                "sunlight_eco_transactions")
                .withColumn(TX_ID, TX_TIME, TX_SERVER, TX_TYPE, TX_ACTOR_ID, TX_ACTOR_NAME, TX_SOURCE, TX_TARGET,
                        TX_CURRENCY, TX_GROSS, TX_FEE, TX_TAX, TX_NET, TX_STATUS, TX_REASON)
                .build();

        this.dataHandler.createTable(this.tableCurrencies);
        this.dataHandler.createTable(this.tableAccounts);
        this.dataHandler.createTable(this.tableBanks);
        this.dataHandler.createTable(this.tableTransactions);

        this.dataHandler.addTableSync(this.tableCurrencies, this::syncCurrency);
        this.dataHandler.addTableSync(this.tableAccounts, this::syncAccount);
        this.dataHandler.addTableSync(this.tableBanks, this::syncBank);
        this.dataHandler.addTableSync(this.tableTransactions, this::syncTransaction);

        this.loadCurrencies();
        this.loadAccounts();
        this.loadBanks();
        // History is lazy-loaded on first access to avoid startup/memory cost.
    }

    private void syncCurrency(final ResultSet rs) {
        try {
            final Currency c = CURRENCY_LOADER.map(rs);
            if (c != null) {
                currencies.put(c.id(), c);
            }
        } catch (final SQLException e) {
            e.printStackTrace();
        }
    }

    private void syncAccount(final ResultSet rs) {
        try {
            final EconomyAccount a = ACCOUNT_LOADER.map(rs);
            if (a != null) {
                accounts.put(a.ownerId(), a);
            }
        } catch (final SQLException e) {
            e.printStackTrace();
        }
    }

    private void syncBank(final ResultSet rs) {
        try {
            final BankAccount b = BANK_LOADER.map(rs);
            if (b != null) {
                banks.put(b.id(), b);
            }
        } catch (final SQLException e) {
            e.printStackTrace();
        }
    }

    private void syncTransaction(final ResultSet rs) {
        try {
            final TransactionRecord record = TX_LOADER.map(rs);
            if (record == null) {
                return;
            }
            synchronized (history) {
                final boolean exists = history.stream().anyMatch(h -> h.id().equals(record.id()));
                if (!exists) {
                    history.add(record);
                    history.sort(TransactionRecord.comparator());
                    trimHistory();
                }
            }
        } catch (final SQLException e) {
            e.printStackTrace();
        }
    }

    private int historyRetention = 5000;

    public void setHistoryRetention(final int historyRetention) {
        this.historyRetention = Math.max(100, historyRetention);
        trimHistory();
    }

    private void trimHistory() {
        synchronized (history) {
            final int cap = Math.max(100, historyRetention);
            if (history.size() > cap) {
                history.subList(0, history.size() - cap).clear();
            }
        }
    }

    public void shutdown() {
        this.active = false;
    }

    private boolean isInactive() {
        return !this.active;
    }

    public void loadCurrencies() {
        final List<Currency> list = this.dataHandler.selectAny(this.tableCurrencies, SELECT_CURRENCY);
        if (!list.isEmpty()) {
            this.currencies.clear();
            for (final Currency currency : list) {
                if (currency == null) {
                    continue;
                }
                currency.sanitize(module);
                if (currency.id().isBlank()) {
                    continue;
                }
                this.currencies.put(currency.id(), currency);
                if (currency.isPrimary()) {
                    if (primaryCurrency != null) {
                        primaryCurrency.setPrimary(false);
                    } else {
                        primaryCurrency = currency;
                    }
                }
            }
        }
        if (this.currencies.isEmpty()) {
            primaryCurrency = Currency.createDefault();
            primaryCurrency.sanitize(module);
            this.currencies.put(primaryCurrency.id(), primaryCurrency);
        } else if (primaryCurrency == null) {
            primaryCurrency = this.currencies.values().iterator().next();
            primaryCurrency.setPrimary(true);
        }
        if (primaryCurrency != null && !primaryCurrency.isEnabled()) {
            primaryCurrency.setEnabled(true);
        }

        // ensure in DB
        for (final Currency currency : this.currencies.values()) {
            upsertCurrency(currency);
        }
    }

    public void loadAccounts() {
        this.accounts.clear();
        final List<EconomyAccount> list = this.dataHandler.selectAny(this.tableAccounts, SELECT_ACCOUNT);
        for (final EconomyAccount account : list) {
            if (account != null) {
                this.accounts.put(account.ownerId(), account);
            }
        }
    }

    public void loadBanks() {
        this.banks.clear();
        final List<BankAccount> list = this.dataHandler.selectAny(this.tableBanks, SELECT_BANK);
        for (final BankAccount bank : list) {
            if (bank != null) {
                this.banks.put(bank.id(), bank);
            }
        }
    }

    public void loadHistory() {
        synchronized (history) {
            history.clear();
            final List<TransactionRecord> list = this.dataHandler.selectAny(this.tableTransactions, SELECT_TX);
            for (final TransactionRecord record : list) {
                if (record != null) {
                    history.add(record);
                }
            }
            history.sort(TransactionRecord.comparator());
            trimHistory();
            historyLoaded = true;
        }
    }

    private void ensureHistoryLoaded() {
        if (!historyLoaded)
            loadHistory();
    }

    public CompletableFuture<Void> saveCurrencies() {
        return CompletableFuture.allOf(this.currencies.values().stream()
                .map(this::upsertCurrency)
                .toArray(CompletableFuture[]::new));
    }

    public CompletableFuture<Void> upsertCurrency(final Currency currency) {
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> {
            if (this.isInactive())
                return;
            this.dataHandler.insert(this.tableCurrencies, INSERT_CURRENCY, currency);
        });
    }

    public CompletableFuture<Void> deleteCurrency(final Currency currency) {
        if (currency == null) {
            return CompletableFuture.completedFuture(null);
        }
        if (currency.equals(primaryCurrency)) {
            primaryCurrency = null;
        }
        this.currencies.remove(currency.id());
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> {
            if (this.isInactive())
                return;
            this.dataHandler.delete(this.tableCurrencies,
                    Wheres.where(CURRENCY_ID, Operator.EQUALS, o -> currency.id()));
        });
    }

    public CompletableFuture<Void> saveAccounts(final boolean onlyDirty) {
        final java.util.List<CompletableFuture<Void>> futures = new java.util.ArrayList<>();
        for (final EconomyAccount acc : accounts.values()) {
            if (acc == null || (onlyDirty && !acc.isDirty())) {
                continue;
            }
            futures.add(upsertAccount(acc));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    public CompletableFuture<Void> upsertAccount(final EconomyAccount account) {
        if (account == null || account.ownerId() == null) {
            return CompletableFuture.completedFuture(null);
        }
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        account.markClean();
        return this.dataHandler.runDb(() -> {
            if (this.isInactive()) {
                account.markDirty();
                return;
            }
            try {
                this.dataHandler.insert(this.tableAccounts, INSERT_ACCOUNT, account);
            } catch (final Exception e) {
                account.markDirty();
                throw e;
            }
        });
    }

    public CompletableFuture<Void> saveBanks(final boolean onlyDirty) {
        final java.util.List<CompletableFuture<Void>> futures = new java.util.ArrayList<>();
        for (final BankAccount bank : banks.values()) {
            if (bank == null || (onlyDirty && !bank.isDirty())) {
                continue;
            }
            futures.add(upsertBank(bank));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    public CompletableFuture<Void> upsertBank(final BankAccount bank) {
        if (bank == null || bank.id() == null || bank.id().isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        bank.markClean();
        return this.dataHandler.runDb(() -> {
            if (this.isInactive()) {
                bank.markDirty();
                return;
            }
            try {
                this.dataHandler.insert(this.tableBanks, INSERT_BANK, bank);
            } catch (final Exception e) {
                bank.markDirty();
                throw e;
            }
        });
    }

    public CompletableFuture<Void> deleteBank(final BankAccount bank) {
        if (bank == null) {
            return CompletableFuture.completedFuture(null);
        }
        this.banks.remove(bank.id());
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> {
            if (this.isInactive())
                return;
            this.dataHandler.delete(this.tableBanks,
                    Wheres.where(BANK_ID, Operator.EQUALS, o -> bank.id()));
        });
    }

    public CompletableFuture<Void> deleteAccount(final EconomyAccount account) {
        if (account == null) {
            return CompletableFuture.completedFuture(null);
        }
        this.accounts.remove(account.ownerId());
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> {
            if (this.isInactive())
                return;
            this.dataHandler.delete(this.tableAccounts,
                    Wheres.where(ACCOUNT_ID, Operator.EQUALS, o -> account.ownerId().toString()));
        });
    }

    public void appendHistory(final TransactionRecord record) {
        if (record == null)
            return;
        synchronized (history) {
            history.add(record);
            trimHistory();
        }
        insertTransaction(record);
    }

    public CompletableFuture<Void> insertTransaction(final TransactionRecord record) {
        if (record == null || this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> {
            if (this.isInactive())
                return;
            try {
                this.dataHandler.insert(this.tableTransactions, INSERT_TX, record);
            } catch (final Exception ignored) {
                // duplicate on sync/replay is fine
            }
        });
    }

    public void saveHistory() {
        // DB-backed: history is inserted on append; nothing to batch-save.
    }

    public CompletableFuture<Void> saveAccount(final EconomyAccount account) {
        return upsertAccount(account);
    }

    public CompletableFuture<Void> saveBank(final BankAccount bank) {
        return upsertBank(bank);
    }

    public Map<String, Currency> getCurrencies() {
        return currencies;
    }

    public Map<UUID, EconomyAccount> getAccounts() {
        return accounts;
    }

    public Map<String, BankAccount> getBanks() {
        return banks;
    }

    public List<TransactionRecord> getHistory() {
        ensureHistoryLoaded();
        synchronized (history) {
            return new ArrayList<>(history);
        }
    }

    public List<TransactionRecord> getHistoryForPlayer(final UUID playerId) {
        if (playerId == null) {
            return List.of();
        }
        final String id = playerId.toString();
        final Map<String, TransactionRecord> byId = new LinkedHashMap<>();
        try {
            final List<TransactionRecord> asActor = this.dataHandler.selectWhere(this.tableTransactions, SELECT_TX,
                    Wheres.where(TX_ACTOR_ID, Operator.EQUALS, o -> id));
            final List<TransactionRecord> asSource = this.dataHandler.selectWhere(this.tableTransactions, SELECT_TX,
                    Wheres.where(TX_SOURCE, Operator.EQUALS, o -> id));
            final List<TransactionRecord> asTarget = this.dataHandler.selectWhere(this.tableTransactions, SELECT_TX,
                    Wheres.where(TX_TARGET, Operator.EQUALS, o -> id));
            for (final TransactionRecord record : asActor) {
                if (record != null) {
                    byId.put(record.id(), record);
                }
            }
            for (final TransactionRecord record : asSource) {
                if (record != null) {
                    byId.put(record.id(), record);
                }
            }
            for (final TransactionRecord record : asTarget) {
                if (record != null) {
                    byId.put(record.id(), record);
                }
            }
        } catch (final Exception ignored) {
            synchronized (history) {
                for (final TransactionRecord record : history) {
                    if (id.equals(record.sourceId()) || id.equals(record.targetId()) || id.equals(record.actorId())) {
                        byId.put(record.id(), record);
                    }
                }
            }
        }
        final List<TransactionRecord> out = new ArrayList<>(byId.values());
        out.sort(TransactionRecord.comparatorReversed());
        return out;
    }

    public Currency getCurrency(String id) {
        id = Currency.prepare(id);
        if (id == null) {
            return primaryCurrency;
        }
        return currencies.get(id);
    }

    public Currency getPrimaryCurrency() {
        return primaryCurrency;
    }

    public EconomyAccount getOrCreateAccount(final UUID id, final String name) {
        final EconomyAccount existing = accounts.get(id);
        if (existing != null) {
            if (name != null && !name.equals(existing.ownerName())) {
                existing.setOwnerName(name);
                upsertAccount(existing);
            }
            return existing;
        }
        // try DB (cross-server)
        try {
            final EconomyAccount db = this.dataHandler.selectFirst(this.tableAccounts, SELECT_ACCOUNT,
                    Wheres.where(ACCOUNT_ID, Operator.EQUALS, o -> id.toString())).orElse(null);
            if (db != null) {
                accounts.put(id, db);
                if (name != null && !name.equals(db.ownerName())) {
                    db.setOwnerName(name);
                    upsertAccount(db);
                }
                return db;
            }
        } catch (final Exception ignored) {
        }
        final EconomyAccount acc = new EconomyAccount(id, name);
        for (final Currency c : currencies.values()) {
            acc.setBalance(c.id(), c.startBalance());
        }
        accounts.put(id, acc);
        upsertAccount(acc);
        return acc;
    }
}
