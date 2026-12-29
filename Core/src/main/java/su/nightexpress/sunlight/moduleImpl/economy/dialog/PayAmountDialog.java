package su.nightexpress.sunlight.moduleImpl.economy.dialog;

import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.handleResult;

import java.math.BigDecimal;
import java.util.UUID;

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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultTransferPlayer;

public class PayAmountDialog extends Dialog<PayAmountDialog.Data> {

    public record Data(UUID targetId, String targetName, Currency currency) {
    }

    public static final DialogKey<Data> KEY = new DialogKey<>("economy_pay_amount");

    private static final TextLocale TITLE = LangEntry.builder("Economy.Dialog.PayAmount.Title")
            .text("Pay Amount");
    private static final DialogElementLocale BODY = LangEntry.builder("Economy.Dialog.PayAmount.Body")
            .dialogElement(400,
                    "Player: %target%\nCurrency: %currency%\n\nEnter amount to pay:");
    private static final TextLocale INPUT_AMOUNT = LangEntry.builder("Economy.Dialog.PayAmount.Input")
            .text("Amount");

    private static final String JSON_AMOUNT = "amount";

    private final EconomyModule module;

    public PayAmountDialog(final EconomyModule module) {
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
                        final EconomyResultTransferPlayer result = this.module.service().pay(
                                player.getUniqueId(),
                                player.getName(),
                                data.targetId(),
                                data.targetName(),
                                data.currency(),
                                amount,
                                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                player.hasPermission(EconomyPerms.BYPASS_FEE)
                                        || player.hasPermission(EconomyPerms.BYPASS_TAX));

                        if (handleResult(this.module, player, result)) {
                            return;
                        }
                        this.module.sendPrefixed(EconomyLang.PAY_SENT, player, b -> b
                                .with(EconomyPlaceholders.TARGET, data::targetName)
                                .with(EconomyPlaceholders.CURRENCY_NAME, data.currency()::name)
                                .with(EconomyPlaceholders.GROSS, () -> data.currency().format(result.gross))
                                .with(EconomyPlaceholders.FEE, () -> data.currency().format(result.fee))
                                .with(EconomyPlaceholders.TAX, () -> data.currency().format(result.tax))
                                .with(EconomyPlaceholders.NET, () -> data.currency().format(result.net)));

                        final Player tp = player.getServer().getPlayer(data.targetId());
                        if (tp != null) {
                            this.module.sendPrefixed(EconomyLang.PAY_RECEIVED, tp, b -> b
                                    .with(EconomyPlaceholders.PLAYER, player::getName)
                                    .with(EconomyPlaceholders.CURRENCY_NAME, data.currency()::name)
                                    .with(EconomyPlaceholders.NET, () -> data.currency().format(result.net)));
                        }
                    } catch (final Exception e) {
                        this.module.sendPrefixed(EconomyLang.ERROR_OPERATION_FAILED, player);
                        viewer.callback();
                    }
                })
                .build();
    }
}
