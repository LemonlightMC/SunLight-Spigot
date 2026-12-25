package su.nightexpress.sunlight.moduleImpl.economy.event;

import java.math.BigDecimal;
import org.bukkit.event.HandlerList;

import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.util.UUID;

/**
 * Fired before a withdrawal from a bank is executed. Cancelling aborts the withdrawal.
 * For Vault shared-account withdrawals the target is the server/treasury.
 */
public class EconomyBankWithdrawEvent extends AbstractEconomyTransactionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final BankAccount bank;

    public EconomyBankWithdrawEvent(final BankAccount bank, final UUID toId, final String toName,
            final Currency currency, final BigDecimal gross, final BigDecimal fee, final BigDecimal net) {
        super(TransactionType.BANK_WITHDRAW,
                bank == null ? null : bank.id(), bank == null ? null : bank.name(), toId, toName, currency,
                gross, fee, BigDecimal.ZERO, net, "bank_withdraw");
        this.bank = bank;
    }

    public BankAccount bank() {
        return this.bank;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
