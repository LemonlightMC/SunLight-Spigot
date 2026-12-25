package su.nightexpress.sunlight.moduleImpl.economy.event;

import java.math.BigDecimal;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

public class EconomyTransactionEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final boolean pre;
    private final TransactionRecord record;
    private boolean cancelled;

    public EconomyTransactionEvent(boolean pre, TransactionRecord record) {
        super(true);
        this.pre = pre;
        this.record = record;
    }

    public boolean isPre() {
        return pre;
    }

    public TransactionRecord transaction() {
        return record;
    }

    public TransactionType type() {
        return record.type();
    }

    public UUID fromId() {
        return record.sourceId();
    }

    public String fromName() {
        return record.sourceName();
    }

    public UUID toId() {
        return record.targetId();
    }

    public String toName() {
        return record.targetName();
    }

    public String currencyId() {
        return record.currencyId();
    }

    public BigDecimal gross() {
        return record.gross();
    }

    public BigDecimal fee() {
        return record.fee();
    }

    public BigDecimal tax() {
        return record.tax();
    }

    public BigDecimal net() {
        return record.net();
    }

    public String reason() {
        return record.reason();
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
