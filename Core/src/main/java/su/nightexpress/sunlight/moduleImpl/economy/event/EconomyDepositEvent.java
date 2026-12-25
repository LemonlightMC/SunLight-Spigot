package su.nightexpress.sunlight.moduleImpl.economy.event;

import java.math.BigDecimal;
import org.bukkit.event.HandlerList;

import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

/**
 * Fired before an external deposit credits a player wallet (Vault deposit, item redeem, ...).
 * Cancelling aborts the deposit. {@link #type()} distinguishes the origin
 * (e.g. {@code DEPOSIT} vs {@code ITEM_REDEEM}).
 */
public class EconomyDepositEvent extends AbstractEconomyTransactionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public EconomyDepositEvent(final TransactionType type, final UUID fromId, final String fromName,
            final UUID toId, final String toName, final Currency currency, final BigDecimal amount, final String reason) {
        super(type == null ? TransactionType.DEPOSIT : type, fromId, fromName, toId, toName, currency,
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
