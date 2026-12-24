package su.nightexpress.sunlight.command;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import dev.jorel.commandapi.SuggestionInfo;
import dev.jorel.commandapi.arguments.Argument;
import dev.jorel.commandapi.arguments.ArgumentSuggestions;
import dev.jorel.commandapi.arguments.CustomArgument;
import dev.jorel.commandapi.arguments.GreedyStringArgument;
import dev.jorel.commandapi.arguments.StringArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.util.placeholder.PlaceholderContext;
import su.nightexpress.sunlight.user.SunUser;
import su.nightexpress.sunlight.utils.Utils;
import su.nightexpress.sunlight.module.Module;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.playtime.model.PlaytimePeriod;

public final class CommandArgumentConstants {

    public static final String PLAYER = "player";
    public static final String NAME = "name";
    public static final String ACTION = "action";
    public static final String DATA = "data";
    public static final String PRESET = "preset";
    public static final String AMOUNT = "amount";
    public static final String TIME = "time";
    public static final String VALUE = "value";
    public static final String WORLD = "world";
    public static final String TYPE = "type";
    public static final String MODE = "mode";
    public static final String STATE = "state";
    public static final String ADDRESS = "address";
    public static final String ITEM = "item";
    public static final String RADIUS = "radius";
    public static final String LEVEL = "level";
    public static final String ENCHANT = "enchant";
    public static final String TEXT = "text";
    public static final String INDEX = "index";

    public static final String TARGET = "target";
    public static final String DESTINATION = "destination";
    public static final String INET_ADDRESS = "address";
    public static final String POSITION = "position";
    public static final String X = "x";
    public static final String Y = "y";
    public static final String Z = "z";

    public static final String FLAG_SILENT = "-s";
    public static final String FLAG_SILENT_LONG = "--silent";
    public static final String FLAG_FORCE = "-f";

    private CommandArgumentConstants() {
    }

    public static Argument<String> string(final String name,
            final Function<SuggestionInfo<CommandSender>, Collection<String>> suggestions) {
        return new StringArgument(name).replaceSuggestions(ArgumentSuggestions.stringCollection(suggestions));
    }

    public static Argument<String> greedy(final String name,
            final Function<SuggestionInfo<CommandSender>, Collection<String>> suggestions) {
        return new GreedyStringArgument(name).replaceSuggestions(ArgumentSuggestions.stringCollection(suggestions));
    }

