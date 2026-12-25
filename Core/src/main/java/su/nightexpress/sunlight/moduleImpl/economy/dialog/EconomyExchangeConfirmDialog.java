package su.nightexpress.sunlight.moduleImpl.economy.dialog;

import org.bukkit.entity.Player;
import su.nightexpress.nightcore.bridge.dialog.wrap.WrappedDialog;
import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.DialogElementLocale;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.nightcore.ui.dialog.Dialogs;
import su.nightexpress.nightcore.ui.dialog.build.*;
import su.nightexpress.nightcore.ui.dialog.wrap.Dialog;
import su.nightexpress.nightcore.ui.dialog.wrap.DialogKey;
import su.nightexpress.nightcore.util.NumberUtil;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationExchangePending;

public class EconomyExchangeConfirmDialog extends Dialog<ConfirmationExchangePending> {

    private static final TextLocale TITLE = LangEntry.builder("Economy.Dialog.Confirm.Exchange.Title")
            .text("Confirm Exchange");

    public static final DialogKey<ConfirmationExchangePending> KEY = new DialogKey<>("economy_confirm_exchange");

    private final EconomyModule module;

    public EconomyExchangeConfirmDialog(final EconomyModule module) {
        this.module = module;
    }

    @Override
    public WrappedDialog create(final Player player, final ConfirmationExchangePending pending) {
        final DialogElementLocale body = LangEntry.builder("Economy.Dialog.Confirm.Exchange.Body").dialogElement(420,
                "From: " + pending.currency.name(),
                "To: " + pending.targetCurrency.name(),
                "Amount: " + pending.currency.format(pending.gross),
                "Fee: " + pending.currency.format(pending.fee),
                "Tax: " + pending.currency.format(pending.tax),
                "You receive: " + pending.targetCurrency.format(pending.net),
                "Rate: " + (pending.rate == null ? "0" : pending.rate.stripTrailingZeros().toPlainString()),
                "Spread: " + (pending.spread == null ? "0" : pending.spread.stripTrailingZeros().toPlainString()) + "%",
                "",
                "Do you want to proceed?");

        return Dialogs.builder()
                .base(DialogBases.builder(TITLE)
                        .body(DialogBodies.plainMessage(body))
                        .build())
                .type(DialogTypes.multiAction(DialogButtons.ok(), DialogButtons.back()).build())
                .handleResponse(DialogActions.OK, (viewer, identifier, nbtHolder) -> {
                    this.module.confirmationService().confirm(player.getUniqueId());
                    viewer.callback();
                })
                .build();
    }
}
