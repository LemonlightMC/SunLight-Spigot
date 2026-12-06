package su.nightexpress.sunlight.moduleImpl.voting.command;

import java.util.List;
import java.util.Map;

import org.bukkit.command.CommandSender;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.Argument;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.voting.VotingModule;
import su.nightexpress.sunlight.moduleImpl.voting.config.VotingLang;
import su.nightexpress.sunlight.moduleImpl.voting.config.VotingPerms;
import su.nightexpress.sunlight.moduleImpl.voting.model.VoteTemplate;

public class VotingPresetCommandProvider extends CommandProvider<VotingModule> {

    private static final String ARGUMENT_NAME = "name";

    public VotingPresetCommandProvider(VotingModule module) {
        super(module, "voting-preset");
    }

    @Override
    public void setup() {
        if (!this.module.settings().presetCommandsEnabled.get()) {
            return;
        }

        Map<String, String> commands = this.module.settings().presetCommands.get();
        if (commands == null || commands.isEmpty()) {
            return;
        }

        commands.forEach((commandName, templateId) -> {
            if (commandName == null || commandName.isBlank() || templateId == null || templateId.isBlank()) {
                return;
            }

            String cmd = commandName.trim().toLowerCase(java.util.Locale.ROOT);
            String templateKey = templateId.trim().toLowerCase(java.util.Locale.ROOT);

            register(new CommandAPICommand(cmd)
                    .withFullDescription(VotingLang.COMMAND_TEMPLATE_DESC.text())
                    .withPermission(VotingPerms.COMMAND_TEMPLATE)
                    .withOptionalArguments(nameArgument())
                    .executes((CommandSender sender, CommandArguments arguments) -> {
                        return this.execute(sender, arguments, templateKey);
                    }));
        });
    }

    private Argument<String> nameArgument() {
        return CommandArgumentConstants.greedy(ARGUMENT_NAME, info -> List.of());
    }

    private int execute(CommandSender sender, CommandArguments arguments, String templateId) {
        VoteTemplate template = this.module.getTemplate(templateId);
        if (template == null) {
            this.module.sendPrefixed(VotingLang.ERROR_UNKNOWN_TEMPLATE, sender, b -> b
                    .with(SLPlaceholders.GENERIC_TARGET, () -> templateId)
                    .with(SLPlaceholders.GENERIC_LIST,
                            () -> String.join(", ", this.module.getTemplates().keySet().stream().sorted().toList())));
            return 0;
        }

        if (!template.isPlayerAllowed() && !sender.hasPermission(VotingPerms.COMMAND_CREATE)
                && !sender.hasPermission(VotingPerms.MODULE + ".template." + template.getId())) {
            this.module.sendPrefixed(VotingLang.ERROR_TEMPLATE_LOCKED, sender,
                    b -> b.with(SLPlaceholders.GENERIC_TARGET, template::getId));
            return 0;
        }

        Object nameRaw = arguments.getOrDefaultUnchecked(ARGUMENT_NAME, null);
        String key = nameRaw instanceof String name && !name.isBlank() ? name : "";
        if (key.isBlank()) {
            // No key provided; let template creator generate one.
            key = "";
        } else {
            // Sanitize to a reasonable key when users pass names/reasons.
            key = key.trim().toLowerCase(java.util.Locale.ROOT).replace(' ', '-').replaceAll("[^a-z0-9_\\-]", "");
            if (key.length() > 64) {
                key = key.substring(0, 64);
            }
        }

        return this.module.createFromTemplate(sender, template, key) != null ? 1 : 0;
    }
}