    public static List<String> onlinePlayerNames() {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).sorted().toList();
    }

    public static Argument<String> playerArgument() {
        return new StringArgument("player").replaceSuggestions(ArgumentSuggestions.stringCollection(
                info -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList()));
    }

    public static Argument<PlaytimePeriod> periodArgument() {
        return new CustomArgument<PlaytimePeriod, String>(new StringArgument("period"), info -> {
            try {
                return PlaytimePeriod.valueOf(info.currentInput().toUpperCase(Locale.ROOT));
            } catch (final IllegalArgumentException e) {
                CoreLang.COMMAND_SYNTAX_GENERIC_ERROR.value().sendWith(info.sender(), replacer -> replacer
                        .with("argument", () -> info.currentInput()));
                return null;
            }
        }).replaceSuggestions(ArgumentSuggestions.strings(info -> Utils.getEnumNamesArray(PlaytimePeriod.class)));
    }

    public static UUID resolvePlayerId(final String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        final Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online.getUniqueId();
        }
        final OfflinePlayer off = Bukkit.getOfflinePlayer(name);
        if (off != null && (off.hasPlayedBefore() || off.isOnline()) && off.getUniqueId() != null) {
            return off.getUniqueId();
        }
        return null;
    }

    /**
     * The optional {@code [player] [-s]} part of a command, as typed after the
     * required
     * arguments.
     */
    public static Argument<String> targetArgument() {
        return greedy("target", info -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
    }

    public static Argument<String> targetArgument(
            final Function<SuggestionInfo<CommandSender>, Collection<String>> suggestions) {
        return greedy("target", suggestions);
    }

    public static Target target(final Module module,
            final CommandSender sender, final CommandArguments arguments, final String othersPermission) {
        final Object rawObj = arguments.get(TARGET);
        return target(module, sender, rawObj instanceof final String raw ? raw : null, othersPermission);
    }

    /**
     * Same as {@link #target(Module, CommandSender, CommandArguments, String)}
     * but reads the target from a raw string instead of the command arguments.
     * Useful for commands whose target is not stored under {@link #TARGET} or
     * that need to handle extra flags on their own.
     */
    public static Target target(final Module module,
            final CommandSender sender, final String raw, final String othersPermission) {
        final UUID senderId = sender instanceof final Player player ? player.getUniqueId() : null;
        if (raw == null || raw.isBlank()) {
            if (senderId == null) {
                module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
                return null;
            }
            return new Target(sender, senderId, false);
        }
        if (othersPermission != null && !sender.hasPermission(othersPermission)) {
            module.sendPrefixed(CoreLang.ERROR_NO_PERMISSION, sender);
            return null;
        }

        boolean silent = false;
        String playerName = null;
        for (final String token : raw.trim().split("\\s+")) {
            if (token.isBlank()) {
                continue;
            }
            final String lower = Utils.lowercase(token);
            if (lower.equals(FLAG_SILENT) || lower.equals(FLAG_SILENT_LONG)) {
                silent = true;
                continue;
            }
            if (playerName != null) {
                return null; // Ambiguous: two targets.
            }
            playerName = token;
        }
        if (playerName == null) {
            // Only flags were given, so the target is the sender.
            if (senderId == null) {
                module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
                return null;
            }
            return new Target(sender, senderId, silent);
        }
        if (sender.getName().equals(playerName)) {
            return new Target(sender, senderId, silent);
        }
        final UUID targetId = resolvePlayerId(playerName);
        if (targetId == null) {
            final String playerName2 = playerName;
            module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender,
                    b -> b.with(TARGET, () -> playerName2));
            return null;
        }
        return new Target(sender, senderId, targetId, playerName, targetId == senderId, silent);
    }

    public record Target(CommandSender sender, UUID senderId, UUID targetId, String targetName, Player targetPlayer,
            boolean isSameAsSender,
            boolean silent) {

        public Target(final CommandSender sender, final UUID senderId, final UUID targetId, final String targetName,
                final boolean isSameAsSender,
                final boolean silent) {
            this(sender, senderId, targetId, targetName, targetId == null ? null : Bukkit.getPlayer(targetId),
                    isSameAsSender, silent);
        }

        public Target(final CommandSender sender, final UUID senderId, final boolean silent) {
            this(sender, senderId, senderId, sender.getName(), (sender instanceof final Player player) ? player : null,
                    true, silent);
        }

        public boolean hasTarget() {
            return this.targetName != null;
        }

        public boolean isSameAsSender() {
            return isSameAsSender;
        }

        public Player senderPlayer() {
            if (sender instanceof final Player player) {
                return player;
            }
            return null;
        }

        public Player targetPlayer() {
            return targetPlayer;
        }

        public void sendMessage(final EconomyModule module, final MessageLocale message) {
            if (targetPlayer != null) {
                module.sendPrefixed(message, targetPlayer);
            }
        }

        public void sendMessage(final EconomyModule module, final MessageLocale message,
                final Consumer<PlaceholderContext.Builder> consumer) {
            if (targetPlayer != null) {
                module.sendPrefixed(message, targetPlayer, consumer);
            }
        }

        public boolean hasSenderPermission(final String perm) {
            return sender.hasPermission(perm);
        }

        public boolean hasTargetPermission(final String perm) {
            return targetPlayer != null && targetPlayer.hasPermission(perm);
        }

        /**
         * Resolves the target of a command and runs the given consumer on the main
         * thread with the target's loaded data.
         * <p>
         * Mirrors the legacy {@code CommandProvider} behaviour: no target and a
         * non-player sender is a usage error, a target other than the sender requires
         * {@code othersPermission}, vanished players are hidden, and offline targets
         * are saved again after the change.
         *
         * @return false when the command could not be dispatched.
         */
        public int runAs(final Module module, final CommandSender sender, final BiConsumer<SunUser, Player> consumer) {

            module.userManager().loadByNameAsync(targetName).thenCompose(userOptional -> {
                final SunUser user = userOptional.orElse(null);
                if (user == null) {
                    module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
                    return CompletableFuture.completedFuture(null);
                }

                return module.userManager().loadTargetPlayer(user).thenComposeAsync(targetUser -> {
                    if (targetUser == null
                            || !(!(sender instanceof final Player player) || player.canSee(targetUser))) {
                        module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
                        return CompletableFuture.completedFuture(null);
                    }

                    consumer.accept(user, targetUser);

                    return targetUser.isOnline() ? CompletableFuture.completedFuture(null)
                            : CompletableFuture.runAsync(targetUser::saveData);
                }, (executor) -> module.plugin().runTask(executor));
            }).whenComplete(Utils::printStacktrace);

            return 1;
        }
    }
}
