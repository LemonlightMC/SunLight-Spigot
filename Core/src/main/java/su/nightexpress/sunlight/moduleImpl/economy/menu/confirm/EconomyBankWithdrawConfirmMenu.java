package su.nightexpress.sunlight.moduleImpl.economy.menu.confirm;

import org.bukkit.entity.Player;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationBankPlayerTransferPending;

import java.util.List;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class EconomyBankWithdrawConfirmMenu extends AbstractEconomyConfirmMenu<ConfirmationBankPlayerTransferPending> {

    public EconomyBankWithdrawConfirmMenu(EconomyModule module) {
        super(module, "Confirm Bank Withdraw", ConfirmationBankPlayerTransferPending.class);
    }

    @Override
    protected String infoName() {
        return "Bank Withdraw Confirmation";
    }

    @Override
    protected List<String> infoLore(Player player, ConfirmationBankPlayerTransferPending pending) {
        return List.of(
                GRAY.wrap("Bank: " + WHITE.wrap(pending.bank.name())),
                GRAY.wrap("Currency: " + WHITE.wrap(pending.currency.name())),
                GRAY.wrap("Amount: " + WHITE.wrap(pending.currency.format(pending.gross))),
                GRAY.wrap("Fee: " + WHITE.wrap(pending.currency.format(pending.fee))),
                GRAY.wrap("Tax: " + WHITE.wrap(pending.currency.format(pending.tax))),
                GRAY.wrap("Net: " + WHITE.wrap(pending.currency.format(pending.net)))
        );
    }
}
