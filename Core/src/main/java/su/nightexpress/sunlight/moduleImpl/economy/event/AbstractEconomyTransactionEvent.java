package su.nightexpress.sunlight.moduleImpl.economy.event;

import java.math.BigDecimal;
import org.bukkit.Bukkit;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;

import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

/**
 * Base class for pre-transaction economy events.
 * <p>
 * These events are fired on the calling thread <b>before</b> any balance is
 * mutated, after all validation has passed. Cancelling an event aborts the
 * transaction: no balance changes, no transaction log entry is written.
 * <p>
 * When fired off the primary thread (e.g. by an async Vault caller) the
 * event is marked asynchronous, so handlers must not touch Bukkit API that
 * is not thread-safe.
 */
public abstract class AbstractEconomyTransactionEvent extends Event implements Cancellable {

    protected final TransactionType type;
    protected final UUID fromId;
    protected final String fromName;
    protected final UUID toId;
    protected final String toName;
    protected final Currency currency;
    protected final BigDecimal gross;
    protected final BigDecimal fee;
    protected final BigDecimal tax;
    protected final BigDecimal net;
    protected final String reason;
    private boolean cancelled;

    protected AbstractEconomyTransactionEvent(final TransactionType type, final UUID fromId, final String fromName,
            final UUID toId, final String toName, final Currency currency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net, final String reason) {
        super(!Bukkit.isPrimaryThread());
        this.type = type;
        this.fromId = fromId;
        this.fromName = fromName;
        this.toId = toId;
        this.toName = toName;
        this.currency = currency;
        this.gross = gross;
        this.fee = fee;
        this.tax = tax;
        this.net = net;
        this.reason = reason == null ? "" : reason;
    }

    /**
     * Fires a pre-transaction event.
     *
     * @return {@code true} if the transaction may proceed, {@code false} if a listener cancelled it
     */
    public static boolean callPre(final AbstractEconomyTransactionEvent event) {
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public TransactionType type() {
        return this.type;
    }

    public UUID fromId() {
        return this.fromId;
    }

    public String fromName() {
        return this.fromName;
    }

    public UUID toId() {
        return this.toId;
    }

    public String toName() {
        return this.toName;
    }

    public Currency currency() {
        return this.currency;
    }

    public String currencyId() {
        return this.currency == null ? "" : this.currency.id();
    }

    public BigDecimal gross() {
        return this.gross;
    }

    public BigDecimal fee() {
        return this.fee;
    }

    public BigDecimal tax() {
        return this.tax;
    }

    public BigDecimal net() {
        return this.net;
    }

    public String reason() {
        return this.reason;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(final boolean cancelled) {
        this.cancelled = cancelled;
    }
}
