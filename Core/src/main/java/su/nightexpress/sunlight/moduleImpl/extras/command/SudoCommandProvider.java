package su.nightexpress.sunlight.moduleImpl.extras.command;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import dev.jorel.commandapi.arguments.GreedyStringArgument;
import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.extras.ExtrasModule;
import su.nightexpress.sunlight.moduleImpl.extras.ExtrasPerms;

public class SudoCommandProvider extends CommandProvider<ExtrasModule> {

    private static final String PERMISSION = ExtrasPerms.COMMAND + ".sudo";

    private static final TextLocale DESCRIPTION = LangEntry.builder("Command.Sudo.Desc").text(
            "Force a player to run a command or chat.");

    public SudoCommandProvider(final ExtrasModule module) {
        super(module, "sudo");
    }

    @Override
    public void setup() {
        register(new CommandAPICommand("sudo")
                .withFullDescription(DESCRIPTION.text())
                .withPermission(PERMISSION)
                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                        info -> CommandArgumentConstants.onlinePlayerNames()),
                        new GreedyStringArgument("command"))
                .executes(this::execute));
    }

    private int execute(final CommandSender sender, final CommandArguments arguments) {
        String targetName = (String) arguments.get(CommandArgumentConstants.PLAYER);
        String input = (String) arguments.get("command");
        if (targetName == null || input == null || input.isBlank())
            return 0;
        Player target = su.nightexpress.sunlight.utils.Utils.getPlayer(targetName);
        if (target == null) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }
        input = input.trim();
        if (input.startsWith("/")) {
            this.module.plugin().getServer().dispatchCommand(target, input.substring(1));
        } else {
            target.chat(input);
        }
        return 1;
    }
}
