package su.nightexpress.sunlight.moduleImpl.economy.data;

import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static su.nightexpress.sunlight.moduleImpl.economy.data.EconomyColumns.*;
import static su.nightexpress.sunlight.moduleImpl.economy.data.EconomyQueries.*;

public class EconomyDataManager {

    private final DataHandler dataHandler;

    private Table tableCurrencies;
    private Table tableAccounts;
    private Table tableBanks;
    private Table tableTransactions;

    private final Map<String, Currency> currencies = new ConcurrentHashMap<>();
    private final Map<UUID, EconomyAccount> accounts = new ConcurrentHashMap<>();
    private final Map<String, BankAccount> banks = new ConcurrentHashMap<>();
    private final List<TransactionRecord> history = Collections.synchronizedList(new ArrayList<>());

    public EconomyDataManager(DataHandler dataHandler) {
        this.dataHandler = dataHandler;
    }

    public void init(String tablePrefix) {
        this.tableCurrencies = Table.builder(tablePrefix + "_currencies")
                .withColumn(CURRENCY_ID, CURRENCY_NAME, CURRENCY_NAME_PLURAL, CURRENCY_SYMBOL, CURRENCY_FORMAT,
                        CURRENCY_DECIMALS, CURRENCY_PRIMARY, CURRENCY_ENABLED, CURRENCY_EXCHANGE, CURRENCY_LEADERBOARD,
                        CURRENCY_START, CURRENCY_MIN, CURRENCY_MAX, CURRENCY_META)
                .build();
        this.tableAccounts = Table.builder(tablePrefix + "_accounts")
                .withColumn(ACCOUNT_ID, ACCOUNT_NAME, ACCOUNT_PAY, ACCOUNT_BALTOP_HIDDEN, ACCOUNT_BALANCES, ACCOUNT_META)
                .build();
        this.tableBanks = Table.builder(tablePrefix + "_banks")
                .withColumn(BANK_ID, BANK_NAME, BANK_OWNER, BANK_MEMBERS, BANK_BALANCES, BANK_META)
                .build();
        this.tableTransactions = Table.builder(tablePrefix + "_transactions")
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

        this.loadAll();
        this.ensurePrimary();
    }

