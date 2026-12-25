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

    protected final Map<Currency, BigDecimal> balances = new ConcurrentHashMap<>();

    protected transient volatile boolean dirty;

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

    public BigDecimal getBalance(final Currency currency) {
        if (currency == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal value = this.balances.get(currency);
        return value == null ? BigDecimal.ZERO : value;
    }

    public BigDecimal getBalance(final Currency currency, final BigDecimal def) {
        if (currency == null) {
            return def;
        }
        BigDecimal value = this.balances.get(currency);
        return value == null ? def : value;
    }

    public synchronized void setBalance(final Currency currency, final BigDecimal amount) {
        this.balances.put(currency, amount == null ? BigDecimal.ZERO : amount);
        this.dirty = true;
    }

    public Map<Currency, BigDecimal> balances() {
        return balances;
    }

    public synchronized BigDecimal totalBalance() {
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal value : balances.values()) {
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
        this.dirty = true;
    }

    public boolean isFrozen() {
        return frozen;
    }

    public void setFrozen(final boolean frozen) {
        this.frozen = frozen;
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
