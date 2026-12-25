package su.nightexpress.sunlight.moduleImpl.economy.event;

import org.bukkit.event.HandlerList;

import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

/**
 * Fired before balance is withdrawn as a physical currency item. Cancelling aborts the withdrawal.
 */
public class EconomyItemWithdrawEvent extends AbstractEconomyTransactionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public EconomyItemWithdrawEvent(final UUID actorId, final String actorName,
            final Currency currency, final double gross, final double fee) {
        super(TransactionType.ITEM_WITHDRAW, actorId, actorName, null, null, currency,
                gross, fee, 0D, gross, "item_withdraw");
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