    private void syncCurrency(ResultSet rs) {
        try {
            Currency c = CURRENCY_LOADER.map(rs);
            if (c != null) currencies.put(c.getId(), c);
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void syncAccount(ResultSet rs) {
        try {
            EconomyAccount a = ACCOUNT_LOADER.map(rs);
            if (a != null) accounts.put(a.getOwnerId(), a);
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void syncBank(ResultSet rs) {
        try {
            BankAccount b = BANK_LOADER.map(rs);
            if (b != null) banks.put(b.getId(), b);
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void syncTransaction(ResultSet rs) {
        try {
            TransactionRecord r = TX_LOADER.map(rs);
            if (r == null) return;
            synchronized (history) {
                boolean exists = history.stream().anyMatch(h -> h.id().equals(r.id()));
                if (!exists) {
                    history.add(r);
                    history.sort(Comparator.comparingLong(TransactionRecord::timestamp));
                    trimHistory();
                }
            }
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private int historyRetention = 5000;

    public void setHistoryRetention(int historyRetention) {
        this.historyRetention = Math.max(100, historyRetention);
        trimHistory();
    }

    private void trimHistory() {
        synchronized (history) {
            int cap = Math.max(100, historyRetention);
            if (history.size() > cap) {
                history.subList(0, history.size() - cap).clear();
            }
        }
    }

    public void loadAll() {
        this.loadCurrencies();
        this.loadAccounts();
        this.loadBanks();
        this.loadHistory();
    }

    public void loadCurrencies() {
        List<Currency> list = this.dataHandler.selectAny(this.tableCurrencies, SELECT_CURRENCY);
        if (!list.isEmpty()) {
            this.currencies.clear();
            for (Currency c : list) if (c != null) this.currencies.put(c.getId(), c);
        }
        if (this.currencies.isEmpty()) {
            Currency def = Currency.createDefault();
            this.currencies.put(def.getId(), def);
        }
        // ensure in DB
        for (Currency c : this.currencies.values()) upsertCurrency(c);
    }

    public void loadAccounts() {
        this.accounts.clear();
        List<EconomyAccount> list = this.dataHandler.selectAny(this.tableAccounts, SELECT_ACCOUNT);
        for (EconomyAccount a : list) if (a != null) this.accounts.put(a.getOwnerId(), a);
    }

    public void loadBanks() {
        this.banks.clear();
        List<BankAccount> list = this.dataHandler.selectAny(this.tableBanks, SELECT_BANK);
        for (BankAccount b : list) if (b != null) this.banks.put(b.getId(), b);
    }

    public void loadHistory() {
        synchronized (history) {
            history.clear();
            List<TransactionRecord> list = this.dataHandler.selectAny(this.tableTransactions, SELECT_TX);
            for (TransactionRecord r : list) if (r != null) history.add(r);
            history.sort(Comparator.comparingLong(TransactionRecord::timestamp));
            trimHistory();
        }
    }

    private void ensurePrimary() {
        boolean hasPrimary = this.currencies.values().stream().anyMatch(Currency::isPrimary);
        if (!hasPrimary && !this.currencies.isEmpty()) {
            Currency first = this.currencies.values().iterator().next();
            first.setPrimary(true);
            upsertCurrency(first);
        }
    }

    public void saveCurrencies() {
        for (Currency c : currencies.values()) upsertCurrency(c);
    }

    public void upsertCurrency(Currency currency) {
        this.dataHandler.delete(this.tableCurrencies, Wheres.where(CURRENCY_ID, Operator.EQUALS, o -> currency.getId()));
        this.dataHandler.insert(this.tableCurrencies, INSERT_CURRENCY, currency);
    }

    public void saveAccounts(boolean onlyDirty) {
        for (EconomyAccount acc : accounts.values()) {
            if (onlyDirty && !acc.isDirty()) continue;
            upsertAccount(acc);
            acc.markClean();
        }
    }

    public void upsertAccount(EconomyAccount account) {
        this.dataHandler.delete(this.tableAccounts, Wheres.where(ACCOUNT_ID, Operator.EQUALS, o -> account.getOwnerId().toString()));
        this.dataHandler.insert(this.tableAccounts, INSERT_ACCOUNT, account);
        account.markClean();
    }

    public void saveBanks(boolean onlyDirty) {
        for (BankAccount b : banks.values()) {
            if (onlyDirty && !b.isDirty()) continue;
            upsertBank(b);
            b.markClean();
        }
    }

    public void upsertBank(BankAccount bank) {
        this.dataHandler.delete(this.tableBanks, Wheres.where(BANK_ID, Operator.EQUALS, o -> bank.getId()));
        this.dataHandler.insert(this.tableBanks, INSERT_BANK, bank);
        bank.markClean();
    }

    public synchronized void appendHistory(TransactionRecord record) {
        synchronized (history) {
            history.add(record);
            trimHistory();
        }
        insertTransaction(record);
    }

    public void insertTransaction(TransactionRecord record) {
        try {
            this.dataHandler.insert(this.tableTransactions, INSERT_TX, record);
        } catch (Exception ignored) {
            // duplicate on sync/replay is fine
        }
    }

    public synchronized void saveHistory() {
        // DB-backed: history is inserted on append; nothing to batch-save.
    }

    public void saveAccount(EconomyAccount account) { upsertAccount(account); }
    public void saveBank(BankAccount bank) { upsertBank(bank); }

    public Map<String, Currency> getCurrencies() { return currencies; }
    public Map<UUID, EconomyAccount> getAccounts() { return accounts; }
    public Map<String, BankAccount> getBanks() { return banks; }
    public List<TransactionRecord> getHistory() { synchronized (history) { return new ArrayList<>(history); } }

    public Currency getCurrency(String id) {
        if (id == null) return getPrimaryCurrency();
        return currencies.get(id.toLowerCase(Locale.ROOT));
    }

    public Currency getPrimaryCurrency() {
        return currencies.values().stream().filter(Currency::isPrimary).findFirst()
                .orElseGet(() -> currencies.values().stream().findFirst().orElseGet(Currency::createDefault));
    }

    public EconomyAccount getOrCreateAccount(UUID id, String name) {
        EconomyAccount existing = accounts.get(id);
        if (existing != null) {
            if (name != null && !name.equals(existing.getOwnerName())) {
                existing.setOwnerName(name);
                upsertAccount(existing);
            }
            return existing;
        }
        // try DB (cross-server)
        try {
            EconomyAccount db = this.dataHandler.selectFirst(this.tableAccounts, SELECT_ACCOUNT,
                    Wheres.where(ACCOUNT_ID, Operator.EQUALS, o -> id.toString())).orElse(null);
            if (db != null) {
                accounts.put(id, db);
                if (name != null && !name.equals(db.getOwnerName())) { db.setOwnerName(name); upsertAccount(db); }
                return db;
            }
        } catch (Exception ignored) {}
        EconomyAccount acc = new EconomyAccount(id, name);
        for (Currency c : currencies.values()) {
            acc.setBalance(c.getId(), c.getStartBalance());
        }
        accounts.put(id, acc);
        upsertAccount(acc);
        return acc;
    }
}
