package su.nightexpress.sunlight.moduleImpl.economy.event;

import java.math.BigDecimal;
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
    private final BigDecimal rate;
    private final BigDecimal spread;

    public EconomyExchangeEvent(final UUID actorId, final String actorName,
            final Currency fromCurrency, final Currency toCurrency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal spread, final BigDecimal netTo, final BigDecimal rate) {
        super(TransactionType.EXCHANGE, actorId, actorName, actorId, actorName, fromCurrency,
                gross, fee, BigDecimal.ZERO, netTo, "exchange");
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

    public BigDecimal rate() {
        return this.rate;
    }

    public BigDecimal spread() {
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
