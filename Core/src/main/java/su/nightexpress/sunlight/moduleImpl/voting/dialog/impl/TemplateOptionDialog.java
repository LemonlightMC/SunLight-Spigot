package su.nightexpress.sunlight.moduleImpl.voting.dialog.impl;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import su.nightexpress.nightcore.bridge.dialog.wrap.WrappedDialog;
import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.DialogElementLocale;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.nightcore.ui.dialog.Dialogs;
import su.nightexpress.nightcore.ui.dialog.build.DialogActions;
import su.nightexpress.nightcore.ui.dialog.build.DialogBases;
import su.nightexpress.nightcore.ui.dialog.build.DialogBodies;
import su.nightexpress.nightcore.ui.dialog.build.DialogButtons;
import su.nightexpress.nightcore.ui.dialog.build.DialogInputs;
import su.nightexpress.nightcore.ui.dialog.build.DialogTypes;
import su.nightexpress.nightcore.ui.dialog.wrap.Dialog;
import su.nightexpress.sunlight.moduleImpl.voting.model.TemplateDraft;

public class TemplateOptionDialog extends Dialog<TemplateDraft> {

    private static final String JSON_KEY = "key";
    private static final String JSON_DISPLAY = "display";
    private static final String JSON_ICON = "icon";

    private static final TextLocale TITLE = LangEntry.builder("Voting.Dialog.Template.Option.Title")
            .text("Template Option");

    private static final DialogElementLocale BODY = LangEntry.builder("Voting.Dialog.Template.Option.Body")
            .dialogElement(400, "Configure a template option.", "", "Key is the option id, display is the label, icon is a material name.");

    private static final TextLocale INPUT_KEY = LangEntry.builder("Voting.Dialog.Template.Option.Input.Key")
            .text("Option Key");
    private static final TextLocale INPUT_DISPLAY = LangEntry.builder("Voting.Dialog.Template.Option.Input.Display")
            .text("Display Name");
    private static final TextLocale INPUT_ICON = LangEntry.builder("Voting.Dialog.Template.Option.Input.Icon")
            .text("Icon Material");

    @Override
    public @NotNull WrappedDialog create(@NotNull Player player, @NotNull TemplateDraft draft) {
        TemplateDraft.OptionDraft editing = null;
        String editingKey = draft.getEditingOptionKey();
        if (editingKey != null) {
            editing = draft.getOption(editingKey);
        }
        String initKey = editing == null ? "" : editing.getKey();
        String initDisplay = editing == null ? "" : editing.getDisplay();
        String initIcon = editing == null ? "PAPER" : editing.getIcon();

        return Dialogs.builder()
                .base(DialogBases.builder(TITLE)
                        .body(DialogBodies.plainMessage(BODY))
                        .inputs(
                                DialogInputs.text(JSON_KEY, INPUT_KEY).maxLength(64).initial(initKey).build(),
                                DialogInputs.text(JSON_DISPLAY, INPUT_DISPLAY).maxLength(64).initial(initDisplay).build(),
                                DialogInputs.text(JSON_ICON, INPUT_ICON).maxLength(64).initial(initIcon).build())
                        .build())
                .type(DialogTypes.multiAction(DialogButtons.ok()).exitAction(DialogButtons.back()).build())
                .handleResponse(DialogActions.OK, (viewer, identifier, nbtHolder) -> {
                    if (nbtHolder == null) return;
                    String key = nbtHolder.getText(JSON_KEY, "").trim();
                    String display = nbtHolder.getText(JSON_DISPLAY, "").trim();
                    String icon = nbtHolder.getText(JSON_ICON, "").trim();
                    if (key.isBlank()) {
                        viewer.callback();
                        return;
                    }
                    String original = draft.getEditingOptionKey();
                    if (original != null && draft.getOption(original) != null) {
                        draft.replaceOption(original, key, display, icon);
                    } else {
                        draft.addOption(key, display, icon);
                    }
                    draft.setEditingOptionKey(null);
                    viewer.callback();
                })
                .build();
    }
}
