package su.nightexpress.sunlight.moduleImpl.economy.event;

import java.math.BigDecimal;
import org.bukkit.event.HandlerList;

import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

/**
 * Fired before an external withdrawal debits a player wallet (Vault withdraw, ...).
 * Cancelling aborts the withdrawal.
 */
public class EconomyWithdrawEvent extends AbstractEconomyTransactionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public EconomyWithdrawEvent(final UUID fromId, final String fromName, final UUID toId, final String toName,
            final Currency currency, final BigDecimal amount, final String reason) {
        super(TransactionType.WITHDRAW, fromId, fromName, toId, toName, currency,
                amount, BigDecimal.ZERO, BigDecimal.ZERO, amount, reason);
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
