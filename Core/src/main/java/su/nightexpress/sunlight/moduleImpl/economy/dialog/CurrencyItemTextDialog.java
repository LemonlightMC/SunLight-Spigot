package su.nightexpress.sunlight.moduleImpl.economy.dialog;

import org.bukkit.entity.Player;
import su.nightexpress.nightcore.bridge.dialog.wrap.WrappedDialog;
import su.nightexpress.nightcore.bridge.dialog.wrap.input.text.WrappedMultilineOptions;
import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.DialogElementLocale;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.nightcore.ui.dialog.Dialogs;
import su.nightexpress.nightcore.ui.dialog.build.*;
import su.nightexpress.nightcore.ui.dialog.wrap.Dialog;
import su.nightexpress.nightcore.ui.dialog.wrap.DialogKey;

import java.util.function.BiConsumer;

public class CurrencyItemTextDialog extends Dialog<CurrencyItemTextDialog.Data> {

    public record Data(String initial, boolean multiline, BiConsumer<Player, String> onValue) {
    }

    public static final DialogKey<Data> KEY = new DialogKey<>("economy_currency_item_text");

    private static final TextLocale TITLE = LangEntry.builder("Economy.Dialog.CurrencyItem.Title")
            .text("Currency Item");
    private static final DialogElementLocale BODY = LangEntry.builder("Economy.Dialog.CurrencyItem.Body")
            .dialogElement(400,
                    "Enter the new value.\n\nLeave empty or type 'none' to clear it and use the default.\n\nName/lore placeholders: %amount%, %name%, %name_plural%, %symbol%, %id%.");
    private static final TextLocale INPUT_VALUE = LangEntry.builder("Economy.Dialog.CurrencyItem.Input")
            .text("Value");

    private static final String JSON_VALUE = "value";

    public CurrencyItemTextDialog() {
    }

    @Override
    public WrappedDialog create(final Player player, final Data data) {
        final var input = DialogInputs.text(JSON_VALUE, INPUT_VALUE).maxLength(256);
        if (data.initial() != null && !data.initial().isBlank()) {
            input.initial(data.initial());
        }
        if (data.multiline()) {
            input.multiline(new WrappedMultilineOptions(5, 50));
        }
        return Dialogs.builder()
                .base(DialogBases.builder(TITLE)
                        .body(DialogBodies.plainMessage(BODY))
                        .inputs(input.build())
                        .build())
                .type(DialogTypes.multiAction(DialogButtons.ok(), DialogButtons.back()).build())
                .handleResponse(DialogActions.OK, (viewer, identifier, nbtHolder) -> {
                    final String raw = nbtHolder == null ? "" : nbtHolder.getText(JSON_VALUE).orElse("");
                    viewer.callback();
                    data.onValue().accept(player, raw == null ? "" : raw);
                })
                .build();
    }
}
