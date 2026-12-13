package su.nightexpress.sunlight.moduleImpl.economy.dialog;

import org.bukkit.Bukkit;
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
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationTransferPlayerPending;

public class EconomyPayConfirmDialog extends Dialog<ConfirmationTransferPlayerPending> {

    private static final TextLocale TITLE = LangEntry.builder("Economy.Dialog.Confirm.Pay.Title")
            .text("Confirm Payment");

    public static final DialogKey<ConfirmationTransferPlayerPending> KEY = new DialogKey<>("economy_confirm_pay");

    private final EconomyModule module;

    public EconomyPayConfirmDialog(final EconomyModule module) {
        this.module = module;
    }

    @Override
    public WrappedDialog create(final Player player, final ConfirmationTransferPlayerPending pending) {
        String target = Bukkit.getOfflinePlayer(pending.targetId).getName();
        if (target == null) {
            target = pending.targetId.toString();
        }

        final DialogElementLocale body = LangEntry.builder("Economy.Dialog.Confirm.Pay.Body").dialogElement(420,
                "Target: " + target,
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
