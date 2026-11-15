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

public class TemplateCreateDialog extends Dialog<TemplateDraft> {

    private static final String JSON_ID = "id";

    private static final TextLocale TITLE = LangEntry.builder("Voting.Dialog.Template.Create.Title")
            .text("Create Vote Template");

    private static final DialogElementLocale BODY = LangEntry.builder("Voting.Dialog.Template.Create.Body")
            .dialogElement(400, "Enter a unique template id.", "", "Lowercase letters, numbers, underscores and hyphens are recommended.");

    private static final TextLocale INPUT = LangEntry.builder("Voting.Dialog.Template.Create.Input")
            .text("Template ID");

    @Override
    public @NotNull WrappedDialog create(@NotNull Player player, @NotNull TemplateDraft draft) {
        return Dialogs.builder()
                .base(DialogBases.builder(TITLE)
                        .body(DialogBodies.plainMessage(BODY))
                        .inputs(DialogInputs.text(JSON_ID, INPUT).maxLength(64).initial(draft.getId()).build())
                        .build())
                .type(DialogTypes.multiAction(DialogButtons.ok()).exitAction(DialogButtons.back()).build())
                .handleResponse(DialogActions.OK, (viewer, identifier, nbtHolder) -> {
                    if (nbtHolder == null) return;
                    String id = nbtHolder.getText(JSON_ID, "").trim();
                    if (!id.isBlank()) {
                        draft.setId(id);
                        if (draft.getDisplay().isBlank() || draft.getDisplay().equals(draft.getOriginalId())) {
                            draft.setDisplay(id);
                        }
                    }
                    viewer.callback();
                })
                .build();
    }
}
