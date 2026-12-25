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

import java.util.function.BiConsumer;

public class BankSettingDialog extends Dialog<BankSettingDialog.Data> {

    public record Data(BiConsumer<Player, BigDecimal> onValue) {
    }

    public static final DialogKey<Data> KEY = new DialogKey<>("economy_bank_setting");

    private static final TextLocale TITLE = LangEntry.builder("Economy.Dialog.BankSetting.Title")
            .text("Bank Setting");
    private static final DialogElementLocale BODY = LangEntry.builder("Economy.Dialog.BankSetting.Body")
            .dialogElement(400, "Enter the new value.\n\nUse -1 to inherit the global value.");
    private static final TextLocale INPUT_VALUE = LangEntry.builder("Economy.Dialog.BankSetting.Input")
            .text("Value");

    private static final String JSON_VALUE = "value";

    public BankSettingDialog() {
    }

    @Override
    public WrappedDialog create(final Player player, final Data data) {
        return Dialogs.builder()
                .base(DialogBases.builder(TITLE)
                        .body(DialogBodies.plainMessage(BODY))
                        .inputs(DialogInputs.text(JSON_VALUE, INPUT_VALUE).maxLength(32).build())
                        .build())
                .type(DialogTypes.multiAction(DialogButtons.ok(), DialogButtons.back()).build())
                .handleResponse(DialogActions.OK, (viewer, identifier, nbtHolder) -> {
                    final String raw = nbtHolder.getText(JSON_VALUE).orElse("");
                    try {
                        final BigDecimal value = new BigDecimal(raw.replace(",", "."));
                        if (value.compareTo(BigDecimal.valueOf(-1)) < 0) {
                            throw new NumberFormatException();
                        }
                        viewer.callback();
                        data.onValue().accept(player, value);
                    } catch (final Exception e) {
                        EconomyLang.ERROR_INVALID_AMOUNT_SIMPLE.message().send(player);
                        viewer.callback();
                    }
                })
                .build();
    }
}
