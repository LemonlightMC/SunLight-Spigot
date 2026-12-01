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
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService;

public class EconomyConfirmDialog extends Dialog<ConfirmationService.Pending> {

    private static final TextLocale TITLE = LangEntry.builder("Economy.Dialog.Confirm.Title").text("Confirm Operation");
    private static final DialogElementLocale BODY = LangEntry.builder("Economy.Dialog.Confirm.Body").dialogElement(420,
            "Operation: %operation%\nTarget: %target%\nCurrency: %currency%\nGross: %gross%\nFee: %fee%\nTax: %tax%\nNet: %net%\n\nDo you want to proceed?");

    public static final DialogKey<ConfirmationService.Pending> CONFIRM = new DialogKey<>("economy_confirm");

    private final EconomyModule module;

    public EconomyConfirmDialog(EconomyModule module) {
        this.module = module;
    }

    @Override
    public WrappedDialog create(Player player, ConfirmationService.Pending pending) {
        DialogElementLocale body = BODY; // text already loaded by lang system; placeholders shown in chat too
        return Dialogs.builder()
                .base(DialogBases.builder(TITLE)
                        .body(DialogBodies.plainMessage(body))
                        .build())
                .type(DialogTypes.multiAction(DialogButtons.ok(), DialogButtons.back()).build())
                .handleResponse(DialogActions.OK, (viewer, identifier, nbtHolder) -> {
                    module.service().getConfirmations().confirm(player.getUniqueId());
                    viewer.callback();
                })
                .build();
    }
}
