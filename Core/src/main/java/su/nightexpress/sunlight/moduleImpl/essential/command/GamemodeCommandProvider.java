package su.nightexpress.sunlight.moduleImpl.essential.command;

import org.bukkit.GameMode;
import org.bukkit.command.CommandSender;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.config.Lang;
import su.nightexpress.sunlight.moduleImpl.essential.EssentialModule;
import su.nightexpress.sunlight.moduleImpl.essential.EssentialPerms;

import static su.nightexpress.nightcore.util.Placeholders.PLAYER_DISPLAY_NAME;
import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;
import static su.nightexpress.sunlight.SLPlaceholders.GENERIC_TYPE;

public class GamemodeCommandProvider extends CommandProvider<EssentialModule> {

        private static final String PERM_SURVIVAL = EssentialPerms.COMMAND + ".gamemode.survival";
        private static final String PERM_SPECTATOR = EssentialPerms.COMMAND + ".gamemode.spectator";
        private static final String PERM_ADVENTURE = EssentialPerms.COMMAND + ".gamemode.adventure";
        private static final String PERM_CREATIVE = EssentialPerms.COMMAND + ".gamemode.creative";
        private static final String PERM_OTEHRS = EssentialPerms.COMMAND + ".gamemode.others";
        private static final String PERM_ROOT = EssentialPerms.COMMAND + ".gamemode.root";

        private static final TextLocale DESCRIPTION_ROOT = LangEntry.builder("Command.GameMode.Root.Desc")
                        .text("Game Mode commands.");
        private static final TextLocale DESCRIPTION_TYPE = LangEntry.builder("Command.GameMode.Type.Desc")
                        .text("Set Game Mode to " + GENERIC_TYPE + ".");

        private static final MessageLocale MESSAGE_SET_NOTIFY = LangEntry.builder("Command.GameMode.Notify")
                        .chatMessage(
                                        GRAY.wrap("Your Game Mode has been set to " + SOFT_YELLOW.wrap(GENERIC_TYPE)
                                                        + "."));

        private static final MessageLocale MESSAGE_SET_FEEDBACK = LangEntry
                        .builder("Command.GameMode.Target")
                        .chatMessage(
                                        GRAY.wrap("You have set " + WHITE.wrap(PLAYER_DISPLAY_NAME) + "'s Game Mode to "
                                                        + SOFT_YELLOW.wrap(GENERIC_TYPE) + "."));

        public GamemodeCommandProvider(final EssentialModule module) {
                super(module, "gamemode");
        }

        @Override
        public void setup() {
                register(new CommandAPICommand("gm")
                                .withFullDescription(DESCRIPTION_ROOT.text())
                                .withPermission(PERM_ROOT)
                                .withAliases("gamemode")
                                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                                .executes((sender, arguments) -> {
                                        return this.toggleGameMode(sender, arguments);
                                })
                                .withSubcommands(
                                                this.buildTypeCommand("survival", PERM_SURVIVAL,
                                                                GameMode.SURVIVAL),
                                                this.buildTypeCommand("spectator", PERM_SPECTATOR,
                                                                GameMode.SPECTATOR),
                                                this.buildTypeCommand("adventure", PERM_ADVENTURE,
                                                                GameMode.ADVENTURE),
                                                this.buildTypeCommand("creative", PERM_CREATIVE,
                                                                GameMode.CREATIVE)));
        }

        private int toggleGameMode(final CommandSender sender, final CommandArguments arguments) {
                final CommandArgumentConstants.Target target = CommandArgumentConstants.target(arguments);
                if (target == null) {
                        this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
                        return 0;
                }

                return target.runAs(this.module, sender, PERM_OTEHRS, (user, player) -> {
                        final GameMode current = player.getGameMode();
                        final GameMode next = (current == GameMode.CREATIVE || current == GameMode.SPECTATOR)
                                        ? GameMode.SURVIVAL
                                        : GameMode.CREATIVE;

                        final String needed = switch (next) {
                                case SURVIVAL -> PERM_SURVIVAL;
                                case CREATIVE -> PERM_CREATIVE;
                                case ADVENTURE -> PERM_ADVENTURE;
                                case SPECTATOR -> PERM_SPECTATOR;
                        };
                        if (!sender.hasPermission(needed)) {
                                this.module.sendPrefixed(CoreLang.ERROR_NO_PERMISSION, sender);
                                return;
                        }

                        module.setGamemode(player, next);

                        if (sender != player) {
                                this.module.sendPrefixed(MESSAGE_SET_FEEDBACK, sender,
                                                builder -> builder
                                                                .with(CommonPlaceholders.PLAYER.resolver(player))
                                                                .with(SLPlaceholders.GENERIC_TYPE, () -> Lang.GAME_MODE
                                                                                .getLocalized(next)));
                        }

                        if (!target.silent()) {
                                this.module.sendPrefixed(MESSAGE_SET_NOTIFY, player, builder -> builder
                                                .with(SLPlaceholders.GENERIC_TYPE,
                                                                () -> Lang.GAME_MODE.getLocalized(next)));
                        }
                });
        }

        private CommandAPICommand buildTypeCommand(final String name, final String permission, final GameMode mode) {
                return new CommandAPICommand(name)
                                .withFullDescription(DESCRIPTION_TYPE.text().replace(SLPlaceholders.GENERIC_TYPE,
                                                Lang.GAME_MODE.getLocalized(mode)))
                                .withPermission(permission)
                                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                                .executes((sender, arguments) -> {
                                        return this.changeGameMode(sender, arguments, mode);
                                });
        }

        private int changeGameMode(final CommandSender sender, final CommandArguments arguments, final GameMode mode) {
                final CommandArgumentConstants.Target target = CommandArgumentConstants.target(arguments);
                if (target == null) {
                        this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
                        return 0;
                }

                return target.runAs(this.module, sender, PERM_OTEHRS, (user, player) -> {
                        module.setGamemode(player, mode);

                        if (sender != player) {
                                this.module.sendPrefixed(MESSAGE_SET_FEEDBACK, sender,
                                                builder -> builder
                                                                .with(CommonPlaceholders.PLAYER.resolver(player))
                                                                .with(SLPlaceholders.GENERIC_TYPE, () -> Lang.GAME_MODE
                                                                                .getLocalized(mode)));
                        }

                        if (!target.silent()) {
                                this.module.sendPrefixed(MESSAGE_SET_NOTIFY, player, builder -> builder
                                                .with(SLPlaceholders.GENERIC_TYPE,
                                                                () -> Lang.GAME_MODE.getLocalized(mode)));
                        }
                });
        }
}
