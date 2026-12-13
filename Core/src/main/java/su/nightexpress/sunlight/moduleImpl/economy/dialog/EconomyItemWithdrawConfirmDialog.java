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
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationItemWithdrawPending;

public class EconomyItemWithdrawConfirmDialog extends Dialog<ConfirmationItemWithdrawPending> {

    private static final TextLocale TITLE = LangEntry.builder("Economy.Dialog.Confirm.ItemWithdraw.Title")
            .text("Confirm Item Withdrawal");

    public static final DialogKey<ConfirmationItemWithdrawPending> KEY = new DialogKey<>(
            "economy_confirm_item_withdraw");

    private final EconomyModule module;

    public EconomyItemWithdrawConfirmDialog(final EconomyModule module) {
        this.module = module;
    }

    @Override
    public WrappedDialog create(final Player player, final ConfirmationItemWithdrawPending pending) {
        final DialogElementLocale body = LangEntry.builder("Economy.Dialog.Confirm.ItemWithdraw.Body").dialogElement(
                420,
                "Currency: " + pending.currency.name(),
                "Amount: " + pending.currency.format(pending.gross),
                "Fee: " + pending.currency.format(pending.fee),
                "Tax: " + pending.currency.format(pending.tax),
                "Net: " + pending.currency.format(pending.net),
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
