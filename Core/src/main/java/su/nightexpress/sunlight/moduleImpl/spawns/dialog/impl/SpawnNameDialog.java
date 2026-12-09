package su.nightexpress.sunlight.moduleImpl.spawns.dialog.impl;

import org.bukkit.entity.Player;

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
import su.nightexpress.sunlight.moduleImpl.spawns.model.Spawn;

public class SpawnNameDialog extends Dialog<Spawn> {

        private static final TextLocale TITLE = LangEntry.builder("Spawns.Dialog.SpawnName.Title").text(title("Spawn",
                        "Name"));

        private static final DialogElementLocale BODY = LangEntry.builder("Spawns.Dialog.SpawnName.Body").dialogElement(
                        400,
                        "Enter spawn name.");

        private static final TextLocale INPUT_NAME = LangEntry.builder("Spawns.Dialog.SpawnName.Input.Name")
                        .text("Name");

        private static final String JSON_NAME = "name";

        @Override

        public WrappedDialog create(final Player player, final Spawn spawn) {
                return Dialogs.builder()
                                .base(DialogBases.builder(TITLE)
                                                .body(DialogBodies.plainMessage(BODY))
                                                .inputs(DialogInputs.text(JSON_NAME, INPUT_NAME)
                                                                .initial(spawn.name()).maxLength(128)
                                                                .build())
                                                .build())
                                .type(DialogTypes.multiAction(DialogButtons.ok()).exitAction(DialogButtons.back())
                                                .build())
                                .handleResponse(DialogActions.OK, (viewer, identifier, nbtHolder) -> {
                                        if (nbtHolder == null)
                                                return;

                                        final String name = nbtHolder.getText(JSON_NAME, spawn.name());
                                        spawn.setName(name);
                                        spawn.markDirty();

                                        viewer.callback();
                                })
                                .build();
        }
}
