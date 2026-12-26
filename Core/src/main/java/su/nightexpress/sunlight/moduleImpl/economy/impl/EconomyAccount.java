package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class EconomyAccount {

    protected UUID id;
    protected volatile String name;
    protected volatile boolean baltopHidden = false;
    protected volatile boolean frozen = false;

    protected transient Map<Currency, BigDecimal> balances = new ConcurrentHashMap<>();
    // Preserve balances for currencies not currently loaded, to avoid dropping rows
    // on save.
    protected transient Map<String, BigDecimal> unknownCurrencyBalances = new ConcurrentHashMap<>();

    private transient Object lock = new Object();
    protected transient volatile boolean dirty;
    protected transient volatile long storageVersion = 0L;
    protected transient volatile long mutationVersion = 0L;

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

    public Object getLock() {
        return lock;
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
        this.markDirty();
    }

    public BigDecimal getBalance(final Currency currency) {
        if (currency == null) {
            return BigDecimal.ZERO;
        }
        final BigDecimal value = this.balances.get(currency);
        return value == null ? BigDecimal.ZERO : value;
    }

    public BigDecimal getBalance(final Currency currency, final BigDecimal def) {
        if (currency == null) {
            return def;
        }
        final BigDecimal value = this.balances.get(currency);
        return value == null ? def : value;
    }

    public synchronized void setBalance(final Currency currency, final BigDecimal amount) {
        this.balances().put(currency, amount == null ? BigDecimal.ZERO : amount);
        this.markDirty();
    }

    public Map<Currency, BigDecimal> balances() {
        if (this.balances == null) {
            this.balances = new ConcurrentHashMap<>();
        }
        return balances;
    }

    public Map<String, BigDecimal> unknownCurrencyBalances() {
        if (this.unknownCurrencyBalances == null) {
            this.unknownCurrencyBalances = new ConcurrentHashMap<>();
        }
        return this.unknownCurrencyBalances;
    }

    public synchronized BigDecimal totalBalance() {
        if (balances == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal total = BigDecimal.ZERO;
        for (final BigDecimal value : balances().values()) {
            if (value != null) {
                total = total.add(value);
            }
        }
        return total;
    }

    public boolean isBaltopHidden() {
        return baltopHidden;
    }

    public void setBaltopHidden(final boolean baltopHidden) {
        this.baltopHidden = baltopHidden;
        this.markDirty();
    }

    public boolean isFrozen() {
        return frozen;
    }

    public void setFrozen(final boolean frozen) {
        this.frozen = frozen;
        this.markDirty();
    }

    public boolean isDirty() {
        return dirty;
    }

    public synchronized void markDirty() {
        this.dirty = true;
        this.mutationVersion++;
    }

    public synchronized void markClean() {
        this.dirty = false;
    }

    public synchronized void markCleanIfUnchanged(final long mutationSnapshot) {
        if (this.dirty && this.mutationVersion == mutationSnapshot) {
            this.dirty = false;
        }
    }

    public long mutationVersion() {
        return this.mutationVersion;
    }

    public long storageVersion() {
        return this.storageVersion;
    }

    public void setStorageVersion(final long storageVersion) {
        this.storageVersion = Math.max(0L, storageVersion);
    }
}
