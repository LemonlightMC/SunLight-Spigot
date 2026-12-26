package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.math.BigDecimal;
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
    private final ConcurrentHashMap<String, BigDecimal> dailyAmounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Integer> dailyCounts = new ConcurrentHashMap<>();

    private volatile UUID selectedBankId = null;

    // Persisted (serialized with the account) so the daily reward survives
    // restarts.
    private volatile long lastDailyRewardAt = 0L;
    private volatile long lastSalaryPaidAt = 0L;

    private volatile BigDecimal salaryOverrideAmount = null;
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

    public EconomyResult<?> deposit(final Currency currency, final BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            return EconomyResult.fail(EconomyLang.ERROR_INVALID_AMOUNT);
        }
        if (currency == null) {
            return EconomyResult.fail(EconomyLang.ERROR_UNKNOWN_CURRENCY);
        }
        synchronized (this) {
            final BigDecimal current = this.balances.getOrDefault(currency, BigDecimal.ZERO);
            final BigDecimal next = current.add(amount);
            if (next.compareTo(currency.maxBalance()) > 0) {
                return EconomyResult.fail(EconomyLang.ERROR_MAX_BALANCE, TransactionType.DEPOSIT, this.id,
                        name, currency, amount,
                        BigDecimal.ZERO, BigDecimal.ZERO, next);
            }
            final BigDecimal normalizedNext = currency.normalize(next);
            this.balances.put(currency, normalizedNext);
            this.markDirty();
            return EconomyResult.ok(TransactionType.DEPOSIT, this.id, name, currency, amount, BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    normalizedNext);
        }
    }

    public EconomyResult<?> withdraw(final Currency currency, final BigDecimal amount, final boolean withTaxes) {
        if (amount == null || amount.signum() <= 0) {
            return EconomyResult.fail(EconomyLang.ERROR_INVALID_AMOUNT);
        }
        if (currency == null) {
            return EconomyResult.fail(EconomyLang.ERROR_UNKNOWN_CURRENCY);
        }
        synchronized (this) {
            final BigDecimal current = this.balances.getOrDefault(currency, BigDecimal.ZERO);
            final BigDecimal next = current.subtract(amount);
            if (next.compareTo(currency.minBalance()) < 0) {
                return EconomyResult.fail(EconomyLang.ERROR_INSUFFICIENT_FUNDS, TransactionType.WITHDRAW, this.id,
                        name, currency, amount,
                        BigDecimal.ZERO, BigDecimal.ZERO, next);
            }
            final BigDecimal normalizedNext = currency.normalize(next);
            this.balances.put(currency, normalizedNext);
            this.markDirty();
            return EconomyResult.ok(TransactionType.WITHDRAW, this.id, name, currency, amount, BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    normalizedNext);
        }
    }

    public EconomyResult<?> transfer(final Currency currency, final BigDecimal amount, final PlayerAccount target,
            final boolean withTaxes) {
        if (amount == null || amount.signum() <= 0) {
            return EconomyResult.fail(EconomyLang.ERROR_INVALID_AMOUNT);
        }
        if (currency == null) {
            return EconomyResult.fail(EconomyLang.ERROR_UNKNOWN_CURRENCY);
        }
        if (target == null) {
            return EconomyResult.fail(EconomyLang.ERROR_TARGET_NOT_FOUND);
        }
        final PlayerAccount first;
        final PlayerAccount second;
        final int cmp = this.id.compareTo(target.id);
        if (cmp <= 0) {
            first = this;
            second = target;
        } else {
            first = target;
            second = this;
        }
        synchronized (first) {
            synchronized (second) {
                final BigDecimal targetCurrent = target.balances.getOrDefault(currency, BigDecimal.ZERO);
                final BigDecimal targetNext = currency.normalize(targetCurrent.add(amount));

                BigDecimal currentNext = this.balances.getOrDefault(currency, BigDecimal.ZERO);
                currentNext = currentNext.subtract(targetNext.subtract(targetCurrent));
                if (currentNext.compareTo(currency.minBalance()) < 0) {
                    return EconomyResult.fail(EconomyLang.ERROR_INSUFFICIENT_FUNDS,
                            TransactionType.PAY, this.id, name, currency,
                            amount, BigDecimal.ZERO, BigDecimal.ZERO, currentNext);
                }
                currentNext = currency.normalize(currentNext);
                this.balances.put(currency, currentNext);
                this.markDirty();

                target.balances.put(currency, targetNext);
                target.markDirty();
                return EconomyResult.ok(TransactionType.PAY, this.id, name, currency, amount, BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        currentNext);
            }
        }
    }

    public boolean isPayEnabled() {
        return payEnabled;
    }

    public void setPayEnabled(final boolean payEnabled) {
        this.payEnabled = payEnabled;
        this.markDirty();
    }

    public Set<UUID> trusted() {
        return new HashSet<>(trusted);
    }

    public int trustedCount() {
        return trusted.size();
    }

    public boolean isTrusted(final UUID uuid) {
        return uuid != null && trusted.contains(uuid);
    }

    public void addTrusted(final UUID uuid) {
        if (uuid != null && trusted.add(uuid)) {
            this.markDirty();
        }
    }

    public void removeTrusted(final UUID uuid) {
        if (uuid != null && trusted.remove(uuid)) {
            this.markDirty();
        }
    }

    public boolean isTrustedOnly() {
        return trustedModeFlag;
    }

    public void setTrustedOnly(final boolean trustedModeFlag) {
        this.trustedModeFlag = trustedModeFlag;
        this.markDirty();
    }

    public UUID selectedBankId() {
        return selectedBankId;
    }

    public void setSelectedBankId(final UUID selectedBankId) {
        if (this.selectedBankId == selectedBankId) {
            return;
        }
        this.selectedBankId = selectedBankId;
        this.markDirty();
    }

    public long lastDailyRewardAt() {
        return this.lastDailyRewardAt;
    }

    public void setLastDailyRewardAt(final long lastDailyRewardAt) {
        this.lastDailyRewardAt = lastDailyRewardAt;
        this.markDirty();
    }

    public long lastSalaryPaidAt() {
        return this.lastSalaryPaidAt;
    }

    public void setLastSalaryPaidAt(final long lastSalaryPaidAt) {
        this.lastSalaryPaidAt = lastSalaryPaidAt;
        this.markDirty();
    }

    public BigDecimal salaryOverrideAmount() {
        return this.salaryOverrideAmount;
    }

    public Currency salaryOverrideCurrency() {
        return this.salaryOverrideCurrency;
    }

    public boolean hasSalaryOverride() {
        return this.salaryOverrideAmount != null;
    }

    public void setSalaryOverride(final BigDecimal amount, final Currency currency) {
        if (Objects.equals(this.salaryOverrideAmount, amount)
                && Objects.equals(this.salaryOverrideCurrency, currency)) {
            return;
        }
        this.salaryOverrideAmount = amount.compareTo(BigDecimal.ZERO) <= 0 ? null : amount;
        this.salaryOverrideCurrency = currency;
        this.markDirty();
    }

    public void clearSalaryOverride() {
        if (this.salaryOverrideAmount != null) {
            this.salaryOverrideAmount = null;
            this.markDirty();
        }
        if (this.salaryOverrideCurrency != null) {
            this.salaryOverrideCurrency = null;
            this.markDirty();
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
            this.markDirty();
        }
    }

    public synchronized void resetDaily() {
        this.dailyDay = currentDay();
        this.dailyAmounts.clear();
        this.dailyCounts.clear();
        this.markDirty();
    }

    public synchronized void recordDaily(final TransactionType type, final String currencyId, final BigDecimal gross) {
        if (gross == null || gross.signum() < 0) {
            return;
        }
        ensureDailyDay();
        final String key = dayKey(type, currencyId);
        this.dailyAmounts.merge(key, gross, BigDecimal::add);
        this.dailyCounts.merge(key, 1, Integer::sum);
        this.markDirty();
    }

    public synchronized BigDecimal dailyTotal(final TransactionType type, final String currencyId) {
        ensureDailyDay();
        return this.dailyAmounts.getOrDefault(dayKey(type, currencyId), BigDecimal.ZERO);
    }

    public synchronized int dailyCount(final TransactionType type, final String currencyId) {
        ensureDailyDay();
        return this.dailyCounts.getOrDefault(dayKey(type, currencyId), 0);
    }

    public synchronized void pruneOldDaily() {
        ensureDailyDay();
    }
}
