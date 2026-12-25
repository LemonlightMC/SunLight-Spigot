package su.nightexpress.sunlight.moduleImpl.economy.data;

import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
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
    private final Map<UUID, PlayerAccount> accounts = new ConcurrentHashMap<>();
    private final Map<UUID, BankAccount> banks = new ConcurrentHashMap<>();

    private Currency primaryCurrency;
    private volatile boolean active = false;

    public EconomyDataManager(final EconomyModule module) {
        this.module = module;
        this.dataHandler = module.plugin().dataHandler();
        this.active = true;

        this.tableCurrencies = Table.builder("sunlight_eco_currencies")
                .withColumn(CURRENCY_ID, CURRENCY_DATA)
                .build();
        this.tableAccounts = Table.builder("sunlight_eco_accounts")
                .withColumn(ACCOUNT_ID, ACCOUNT_DATA)
                .build();
        this.tableBanks = Table.builder("sunlight_eco_banks")
                .withColumn(BANK_ID, BANK_DATA)
                .build();
        this.tableTransactions = Table.builder("sunlight_eco_transactions")
                .withColumn(TX_ID, TX_TIME, TX_SERVER, TX_TYPE, TX_CURRENCY,
                        TX_FROM_ID, TX_FROM_NAME, TX_TO_ID, TX_TO_NAME,
                        TX_GROSS, TX_FEE, TX_TAX, TX_NET, TX_NOTE)
                .build();

        this.dataHandler.createTable(this.tableCurrencies);
        this.dataHandler.createTable(this.tableAccounts);
        this.dataHandler.createTable(this.tableBanks);
        this.dataHandler.createTable(this.tableTransactions);

        this.dataHandler.addTableSync(this.tableCurrencies, this::syncCurrency);
        this.dataHandler.addTableSync(this.tableAccounts, this::syncAccount);
        this.dataHandler.addTableSync(this.tableBanks, this::syncBank);

        this.loadCurrencies();
        this.loadAccounts();
        this.loadBanks();
    }

    private void syncCurrency(final ResultSet rs) {
        try {
            final Currency c = CURRENCY_LOADER.map(rs);
            if (c != null) {
                this.currencies.put(c.id(), c);
            }
        } catch (final SQLException e) {
            module.plugin().warn("[Economy] Failed to sync currency row: " + e.getMessage());
        }
    }

    private void syncAccount(final ResultSet rs) {
        try {
            final PlayerAccount a = ACCOUNT_LOADER.map(rs);
            if (a != null) {
                this.accounts.put(a.id(), a);
            }
        } catch (final SQLException e) {
            module.plugin().warn("[Economy] Failed to sync economy row: " + e.getMessage());
        }
    }

    private void syncBank(final ResultSet rs) {
        try {
            final BankAccount b = BANK_LOADER.map(rs);
            if (b != null) {
                this.banks.put(b.id(), b);
            }
        } catch (final SQLException e) {
            module.plugin().warn("[Economy] Failed to sync economy row: " + e.getMessage());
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
                    if (this.primaryCurrency != null) {
                        this.primaryCurrency.setPrimary(false);
                    }
                    this.primaryCurrency = currency;
                }
            }
        }
    }

    public void loadAccounts() {
        final List<PlayerAccount> list = this.dataHandler.selectAny(this.tableAccounts, SELECT_ACCOUNT);
        if (list.isEmpty()) {
            return;
        }
        this.accounts.clear();
        for (final PlayerAccount acc : list) {
            if (acc != null) {
                this.accounts.put(acc.id(), acc);
            }
        }
    }

    public void loadBanks() {
        final List<BankAccount> list = this.dataHandler.selectAny(this.tableBanks, SELECT_BANK);
        if (list.isEmpty()) {
            return;
        }
        this.banks.clear();
        for (final BankAccount bank : list) {
            if (bank != null) {
                this.banks.put(bank.id(), bank);
            }
        }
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
            if (this.isInactive()) {
                return;
            }
            this.dataHandler.insert(this.tableCurrencies, INSERT_CURRENCY, currency);
        });
    }

    public CompletableFuture<Void> deleteCurrency(final Currency currency) {
        if (currency == null) {
            return CompletableFuture.completedFuture(null);
        }
        if (currency.equals(this.primaryCurrency)) {
            this.primaryCurrency = null;
        }
        this.currencies.remove(currency.id());
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> {
            if (this.isInactive()) {
                return;
            }
            this.dataHandler.delete(this.tableCurrencies,
                    Wheres.where(CURRENCY_ID, Operator.EQUALS, o -> currency.id()));
        });
    }

    public CompletableFuture<Void> saveAccounts(final boolean onlyDirty) {
        final java.util.List<CompletableFuture<Void>> futures = new java.util.ArrayList<>();
        for (final PlayerAccount acc : this.accounts.values()) {
            if (acc == null || (onlyDirty && !acc.isDirty())) {
                continue;
            }
            futures.add(upsertAccount(acc));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    public CompletableFuture<Void> upsertAccount(final PlayerAccount account) {
        if (account == null) {
            return CompletableFuture.completedFuture(null);
        }
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> {
            if (this.isInactive()) {
                account.markDirty();
                return;
            }
            try {
                this.dataHandler.insert(this.tableAccounts, INSERT_ACCOUNT, account);
                account.markClean();
            } catch (final Exception e) {
                account.markDirty();
                throw e;
            }
        });
    }

    public CompletableFuture<Void> saveBanks(final boolean onlyDirty) {
        final java.util.List<CompletableFuture<Void>> futures = new java.util.ArrayList<>();
        for (final BankAccount bank : this.banks.values()) {
            if (bank == null || (onlyDirty && !bank.isDirty())) {
                continue;
            }
            futures.add(upsertBank(bank));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    public CompletableFuture<Void> upsertBank(final BankAccount bank) {
        if (bank == null) {
            return CompletableFuture.completedFuture(null);
        }
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> {
            if (this.isInactive()) {
                bank.markDirty();
                return;
            }
            try {
                this.dataHandler.insert(this.tableBanks, INSERT_BANK, bank);
                bank.markClean();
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
            if (this.isInactive()) {
                return;
            }
            this.dataHandler.delete(this.tableBanks,
                    Wheres.where(BANK_ID, Operator.EQUALS, o -> bank.id()));
        });
    }

    public CompletableFuture<Void> deleteAccount(final PlayerAccount account) {
        if (account == null) {
            return CompletableFuture.completedFuture(null);
        }
        this.accounts.remove(account.id());
        if (this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> {
            if (this.isInactive()) {
                return;
            }
            this.dataHandler.delete(this.tableAccounts,
                    Wheres.where(ACCOUNT_ID, Operator.EQUALS, o -> account.id().toString()));
        });
    }

    public CompletableFuture<Void> insertTransaction(final TransactionRecord record) {
        if (record == null || this.isInactive()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> {
            if (this.isInactive()) {
                return;
            }
            try {
                this.dataHandler.insert(this.tableTransactions, INSERT_TX, record);
            } catch (final Exception e) {
                module.plugin().warn("[Economy] Failed to insert transaction " + record.id() + ": " + e.getMessage());
            }
        });
    }

    public List<TransactionRecord> getPlayerTransactions(final UUID playerId) {
        if (playerId == null) {
            return List.of();
        }
        final Map<UUID, TransactionRecord> byId = new LinkedHashMap<>();
        try {
            final String id = playerId.toString();
            final List<TransactionRecord> from = this.dataHandler.selectWhere(this.tableTransactions, SELECT_TX,
                    Wheres.where(TX_FROM_ID, Operator.EQUALS, o -> id));
            final List<TransactionRecord> to = this.dataHandler.selectWhere(this.tableTransactions, SELECT_TX,
                    Wheres.where(TX_TO_ID, Operator.EQUALS, o -> id));
            for (final TransactionRecord record : from) {
                if (record != null) {
                    byId.put(record.id(), record);
                }
            }
            for (final TransactionRecord record : to) {
                if (record != null) {
                    byId.put(record.id(), record);
                }
            }
        } catch (final Exception e) {
            module.plugin().warn("[Economy] Failed to query transactions for " + playerId + ": " + e.getMessage());
            return List.of();
        }

        final List<TransactionRecord> out = new ArrayList<>(byId.values());
        out.sort(Comparator.comparing(TransactionRecord::timestamp,
                Comparator.nullsLast(Comparator.naturalOrder())).reversed());
        return out;
    }

    public List<TransactionRecord> getAllTransactions() {
        try {
            final List<TransactionRecord> list = this.dataHandler.selectAny(this.tableTransactions, SELECT_TX);
            list.sort(TransactionRecord.comparatorReversed());
            return list;
        } catch (final Exception e) {
            module.plugin().warn("[Economy] Failed to query transactions: " + e.getMessage());
            return List.of();
        }
    }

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

    public PlayerAccount getOrCreateAccount(final UUID id, final String name) {
        final PlayerAccount existing = this.accounts.get(id);
        if (existing != null) {
            if (name != null && !name.equals(existing.name())) {
                existing.setName(name);
                upsertAccount(existing);
            }
            return existing;
        }
        // try DB (cross-server)
        try {
            final PlayerAccount db = this.dataHandler.selectFirst(this.tableAccounts, SELECT_ACCOUNT,
                    Wheres.where(ACCOUNT_ID, Operator.EQUALS, o -> id.toString())).orElse(null);
            if (db != null) {
                this.accounts.put(id, db);
                if (name != null && !name.equals(db.name())) {
                    db.setName(name);
                    upsertAccount(db);
                }
                return db;
            }
        } catch (final Exception ignored) {
        }
        final PlayerAccount acc = new PlayerAccount(id, name);
        for (final Currency c : this.currencies.values()) {
            acc.setBalance(c, c.startBalance());
        }
        this.accounts.put(id, acc);
        upsertAccount(acc);
        return acc;
    }

    public CompletableFuture<Void> saveAccount(final PlayerAccount account) {
        return upsertAccount(account);
    }

    public CompletableFuture<Void> saveBank(final BankAccount bank) {
        return upsertBank(bank);
    }
}
