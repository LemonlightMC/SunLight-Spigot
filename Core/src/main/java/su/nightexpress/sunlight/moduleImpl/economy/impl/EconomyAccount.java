package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.time.Instant;
import java.time.LocalDate;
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
    private String ownerName;
    private final Map<String, Double> balances = new ConcurrentHashMap<>();
    private boolean payEnabled = true;
    private boolean baltopHidden = false;
    private boolean frozen = false;
    private final Set<UUID> trusted = ConcurrentHashMap.newKeySet();

    private final Map<String, TransactionRecord> dailyTransactions = new ConcurrentHashMap<>();

    private String selectedBankId = "";

    private transient boolean dirty;

    // No-arg constructor for Gson deserialization.
    @SuppressWarnings("unused")
    private EconomyAccount() {
    }

    public EconomyAccount(final UUID ownerId, final String ownerName) {
        this.ownerId = ownerId;
        this.ownerName = ownerName == null ? "Unknown" : ownerName;
    }

    public EconomyResult deposit(String currencyId, final double amount, final Currency currency) {
        if (amount <= 0D) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_ACCOUNT);
        }
        currencyId = Currency.prepare(currencyId);
        final double current = this.balances.getOrDefault(currencyId, 0d);
        final double normalizedNext = currency.normalize(current + amount);
        if (current + amount > currency.maxBalance()) {
            return EconomyResult.warn(EconomyResultMessage.MAX_BALANCE, amount, current, normalizedNext);
        }
        this.balances.put(currencyId, normalizedNext);
        this.dirty = true;
        return EconomyResult.ok(amount, current, normalizedNext);
    }

    public EconomyResult withdraw(String currencyId, final double amount, final Currency currency) {
        if (amount <= 0D) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_ACCOUNT);
        }
        currencyId = Currency.prepare(currencyId);
        final double current = this.balances.getOrDefault(currencyId, 0d);
        final double normalizedNext = currency.normalize(current - amount);
        if (current - amount > currency.minBalance()) {
            return EconomyResult.warn(EconomyResultMessage.MIN_BALANCE, amount, current, normalizedNext);
        }
        this.balances.put(currencyId, normalizedNext);
        this.dirty = true;
        return EconomyResult.ok(amount, current, normalizedNext);
    }

    public boolean canReceiveFrom(final UUID senderId, final boolean requireTrustedMode) {
        if (!this.payEnabled) {
            return false;
        }
        if (!requireTrustedMode) {
            return true;
        }
        return this.trusted.contains(senderId);
    }

    public synchronized void recordDaily(final TransactionRecord record) {
        dailyTransactions.put(record.id(), record);
        this.dirty = true;
    }

    public synchronized void pruneOldDaily() {
        final Instant today = LocalDate.now().atStartOfDay().toInstant(java.time.ZoneOffset.UTC);
        dailyTransactions.entrySet().removeIf(entry -> {
            return entry.getValue().timestamp().isBefore(today);
        });
        this.dirty = true;
    }

    public UUID ownerId() {
        return ownerId;
    }

    public String ownerName() {
        return ownerName;
    }

    public void setOwnerName(final String ownerName) {
        this.ownerName = ownerName;
        this.dirty = true;
    }

    public double getBalance(final String currencyId) {
        return this.balances.getOrDefault(Currency.prepare(currencyId), 0D);
    }

    public void setBalance(final String currencyId, final double amount) {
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
        return trusted.contains(uuid);
    }

    public void addTrusted(final UUID uuid) {
        if (trusted.add(uuid))
            this.dirty = true;
    }

    public void removeTrusted(final UUID uuid) {
        if (trusted.remove(uuid))
            this.dirty = true;
    }

    public boolean isTrustedMode() {
        return !trusted.isEmpty() && !payEnabled == false && trustedModeFlag;
    }

    // explicit trusted-only receiving flag persisted separately for clarity
    private boolean trustedModeFlag = false;

    public boolean isTrustedOnly() {
        return trustedModeFlag;
    }

    public void setTrustedOnly(final boolean trustedModeFlag) {
        this.trustedModeFlag = trustedModeFlag;
        this.dirty = true;
    }

    public String selectedBankId() {
        return selectedBankId == null || selectedBankId.isBlank() ? null : selectedBankId;
    }

    public void setSelectedBankId(final String selectedBankId) {
        this.selectedBankId = selectedBankId == null ? "" : selectedBankId.toLowerCase(Locale.ROOT);
        this.dirty = true;
    }

    public Map<String, TransactionRecord> dailyTransactions() {
        return dailyTransactions;
    }

    public void setDailyTransactions(final Map<String, TransactionRecord> map) {
        this.dailyTransactions.clear();
        this.dailyTransactions.putAll(map);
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
