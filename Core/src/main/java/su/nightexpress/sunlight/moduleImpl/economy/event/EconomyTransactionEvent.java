package su.nightexpress.sunlight.moduleImpl.economy.event;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

public class EconomyTransactionEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final boolean pre;
    private final TransactionType type;
    private final UUID actor;
    private final String sourceId;
    private final String targetId;
    private final String currencyId;
    private final double gross;
    private final double fee;
    private final double tax;
    private final double net;
    private final String reason;
    private boolean cancelled;

    public EconomyTransactionEvent(boolean pre, TransactionType type, UUID actor, String sourceId, String targetId,
                                   String currencyId, double gross, double fee, double tax, double net, String reason) {
        super(true);
        this.pre = pre;
        this.type = type;
        this.actor = actor;
        this.sourceId = sourceId;
        this.targetId = targetId;
        this.currencyId = currencyId;
        this.gross = gross;
        this.fee = fee;
        this.tax = tax;
        this.net = net;
        this.reason = reason;
    }

    public boolean isPre() { return pre; }
    public TransactionType getType() { return type; }
    public UUID getActor() { return actor; }
    public String getSourceId() { return sourceId; }
    public String getTargetId() { return targetId; }
    public String getCurrencyId() { return currencyId; }
    public double getGross() { return gross; }
    public double getFee() { return fee; }
    public double getTax() { return tax; }
    public double getNet() { return net; }
    public String getReason() { return reason; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
