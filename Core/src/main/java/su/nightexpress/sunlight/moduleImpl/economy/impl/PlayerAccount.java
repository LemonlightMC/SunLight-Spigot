package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;

public class PlayerAccount extends EconomyAccount {

    private volatile boolean payEnabled = true;
    private final Set<UUID> trusted = ConcurrentHashMap.newKeySet();
    private volatile boolean trustedModeFlag = false;

    // Compact daily counters: key = "TYPE|currency".
    private long dailyDay;
    private final ConcurrentHashMap<String, Double> dailyAmounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Integer> dailyCounts = new ConcurrentHashMap<>();

    private volatile UUID selectedBankId = null;

    // Persisted (serialized with the account) so the daily reward survives restarts.
    private volatile long lastDailyRewardAt = 0L;

    private volatile double salaryOverrideAmount = 0;
    private volatile Currency salaryOverrideCurrency = null;

    // No-arg constructor for Gson deserialization.
    @SuppressWarnings("unused")
    private PlayerAccount() {
        super();
    }

    public PlayerAccount(final UUID ownerId, final String ownerName) {
        super(ownerId, ownerName);
        this.dailyDay = currentDay();
    }

    public EconomyResult<?> deposit(final Currency currency, final double amount) {
        if (amount <= 0D || !Double.isFinite(amount)) {
            return EconomyResult.fail(EconomyLang.ERROR_INVALID_AMOUNT);
        }
        if (currency == null) {
            return EconomyResult.fail(EconomyLang.ERROR_UNKNOWN_CURRENCY);
        }
        synchronized (this) {
            final double current = this.balances.getOrDefault(currency.id(), 0D);
            final double next = current + amount;
            if (!Double.isFinite(next) || next > currency.maxBalance()) {
                return EconomyResult.fail(EconomyLang.ERROR_MAX_BALANCE, TransactionType.DEPOSIT, this.id,
                        name, currency, amount,
                        0D, 0D, next);
            }
            final double normalizedNext = currency.normalize(next);
            this.balances.put(currency, normalizedNext);
            this.dirty = true;
            return EconomyResult.ok(TransactionType.DEPOSIT, this.id, name, currency, amount, 0D, 0D,
                    normalizedNext);
        }
    }

    public EconomyResult<?> withdraw(final Currency currency, final double amount, final boolean withTaxes) {
        if (amount <= 0D || !Double.isFinite(amount)) {
            return EconomyResult.fail(EconomyLang.ERROR_INVALID_AMOUNT);
        }
        if (currency == null) {
            return EconomyResult.fail(EconomyLang.ERROR_UNKNOWN_CURRENCY);
        }
        synchronized (this) {
            final double current = this.balances.getOrDefault(currency.id(), 0D);
            final double next = current - amount;
            if (!Double.isFinite(next) || next < currency.minBalance()) {
                return EconomyResult.fail(EconomyLang.ERROR_INSUFFICIENT_FUNDS, TransactionType.WITHDRAW, this.id,
                        name, currency, amount,
                        0D, 0D, next);
            }
            final double normalizedNext = currency.normalize(next);
            this.balances.put(currency, normalizedNext);
            this.dirty = true;
            return EconomyResult.ok(TransactionType.WITHDRAW, this.id, name, currency, amount, 0D, 0D,
                    normalizedNext);
        }
    }

    public EconomyResult<?> transfer(final Currency currency, final double amount, final PlayerAccount target,
            final boolean withTaxes) {
        if (amount <= 0D || !Double.isFinite(amount)) {
            return EconomyResult.fail(EconomyLang.ERROR_INVALID_AMOUNT);
        }
        if (currency == null) {
            return EconomyResult.fail(EconomyLang.ERROR_UNKNOWN_CURRENCY);
        }
        if (target == null) {
            return EconomyResult.fail(EconomyLang.ERROR_TARGET_NOT_FOUND);
        }
        synchronized (target) {
            final double targetCurrent = target.balances.getOrDefault(currency.id(), 0D);
            final double targetNext = currency.normalize(targetCurrent + amount);

            double currentNext = this.balances.getOrDefault(currency.id(), 0D);
            currentNext = currentNext - (targetNext - targetCurrent);
            if (currentNext < currency.minBalance()) {
                return EconomyResult.fail(EconomyLang.ERROR_INSUFFICIENT_FUNDS,
                        TransactionType.PAY, this.id, name, currency,
                        amount, 0D, 0D, currentNext);
            }
            currentNext = currency.normalize(currentNext);
            this.balances.put(currency, currentNext);
            this.dirty = true;

            target.balances.put(currency, targetNext);
            target.dirty = true;
            return EconomyResult.ok(TransactionType.PAY, this.id, name, currency, amount, 0d, 0d,
                    currentNext);
        }
    }

    public boolean isPayEnabled() {
        return payEnabled;
    }

    public void setPayEnabled(final boolean payEnabled) {
        this.payEnabled = payEnabled;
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

    public UUID selectedBankId() {
        return selectedBankId;
    }

    public void setSelectedBankId(final UUID selectedBankId) {
        if (this.selectedBankId == selectedBankId) {
            return;
        }
        this.selectedBankId = selectedBankId;
        this.dirty = true;
    }

    public long lastDailyRewardAt() {
        return this.lastDailyRewardAt;
    }

    public void setLastDailyRewardAt(final long lastDailyRewardAt) {
        this.lastDailyRewardAt = lastDailyRewardAt;
        this.dirty = true;
    }

    public Double salaryOverrideAmount() {
        return this.salaryOverrideAmount;
    }

    public Currency salaryOverrideCurrency() {
        return this.salaryOverrideCurrency;
    }

    public boolean hasSalaryOverride() {
        return this.salaryOverrideAmount != 0;
    }

    public void setSalaryOverride(double amount, final Currency currency) {
        amount = Math.max(0D, amount);
        if (Objects.equals(this.salaryOverrideAmount, amount)
                && Objects.equals(this.salaryOverrideCurrency, currency)) {
            return;
        }
        this.salaryOverrideAmount = amount;
        this.salaryOverrideCurrency = currency;
        this.dirty = true;
    }

    public void clearSalaryOverride() {
        if (this.salaryOverrideAmount != 0) {
            this.salaryOverrideAmount = 0;
            this.dirty = true;
        }
    }

    private static long currentDay() {
        return LocalDate.now(ZoneOffset.UTC).toEpochDay();
    }

    private static String dayKey(final TransactionType type, final String currencyId) {
        final String currency = Currency.prepare(currencyId);
        return (type == null ? "OTHER" : type.name()) + "|" + currency;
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

    public synchronized void resetDaily() {
        this.dailyDay = currentDay();
        this.dailyAmounts.clear();
        this.dailyCounts.clear();
        this.dirty = true;
    }

    public synchronized void recordDaily(final TransactionType type, final String currencyId, final double gross) {
        if (!Double.isFinite(gross) || gross < 0D) {
            return;
        }
        ensureDailyDay();
        final String key = dayKey(type, currencyId);
        this.dailyAmounts.merge(key, gross, Double::sum);
        this.dailyCounts.merge(key, 1, Integer::sum);
        this.dirty = true;
    }

    public synchronized double dailyTotal(final TransactionType type, final String currencyId) {
        ensureDailyDay();
        return this.dailyAmounts.getOrDefault(dayKey(type, currencyId), 0D);
    }

    public synchronized int dailyCount(final TransactionType type, final String currencyId) {
        ensureDailyDay();
        return this.dailyCounts.getOrDefault(dayKey(type, currencyId), 0);
    }

    public synchronized void pruneOldDaily() {
        ensureDailyDay();
    }
}
