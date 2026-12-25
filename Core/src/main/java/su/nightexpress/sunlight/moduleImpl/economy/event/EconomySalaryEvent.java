package su.nightexpress.sunlight.moduleImpl.economy.event;

import java.math.BigDecimal;
import org.bukkit.event.HandlerList;

import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

/**
 * Fired before a salary payout is executed (server-funded or bank-funded).
 * Cancelling skips that single payout.
 */
public class EconomySalaryEvent extends AbstractEconomyTransactionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public EconomySalaryEvent(final UUID fromId, final String fromName, final UUID toId, final String toName,
            final Currency currency, final BigDecimal amount, final String reason) {
        super(TransactionType.SALARY, fromId, fromName, toId, toName, currency,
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
