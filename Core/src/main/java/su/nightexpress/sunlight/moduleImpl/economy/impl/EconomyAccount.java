package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class EconomyAccount {

    protected UUID id;
    protected volatile String name;
    protected volatile boolean baltopHidden = false;
    protected volatile boolean frozen = false;

    protected final Map<Currency, Double> balances = new ConcurrentHashMap<>();

    protected transient volatile boolean dirty;

    public boolean isDirty() {
        return dirty;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public void markClean() {
        this.dirty = false;
    }

    // No-arg constructor for Gson deserialization.
    public EconomyAccount() {
    }

    public EconomyAccount(final UUID id, final String name) {
        if (id == null) {
            throw new IllegalArgumentException("The Id of an EconomyAccount cant be empty");
        }
        this.id = id;
        this.name = name == null ? "Unknown" : name.trim();
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public void setName(final String name) {
        if (name == null || name.isBlank()) {
            return;
        }
        this.name = name.trim();
        this.dirty = true;
    }

    public double getBalance(final Currency currency) {
        return currency == null ? 0d : this.balances.getOrDefault(currency, 0D);
    }

    public synchronized void setBalance(final Currency currency, final double amount) {
        this.balances.put(currency, amount);
        this.dirty = true;
    }

    public Map<Currency, Double> balances() {
        return balances;
    }

    public synchronized double totalBalance() {
        double total = 0;
        for (double value : balances.values()) {
            total += value;
        }
        return total;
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
}
