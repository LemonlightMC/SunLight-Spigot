package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class EconomyAccount {

    private final UUID ownerId;
    private String ownerName;
    private final Map<String, Double> balances = new ConcurrentHashMap<>();
    private boolean payEnabled = true;
    private boolean baltopHidden = false;
    private boolean frozen = false;
    private final Set<UUID> trusted = ConcurrentHashMap.newKeySet();

    // Limits/cooldowns: key = yyyy-MM-dd|OP|CURRENCY, value = aggregate amount/count encoded as amount;count not needed now
    private final Map<String, Double> dailyTotals = new ConcurrentHashMap<>();
    private final Map<String, Integer> dailyCounts = new ConcurrentHashMap<>();
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();

    private String selectedBankId = "";

    private boolean dirty;

    public EconomyAccount(UUID ownerId, String ownerName) {
        this.ownerId = ownerId;
        this.ownerName = ownerName == null ? "Unknown" : ownerName;
    }

    public double getBalance(String currencyId) {
        return this.balances.getOrDefault(currencyId.toLowerCase(Locale.ROOT), 0D);
    }

    public void setBalance(String currencyId, double amount) {
        this.balances.put(currencyId.toLowerCase(Locale.ROOT), amount);
        this.dirty = true;
    }

    public boolean deposit(String currencyId, double amount, Currency currency) {
        if (amount <= 0D) return false;
        double next = getBalance(currencyId) + amount;
        if (next > currency.getMaxBalance()) return false;
        setBalance(currencyId, currency.normalize(next));
        return true;
    }

    public boolean withdraw(String currencyId, double amount, Currency currency) {
        if (amount <= 0D) return false;
        double current = getBalance(currencyId);
        double next = current - amount;
        if (next < currency.getMinBalance()) return false;
        setBalance(currencyId, currency.normalize(next));
        return true;
    }

    public boolean canReceiveFrom(UUID senderId, boolean requireTrustedMode) {
        if (!this.payEnabled) return false;
        if (!requireTrustedMode) return true;
        return this.trusted.contains(senderId);
    }

    private String dayKey(String op, String currencyId) {
        return LocalDate.now().toString() + "|" + op.toUpperCase(Locale.ROOT) + "|" + currencyId.toLowerCase(Locale.ROOT);
    }

    public synchronized void recordDaily(String op, String currencyId, double amount) {
        String k = dayKey(op, currencyId);
        dailyTotals.merge(k, Math.max(0D, amount), Double::sum);
        dailyCounts.merge(k, 1, Integer::sum);
        this.dirty = true;
    }

    public synchronized double getDailyTotal(String op, String currencyId) {
        return dailyTotals.getOrDefault(dayKey(op, currencyId), 0D);
    }

    public synchronized int getDailyCount(String op, String currencyId) {
        return dailyCounts.getOrDefault(dayKey(op, currencyId), 0);
    }

    public synchronized void pruneOldDaily() {
        String today = LocalDate.now().toString();
        dailyTotals.keySet().removeIf(k -> !k.startsWith(today + "|"));
        dailyCounts.keySet().removeIf(k -> !k.startsWith(today + "|"));
    }

    public boolean isOnCooldown(String key, long cooldownMillis) {
        if (cooldownMillis <= 0) return false;
        long last = cooldowns.getOrDefault(key, 0L);
        return System.currentTimeMillis() - last < cooldownMillis;
    }

    public long cooldownRemaining(String key, long cooldownMillis) {
        long last = cooldowns.getOrDefault(key, 0L);
        return Math.max(0L, cooldownMillis - (System.currentTimeMillis() - last));
    }

    public void touchCooldown(String key) {
        cooldowns.put(key, System.currentTimeMillis());
        this.dirty = true;
    }

    public UUID getOwnerId() { return ownerId; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; this.dirty = true; }
    public Map<String, Double> getBalances() { return new HashMap<>(balances); }
    public boolean isPayEnabled() { return payEnabled; }
    public void setPayEnabled(boolean payEnabled) { this.payEnabled = payEnabled; this.dirty = true; }
    public boolean isBaltopHidden() { return baltopHidden; }
    public void setBaltopHidden(boolean baltopHidden) { this.baltopHidden = baltopHidden; this.dirty = true; }
    public boolean isFrozen() { return frozen; }
    public void setFrozen(boolean frozen) { this.frozen = frozen; this.dirty = true; }
    public Set<UUID> getTrusted() { return new HashSet<>(trusted); }
    public boolean isTrusted(UUID uuid) { return trusted.contains(uuid); }
    public void addTrusted(UUID uuid) { if (trusted.add(uuid)) this.dirty = true; }
    public void removeTrusted(UUID uuid) { if (trusted.remove(uuid)) this.dirty = true; }
    public boolean isTrustedMode() { return !trusted.isEmpty() && !payEnabled == false && trustedModeFlag; }
    // explicit trusted-only receiving flag persisted separately for clarity
    private boolean trustedModeFlag = false;
    public boolean isTrustedOnly() { return trustedModeFlag; }
    public void setTrustedOnly(boolean trustedModeFlag) { this.trustedModeFlag = trustedModeFlag; this.dirty = true; }

    public Map<String, Double> getDailyTotals() { return new HashMap<>(dailyTotals); }
    public Map<String, Integer> getDailyCounts() { return new HashMap<>(dailyCounts); }
    public Map<String, Long> getCooldowns() { return new HashMap<>(cooldowns); }
    public String getSelectedBankId() { return selectedBankId == null || selectedBankId.isBlank() ? null : selectedBankId; }
    public void setSelectedBankId(String selectedBankId) { this.selectedBankId = selectedBankId == null ? "" : selectedBankId.toLowerCase(Locale.ROOT); this.dirty = true; }
    public void setDailyTotals(Map<String, Double> map) { dailyTotals.clear(); if (map!=null) dailyTotals.putAll(map); }
    public void setDailyCounts(Map<String, Integer> map) { dailyCounts.clear(); if (map!=null) dailyCounts.putAll(map); }
    public void setCooldowns(Map<String, Long> map) { cooldowns.clear(); if (map!=null) cooldowns.putAll(map); }

    public boolean isDirty() { return dirty; }
    public void markDirty() { this.dirty = true; }
    public void markClean() { this.dirty = false; }
}
