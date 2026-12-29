package su.nightexpress.sunlight.moduleImpl.economy.dialog;

import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.handleResult;

import java.math.BigDecimal;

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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultItemWithdraw;

public class ItemWithdrawAmountDialog extends Dialog<ItemWithdrawAmountDialog.Data> {

    public record Data(Currency currency) {
    }

    public static final DialogKey<Data> KEY = new DialogKey<>("economy_item_withdraw_amount");

    private static final TextLocale TITLE = LangEntry.builder("Economy.Dialog.ItemWithdrawAmount.Title")
            .text("Withdraw To Item");
    private static final DialogElementLocale BODY = LangEntry.builder("Economy.Dialog.ItemWithdrawAmount.Body")
            .dialogElement(400,
                    "Currency: %currency%\n\nEnter amount to withdraw as an item:");
    private static final TextLocale INPUT_AMOUNT = LangEntry.builder("Economy.Dialog.ItemWithdrawAmount.Input")
            .text("Amount");

    private static final String JSON_AMOUNT = "amount";

    private final EconomyModule module;

    public ItemWithdrawAmountDialog(final EconomyModule module) {
        this.module = module;
    }

    @Override
    public WrappedDialog create(final Player player, final Data data) {
        return Dialogs.builder()
                .base(DialogBases.builder(TITLE)
                        .body(DialogBodies.plainMessage(BODY))
                        .inputs(DialogInputs.text(JSON_AMOUNT, INPUT_AMOUNT).maxLength(32).build())
                        .build())
                .type(DialogTypes.multiAction(DialogButtons.ok(), DialogButtons.back()).build())
                .handleResponse(DialogActions.OK, (viewer, identifier, nbtHolder) -> {
                    final String raw = nbtHolder.getText(JSON_AMOUNT).orElse("");
                    try {
                        final BigDecimal amount = new BigDecimal(raw.replace(",", "."));
                        if (amount.signum() <= 0) {
                            throw new NumberFormatException();
                        }
                        viewer.callback();
                        final EconomyResultItemWithdraw result = this.module.service().withdrawToItem(
                                player.getUniqueId(), player.getName(), data.currency(), amount,
                                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                player.hasPermission(EconomyPerms.BYPASS_FEE)
                                        || player.hasPermission(EconomyPerms.BYPASS_TAX));

                        if (handleResult(this.module, player, result)) {
                            return;
                        }
                        if (result.confirmation != null) {
                            this.module.confirmationService().openConfirm(player, result.confirmation);
                            return;
                        }
                        result.sendMessage(this.module, player);
                    } catch (final Exception e) {
                        this.module.sendPrefixed(EconomyLang.ERROR_OPERATION_FAILED, player);
                        viewer.callback();
                    }
                })
                .build();
    }
}
