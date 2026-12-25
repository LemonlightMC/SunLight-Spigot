package su.nightexpress.sunlight.moduleImpl.economy.dialog;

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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;

import java.math.BigDecimal;
import java.util.function.BiConsumer;

public class BankAmountDialog extends Dialog<BankAmountDialog.Data> {

    public record Data(BankAccount bank, Currency currency, String action, BiConsumer<Player, BigDecimal> onAmount) {
    }

    public static final DialogKey<Data> KEY = new DialogKey<>("economy_bank_amount");

    private static final TextLocale TITLE = LangEntry.builder("Economy.Dialog.BankAmount.Title").text("Bank Amount");
    private static final DialogElementLocale BODY = LangEntry.builder("Economy.Dialog.BankAmount.Body").dialogElement(
            400,
            "Bank: %bank%\nCurrency: %currency%\nAction: %action%\n\nEnter amount:");
    private static final TextLocale INPUT_AMOUNT = LangEntry.builder("Economy.Dialog.BankAmount.Input").text("Amount");

    private static final String JSON_AMOUNT = "amount";

    public BankAmountDialog() {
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
                        if (amount .signum() <= 0) {
                            throw new NumberFormatException();
                        }
                        viewer.callback();
                        data.onAmount().accept(player, amount);
                    } catch (final Exception e) {
                        EconomyLang.ERROR_INVALID_AMOUNT_SIMPLE.message().send(player);
                        viewer.callback();
                    }
                })
                .build();
    }
}
