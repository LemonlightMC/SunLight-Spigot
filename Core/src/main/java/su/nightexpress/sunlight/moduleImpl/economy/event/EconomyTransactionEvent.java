package su.nightexpress.sunlight.moduleImpl.economy.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.math.BigDecimal;
import java.util.UUID;

public class EconomyTransactionEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final TransactionRecord record;

    public EconomyTransactionEvent(final TransactionRecord record) {
        super(!org.bukkit.Bukkit.isPrimaryThread());
        this.record = record;
    }

    public TransactionRecord transaction() {
        return this.record;
    }

    public TransactionType type() {
        return this.record.type();
    }

    public UUID fromId() {
        return this.record.fromId();
    }

    public String fromName() {
        return this.record.fromName();
    }

    public UUID toId() {
        return this.record.toId();
    }

    public String toName() {
        return this.record.toName();
    }

    public String currencyId() {
        return this.record.currencyId();
    }

    public BigDecimal gross() {
        return this.record.gross();
    }

    public BigDecimal fee() {
        return this.record.fee();
    }

    public BigDecimal tax() {
        return this.record.tax();
    }

    public BigDecimal net() {
        return this.record.net();
    }

    public String note() {
        return this.record.note();
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
