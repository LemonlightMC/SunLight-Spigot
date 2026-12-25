package su.nightexpress.sunlight.moduleImpl.economy.event;

import java.math.BigDecimal;
import org.bukkit.event.HandlerList;

import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

/**
 * Fired before a player-to-player payment is executed. Cancelling aborts the payment.
 */
public class EconomyPayEvent extends AbstractEconomyTransactionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public EconomyPayEvent(final UUID fromId, final String fromName, final UUID toId, final String toName,
            final Currency currency, final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
        super(TransactionType.PAY, fromId, fromName, toId, toName, currency, gross, fee, tax, net, "pay");
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
