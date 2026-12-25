package su.nightexpress.sunlight.moduleImpl.economy.event;

import org.bukkit.event.HandlerList;

import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

/**
 * Fired before a currency exchange is executed. Cancelling aborts the exchange.
 * {@link #currency()} is the source currency being spent.
 */
public class EconomyExchangeEvent extends AbstractEconomyTransactionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Currency toCurrency;
    private final double rate;
    private final double spread;

    public EconomyExchangeEvent(final UUID actorId, final String actorName,
            final Currency fromCurrency, final Currency toCurrency,
            final double gross, final double fee, final double spread, final double netTo, final double rate) {
        super(TransactionType.EXCHANGE, actorId, actorName, actorId, actorName, fromCurrency,
                gross, fee, 0D, netTo, "exchange");
        this.toCurrency = toCurrency;
        this.spread = spread;
        this.rate = rate;
    }

    public Currency toCurrency() {
        return this.toCurrency;
    }

    public String toCurrencyId() {
        return this.toCurrency == null ? "" : this.toCurrency.id();
    }

    public double rate() {
        return this.rate;
    }

    public double spread() {
        return this.spread;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
