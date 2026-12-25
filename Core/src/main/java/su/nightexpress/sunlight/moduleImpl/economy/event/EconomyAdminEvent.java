package su.nightexpress.sunlight.moduleImpl.economy.event;

import org.bukkit.event.HandlerList;

import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

/**
 * Fired before an administrative balance change (give/take/set/reset, player or bank)
 * is applied. Cancelling aborts the operation. {@link #type()} is the concrete
 * {@code ADMIN_*} transaction type.
 */
public class EconomyAdminEvent extends AbstractEconomyTransactionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public EconomyAdminEvent(final TransactionType type, final UUID fromId, final String fromName,
            final UUID toId, final String toName, final Currency currency,
            final double gross, final double net, final String reason) {
        super(type == null ? TransactionType.ADMIN_GIVE : type, fromId, fromName, toId, toName, currency,
                gross, 0D, 0D, net, reason);
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
