package su.nightexpress.sunlight.moduleImpl.economy.menu.confirm;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationTransferPlayerPending;

import java.util.List;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class EconomyPayConfirmMenu extends AbstractEconomyConfirmMenu<ConfirmationTransferPlayerPending> {

    public EconomyPayConfirmMenu(EconomyModule module) {
        super(module, "Confirm Payment", ConfirmationTransferPlayerPending.class);
    }

    @Override
    protected String infoName() {
        return "Payment Confirmation";
    }

    @Override
    protected List<String> infoLore(Player player, ConfirmationTransferPlayerPending pending) {
        String target = Bukkit.getOfflinePlayer(pending.targetId).getName();
        if (target == null)
            target = pending.targetId.toString();

        return List.of(
                GRAY.wrap("Target: " + WHITE.wrap(target)),
                GRAY.wrap("Currency: " + WHITE.wrap(pending.currency.name())),
                GRAY.wrap("Amount: " + WHITE.wrap(pending.currency.format(pending.gross))),
                GRAY.wrap("Fee: " + WHITE.wrap(pending.currency.format(pending.fee))),
                GRAY.wrap("Tax: " + WHITE.wrap(pending.currency.format(pending.tax))),
                GRAY.wrap("Net: " + WHITE.wrap(pending.currency.format(pending.net))));
    }
}
