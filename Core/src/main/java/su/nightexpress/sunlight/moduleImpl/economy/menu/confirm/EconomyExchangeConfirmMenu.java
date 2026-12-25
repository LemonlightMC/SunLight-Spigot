package su.nightexpress.sunlight.moduleImpl.economy.menu.confirm;

import org.bukkit.entity.Player;
import su.nightexpress.nightcore.util.NumberUtil;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationExchangePending;

import java.util.List;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class EconomyExchangeConfirmMenu extends AbstractEconomyConfirmMenu<ConfirmationExchangePending> {

    public EconomyExchangeConfirmMenu(EconomyModule module) {
        super(module, "Confirm Exchange", ConfirmationExchangePending.class);
    }

    @Override
    protected String infoName() {
        return "Exchange Confirmation";
    }

    @Override
    protected List<String> infoLore(Player player, ConfirmationExchangePending pending) {
        return List.of(
                GRAY.wrap("From: " + WHITE.wrap(pending.currency.name())),
                GRAY.wrap("To: " + WHITE.wrap(pending.targetCurrency.name())),
                GRAY.wrap("Amount: " + WHITE.wrap(pending.currency.format(pending.gross))),
                GRAY.wrap("Fee: " + WHITE.wrap(pending.currency.format(pending.fee))),
                GRAY.wrap("Tax: " + WHITE.wrap(pending.currency.format(pending.tax))),
                GRAY.wrap("You receive: " + WHITE.wrap(pending.targetCurrency.format(pending.net))),
                GRAY.wrap("Rate: " + WHITE.wrap(pending.rate == null ? "0" : pending.rate.stripTrailingZeros().toPlainString())),
                GRAY.wrap("Spread: " + WHITE.wrap((pending.spread == null ? "0" : pending.spread.stripTrailingZeros().toPlainString()) + "%"))
        );
    }
}
