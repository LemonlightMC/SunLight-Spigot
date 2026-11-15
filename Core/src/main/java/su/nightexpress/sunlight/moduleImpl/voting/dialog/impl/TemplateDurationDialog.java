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
import su.nightexpress.sunlight.utils.TimeUtil;

public class TemplateDurationDialog extends Dialog<TemplateDraft> {

    private static final String JSON_VALUE = "value";

    private static final TextLocale TITLE = LangEntry.builder("Voting.Dialog.Template.Duration.Title")
            .text("Template Duration");

    private static final DialogElementLocale BODY = LangEntry.builder("Voting.Dialog.Template.Duration.Body")
            .dialogElement(400, "How long should polls from this template stay open?", "", "Examples: 30s, 5m, 1h, 7d.");

    private static final TextLocale INPUT = LangEntry.builder("Voting.Dialog.Template.Duration.Input")
            .text("Duration");

    @Override
    public @NotNull WrappedDialog create(@NotNull Player player, @NotNull TemplateDraft draft) {
        return Dialogs.builder()
                .base(DialogBases.builder(TITLE)
                        .body(DialogBodies.plainMessage(BODY))
                        .inputs(DialogInputs.text(JSON_VALUE, INPUT).maxLength(16)
                                .initial(draft.getDurationSeconds() + "s").build())
                        .build())
                .type(DialogTypes.multiAction(DialogButtons.ok()).exitAction(DialogButtons.back()).build())
                .handleResponse(DialogActions.OK, (viewer, identifier, nbtHolder) -> {
                    if (nbtHolder == null) return;
                    String raw = nbtHolder.getText(JSON_VALUE, "").trim();
                    long seconds = TimeUtil.parseDurationSeconds(raw);
                    if (seconds > 0L) {
                        draft.setDurationSeconds((int) Math.min(seconds, Integer.MAX_VALUE));
                    }
                    viewer.callback();
                })
                .build();
    }
}
