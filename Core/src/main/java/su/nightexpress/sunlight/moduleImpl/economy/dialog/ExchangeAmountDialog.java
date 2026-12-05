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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;

public class ExchangeAmountDialog extends Dialog<ExchangeAmountDialog.Data> {

    public record Data(Currency from, Currency to) {}

    public static final DialogKey<Data> KEY = new DialogKey<>("economy_exchange_amount");

    private static final TextLocale TITLE = LangEntry.builder("Economy.Dialog.ExchangeAmount.Title").text("Exchange Amount");
    private static final DialogElementLocale BODY = LangEntry.builder("Economy.Dialog.ExchangeAmount.Body").dialogElement(400,
            "From: %from%\nTo: %to%\n\nEnter amount to exchange:");
    private static final TextLocale INPUT_AMOUNT = LangEntry.builder("Economy.Dialog.ExchangeAmount.Input").text("Amount");

    private static final String JSON_AMOUNT = "amount";

    private final EconomyModule module;

    public ExchangeAmountDialog(EconomyModule module) {
        this.module = module;
    }

    @Override
    public WrappedDialog create(Player player, Data data) {
        return Dialogs.builder()
                .base(DialogBases.builder(TITLE)
                        .body(DialogBodies.plainMessage(BODY))
                        .inputs(DialogInputs.text(JSON_AMOUNT, INPUT_AMOUNT).maxLength(32).build())
                        .build())
                .type(DialogTypes.multiAction(DialogButtons.ok(), DialogButtons.back()).build())
                .handleResponse(DialogActions.OK, (viewer, identifier, nbtHolder) -> {
                    String raw = nbtHolder.getText(JSON_AMOUNT).orElse("");
                    try {
                        double amount = Double.parseDouble(raw.replace(",", "."));
                        if (amount <= 0D) throw new NumberFormatException();
                        viewer.callback();
                        EconomyService.OperationResult res = module.service().exchange(player.getUniqueId(), data.from(), data.to(), amount,
                                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
                        if (res.confirmation != null) {
                            module.openConfirmDialog(player, res.confirmation);
                            return;
                        }
                        if (!res.success) {
                            player.sendMessage("§cExchange failed: " + res.messageKey);
                            return;
                        }
                        player.sendMessage("§aExchanged " + data.from().format(res.gross) + " to " + data.to().format(res.net) + ".");
                    } catch (Exception e) {
                        player.sendMessage("§cInvalid amount.");
                        viewer.callback();
                    }
                })
                .build();
    }
}
