package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyResult;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyResult.EconomyResultMessage;

public class EconomyAccount {

    private UUID ownerId;
    private volatile String ownerName;
    private final Map<String, Double> balances = new ConcurrentHashMap<>();
    private volatile boolean payEnabled = true;
    private volatile boolean baltopHidden = false;
    private volatile boolean frozen = false;
    private final Set<UUID> trusted = ConcurrentHashMap.newKeySet();
    private volatile boolean trustedModeFlag = false;

    // Compact daily counters: key = "TYPE|currency".
    private long dailyDay;
    private final ConcurrentHashMap<String, Double> dailyAmounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Integer> dailyCounts = new ConcurrentHashMap<>();

    private volatile String selectedBankId = "";

    private transient volatile boolean dirty;

    // No-arg constructor for Gson deserialization.
    @SuppressWarnings("unused")
    private EconomyAccount() {
    }

    public EconomyAccount(final UUID ownerId, final String ownerName) {
        this.ownerId = ownerId;
        this.ownerName = ownerName == null ? "Unknown" : ownerName;
        this.dailyDay = currentDay();
    }

    private static long currentDay() {
        return LocalDate.now(ZoneOffset.UTC).toEpochDay();
    }

    private static String dayKey(final String typeName, final String currencyId) {
        final String type = typeName == null ? "OTHER" : typeName.toUpperCase(Locale.ROOT);
        final String currency = Currency.prepare(currencyId);
        return type + "|" + currency;
    }

    private synchronized void ensureDailyDay() {
        final long today = currentDay();
        if (this.dailyDay != today) {
            this.dailyDay = today;
            this.dailyAmounts.clear();
            this.dailyCounts.clear();
            this.dirty = true;
        }
    }

    public EconomyResult deposit(String currencyId, final double amount, final Currency currency) {
        if (amount <= 0D || !Double.isFinite(amount)) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_AMOUNT);
        }
        if (currency == null) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_AMOUNT);
        }
        currencyId = Currency.prepare(currencyId);
        synchronized (this) {
            final double current = this.balances.getOrDefault(currencyId, 0D);
            final double next = current + amount;
            if (!Double.isFinite(next) || next > currency.maxBalance()) {
                return EconomyResult.warn(EconomyResultMessage.MAX_BALANCE, amount, current, current);
            }
            final double normalizedNext = currency.normalize(next);
            this.balances.put(currencyId, normalizedNext);
            this.dirty = true;
            return EconomyResult.ok(amount, current, normalizedNext);
        }
    }

    public EconomyResult withdraw(String currencyId, final double amount, final Currency currency) {
        if (amount <= 0D || !Double.isFinite(amount)) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_AMOUNT);
        }
        if (currency == null) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_AMOUNT);
        }
        currencyId = Currency.prepare(currencyId);
        synchronized (this) {
            final double current = this.balances.getOrDefault(currencyId, 0D);
            final double next = current - amount;
            if (!Double.isFinite(next) || next < currency.minBalance()) {
                return EconomyResult.warn(EconomyResultMessage.MIN_BALANCE, amount, current, current);
            }
            final double normalizedNext = currency.normalize(next);
            this.balances.put(currencyId, normalizedNext);
            this.dirty = true;
            return EconomyResult.ok(amount, current, normalizedNext);
        }
    }

    public synchronized void recordDaily(final TransactionType type, final String currencyId, final double gross) {
        if (!Double.isFinite(gross) || gross < 0D) {
            return;
        }
        ensureDailyDay();
        final String key = dayKey(type == null ? TransactionType.OTHER.name() : type.name(), currencyId);
        this.dailyAmounts.merge(key, gross, Double::sum);
        this.dailyCounts.merge(key, 1, Integer::sum);
        this.dirty = true;
    }

    public synchronized void recordDaily(final String typeName, final String currencyId, final double gross) {
        TransactionType type = TransactionType.OTHER;
        if (typeName != null && !typeName.isBlank()) {
            try {
                type = TransactionType.valueOf(typeName.toUpperCase(Locale.ROOT));
            } catch (Exception ignored) {
                type = TransactionType.OTHER;
            }
        }
        recordDaily(type, currencyId, gross);
    }

    public synchronized double dailyTotal(final String typeName, final String currencyId) {
        ensureDailyDay();
        return this.dailyAmounts.getOrDefault(dayKey(typeName, currencyId), 0D);
    }

    public synchronized int dailyCount(final String typeName, final String currencyId) {
        ensureDailyDay();
        return this.dailyCounts.getOrDefault(dayKey(typeName, currencyId), 0);
    }

    public synchronized void pruneOldDaily() {
        ensureDailyDay();
    }

    public UUID ownerId() {
        return ownerId;
    }

    public String ownerName() {
        return ownerName;
    }

    public void setOwnerName(final String ownerName) {
        this.ownerName = ownerName == null ? "Unknown" : ownerName;
        this.dirty = true;
    }

    public double getBalance(final String currencyId) {
        return this.balances.getOrDefault(Currency.prepare(currencyId), 0D);
    }

    public synchronized void setBalance(final String currencyId, final double amount) {
        this.balances.put(Currency.prepare(currencyId), amount);
        this.dirty = true;
    }

    public Map<String, Double> balances() {
        return new HashMap<>(balances);
    }

    public boolean isPayEnabled() {
        return payEnabled;
    }

    public void setPayEnabled(final boolean payEnabled) {
        this.payEnabled = payEnabled;
        this.dirty = true;
    }

    public boolean isBaltopHidden() {
        return baltopHidden;
    }

    public void setBaltopHidden(final boolean baltopHidden) {
        this.baltopHidden = baltopHidden;
        this.dirty = true;
    }

    public boolean isFrozen() {
        return frozen;
    }

    public void setFrozen(final boolean frozen) {
        this.frozen = frozen;
        this.dirty = true;
    }

    public Set<UUID> trusted() {
        return new HashSet<>(trusted);
    }

    public boolean isTrusted(final UUID uuid) {
        return uuid != null && trusted.contains(uuid);
    }

    public void addTrusted(final UUID uuid) {
        if (uuid != null && trusted.add(uuid)) {
            this.dirty = true;
        }
    }

    public void removeTrusted(final UUID uuid) {
        if (uuid != null && trusted.remove(uuid)) {
            this.dirty = true;
        }
    }

    public boolean isTrustedOnly() {
        return trustedModeFlag;
    }

    public void setTrustedOnly(final boolean trustedModeFlag) {
        this.trustedModeFlag = trustedModeFlag;
        this.dirty = true;
    }

    public String selectedBankId() {
        final String value = selectedBankId;
        return value == null || value.isBlank() ? null : value;
    }

    public void setSelectedBankId(final String selectedBankId) {
        this.selectedBankId = selectedBankId == null ? "" : selectedBankId.toLowerCase(Locale.ROOT);
        this.dirty = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public void markClean() {
        this.dirty = false;
    }
}
