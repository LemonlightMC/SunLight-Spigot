package su.nightexpress.sunlight.moduleImpl.friends.command;

import java.util.Collection;
import java.util.List;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.api.provider.mode.ToggleMode;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.friends.FriendToggle;
import su.nightexpress.sunlight.moduleImpl.friends.FriendsConfig;
import su.nightexpress.sunlight.moduleImpl.friends.FriendsModule;
import su.nightexpress.sunlight.moduleImpl.friends.config.FriendsLang;
import su.nightexpress.sunlight.moduleImpl.friends.config.FriendsPerms;
import su.nightexpress.sunlight.moduleImpl.friends.repository.FriendRequest;
import su.nightexpress.sunlight.utils.Utils;

/**
 * {@code /friend} and everything under it.
 * <p>
 * The root takes no argument and opens the menu when that is enabled, so the
 * menu is the default
 * surface and every action still has a command form for players who prefer one.
 */
public class FriendsCommandProvider extends CommandProvider<FriendsModule> {

    private static final String COMMAND_ROOT = "friend";

    private static final String COMMAND_ADD = "add";
    private static final String COMMAND_REMOVE = "remove";
    private static final String COMMAND_ACCEPT = "accept";
    private static final String COMMAND_DECLINE = "decline";
    private static final String COMMAND_CANCEL = "cancel";
    private static final String COMMAND_LIST = "list";
    private static final String COMMAND_PENDING = "pending";
    private static final String COMMAND_BLOCKED = "blocked";
    private static final String COMMAND_BLOCK = "block";
    private static final String COMMAND_UNBLOCK = "unblock";
    private static final String COMMAND_TOGGLE = "toggle";
    private static final String COMMAND_ON = "on";
    private static final String COMMAND_OFF = "off";
    private static final String COMMAND_JUMP = "jump";
    private static final String COMMAND_MESSAGE = "message";
    private static final String COMMAND_FAVORITE = "favorite";

    public FriendsCommandProvider(final FriendsModule module) {
        super(module, "friends");
    }

    @Override
    public void setup() {
        this.register(new CommandAPICommand(COMMAND_ROOT)
                .withFullDescription(FriendsLang.COMMAND_ROOT_DESC.text())
                .withPermission(FriendsPerms.COMMAND_FRIENDS_ROOT)
                .withAliases("friends", "f", "buddy", "bff")
                .withSubcommands(
                        new CommandAPICommand(COMMAND_ADD)
                                .withFullDescription(FriendsLang.COMMAND_ADD_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_ADD)
                                .withRequirement(sender -> sender instanceof Player)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                        info -> this.friendSuggestions(info.sender())))
                                .executes(this::addFriend),
                        new CommandAPICommand(COMMAND_REMOVE)
                                .withFullDescription(FriendsLang.COMMAND_REMOVE_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_REMOVE)
                                .withRequirement(sender -> sender instanceof Player)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                        info -> this.friendSuggestions(info.sender())))
                                .executes(this::removeFriend)
                                .withAliases("delete", "rm"),
                        new CommandAPICommand(COMMAND_ACCEPT)
                                .withFullDescription(FriendsLang.COMMAND_ACCEPT_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_ACCEPT)
                                .withRequirement(sender -> sender instanceof Player)
                                .withOptionalArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                        info -> this.incomingSuggestions(info.sender())))
                                .executes(this::acceptRequest)
                                .withAliases("yes"),
                        new CommandAPICommand(COMMAND_DECLINE)
                                .withFullDescription(FriendsLang.COMMAND_DECLINE_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_DECLINE)
                                .withRequirement(sender -> sender instanceof Player)
                                .withOptionalArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                        info -> this.incomingSuggestions(info.sender())))
                                .executes(this::declineRequest)
                                .withAliases("no", "deny"),
                        new CommandAPICommand(COMMAND_CANCEL)
                                .withFullDescription(FriendsLang.COMMAND_CANCEL_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_CANCEL)
                                .withRequirement(sender -> sender instanceof Player)
                                .withOptionalArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                        info -> this.outgoingSuggestions(info.sender())))
                                .executes(this::cancelRequest),
                        new CommandAPICommand(COMMAND_LIST)
                                .withFullDescription(FriendsLang.COMMAND_LIST_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_LIST)
                                .withRequirement(sender -> sender instanceof Player)
                                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                                .executes(this::listFriends),
                        new CommandAPICommand(COMMAND_PENDING)
                                .withFullDescription(FriendsLang.COMMAND_PENDING_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_PENDING)
                                .withRequirement(sender -> sender instanceof Player)
                                .executes((sender, arguments) -> {
                                    this.module.openPending((Player) sender);
                                    return 1;
                                })
                                .withAliases("requests"),
                        new CommandAPICommand(COMMAND_BLOCKED)
                                .withFullDescription(FriendsLang.COMMAND_BLOCKED_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_BLOCKED)
                                .withRequirement(sender -> sender instanceof Player)
                                .executes((sender, arguments) -> {
                                    this.module.openBlocked((Player) sender);
                                    return 1;
                                }),
                        new CommandAPICommand(COMMAND_BLOCK)
                                .withFullDescription(FriendsLang.COMMAND_BLOCK_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_BLOCK)
                                .withRequirement(sender -> sender instanceof Player)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                        info -> this.friendSuggestions(info.sender())))
                                .executes(this::blockPlayer),
                        new CommandAPICommand(COMMAND_UNBLOCK)
                                .withFullDescription(FriendsLang.COMMAND_UNBLOCK_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_UNBLOCK)
                                .withRequirement(sender -> sender instanceof Player)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                        info -> this.blockedSuggestions(info.sender())))
                                .executes(this::unblockPlayer),
                        new CommandAPICommand(COMMAND_FAVORITE)
                                .withFullDescription(FriendsLang.COMMAND_FAVORITE_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_FAVORITE)
                                .withRequirement(sender -> sender instanceof Player)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                        info -> this.friendSuggestions(info.sender())))
                                .executes(this::toggleFavorite)
                                .withAliases("favourite", "pin"),
                        this.buildToggle(new CommandAPICommand(COMMAND_TOGGLE), ToggleMode.TOGGLE,
                                FriendsLang.COMMAND_TOGGLE_DESC),
                        this.buildToggle(new CommandAPICommand(COMMAND_ON), ToggleMode.ON,
                                FriendsLang.COMMAND_TOGGLE_ON_DESC),
                        this.buildToggle(new CommandAPICommand(COMMAND_OFF), ToggleMode.OFF,
                                FriendsLang.COMMAND_TOGGLE_OFF_DESC),
                        new CommandAPICommand(COMMAND_JUMP)
                                .withFullDescription(FriendsLang.COMMAND_JUMP_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_JUMP)
                                .withRequirement(sender -> sender instanceof Player)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                        info -> this.onlineFriendSuggestions(info.sender())))
                                .executes(this::jumpToFriend)
                                .withAliases("tp", "warp"),
                        new CommandAPICommand(COMMAND_MESSAGE)
                                .withFullDescription(FriendsLang.COMMAND_MESSAGE_DESC.text())
                                .withPermission(FriendsPerms.COMMAND_FRIENDS_MESSAGE)
                                .withRequirement(sender -> sender instanceof Player)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                        info -> this.onlineFriendSuggestions(info.sender())),
                                        CommandArgumentConstants.greedy(CommandArgumentConstants.TEXT, info -> List.of()))
                                .executes(this::messageFriend)
                                .withAliases("msg", "tell", "whisper", "w"))
                .executes((sender, arguments) -> {
                    if (!(sender instanceof final Player player)) {
                        this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
                        return 0;
                    }
                    if (!FriendsConfig.COMMAND_GUI.get()) {
                        this.module.sendPrefixed(FriendsLang.ERROR_NO_FRIENDS, player);
                        return 0;
                    }
                    this.module.openFriends(player);
                    return 1;
                }));
    }

    private CommandAPICommand buildToggle(final CommandAPICommand command, final ToggleMode mode, final TextLocale description) {
        return command.withFullDescription(description.text())
                .withPermission(FriendsPerms.COMMAND_FRIENDS_TOGGLE)
                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.NAME,
                        info -> FriendToggle.ids()),
                        CommandArgumentConstants.targetArgument())
                .executes((sender, arguments) -> {
                    return this.toggle(sender, arguments, mode);
                });
    }

    private int toggle(final CommandSender sender, final CommandArguments arguments, final ToggleMode mode) {
        final Object nameObj = arguments.get(CommandArgumentConstants.NAME);
        final String name = nameObj instanceof final String value ? value : null;

        final FriendToggle toggle = FriendToggle.byId(name);
        if (toggle == null) {
            this.module.sendPrefixed(FriendsLang.TOGGLE_ERROR_UNKNOWN, sender, builder -> builder
                    .with(su.nightexpress.nightcore.util.placeholder.CommonPlaceholders.GENERIC_INPUT, () -> String
                            .valueOf(name))
                    .with(SLPlaceholders.GENERIC_LIST, () -> String.join(", ", FriendToggle.ids())));
            return 0;
        }

        final CommandArgumentConstants.Target target = CommandArgumentConstants.target(arguments);
        if (target == null) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }

        return target.runAs(this.module, sender, FriendsPerms.COMMAND_FRIENDS_TOGGLE_OTHERS, (user, targetPlayer) -> {
            final boolean state = mode.apply(toggle.get(user));

            this.module.applyToggle(user, toggle, state);

            if (sender != targetPlayer) {
                this.module.sendPrefixed(FriendsLang.TOGGLE_FEEDBACK, sender, builder -> builder
                        .with(CommonPlaceholders.PLAYER.resolver(targetPlayer))
                        .with(SLPlaceholders.GENERIC_NAME, toggle::displayName)
                        .with(SLPlaceholders.GENERIC_STATE, () -> CoreLang.STATE_ENABLED_DISALBED.get(state)));
            }

            this.module.userInterface().sendToggle(targetPlayer, toggle, state, sender);
        });
    }

    private int addFriend(final CommandSender sender, final CommandArguments arguments) {
        final Player player = this.requirePlayer(sender);
        if (player == null) {
            return 0;
        }

        final String name = this.string(arguments, CommandArgumentConstants.PLAYER);
        final Player target = name == null ? null : Utils.getPlayer(name);
        if (target == null || !this.canSee(sender, target)) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }

        return this.module.sendRequest(player, target) ? 1 : 0;
    }

    private int removeFriend(final CommandSender sender, final CommandArguments arguments) {
        final Player player = this.requirePlayer(sender);
        if (player == null) {
            return 0;
        }

        final String name = this.string(arguments, CommandArgumentConstants.PLAYER);
        final Player target = name == null ? null : Utils.getPlayer(name);
        if (target == null || !this.canSee(sender, target)) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }

        return this.module.userInterface().removeFriendCommand(player, target) ? 1 : 0;
    }

    private int acceptRequest(final CommandSender sender, final CommandArguments arguments) {
        final Player player = this.requirePlayer(sender);
        if (player == null) {
            return 0;
        }
        return this.module.userInterface().acceptIncoming(player,
                this.string(arguments, CommandArgumentConstants.PLAYER)) ? 1 : 0;
    }

    private int declineRequest(final CommandSender sender, final CommandArguments arguments) {
        final Player player = this.requirePlayer(sender);
        if (player == null) {
            return 0;
        }
        return this.module.userInterface().declineIncoming(player,
                this.string(arguments, CommandArgumentConstants.PLAYER)) ? 1 : 0;
    }

    private int cancelRequest(final CommandSender sender, final CommandArguments arguments) {
        final Player player = this.requirePlayer(sender);
        if (player == null) {
            return 0;
        }
        return this.module.userInterface().cancelRequest(player,
                this.string(arguments, CommandArgumentConstants.PLAYER)) ? 1 : 0;
    }

    private int listFriends(final CommandSender sender, final CommandArguments arguments) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }

        final CommandArgumentConstants.Target target = CommandArgumentConstants.target(arguments);
        if (target == null) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }

        return target.runAs(this.module, sender, FriendsPerms.COMMAND_FRIENDS_LIST_OTHERS,
                (user, targetPlayer) -> this.module.openFriends(player, targetPlayer.getUniqueId()));
    }

    private int blockPlayer(final CommandSender sender, final CommandArguments arguments) {
        final Player player = this.requirePlayer(sender);
        if (player == null) {
            return 0;
        }

        final String name = this.string(arguments, CommandArgumentConstants.PLAYER);
        final Player target = name == null ? null : Utils.getPlayer(name);
        if (target == null || !this.canSee(sender, target)) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }

        return module.userInterface().blockCommand(player, target) ? 1 : 0;
    }

    private int unblockPlayer(final CommandSender sender, final CommandArguments arguments) {
        final Player player = this.requirePlayer(sender);
        if (player == null) {
            return 0;
        }

        final String name = this.string(arguments, CommandArgumentConstants.PLAYER);
        if (name == null) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }

        return this.module.userInterface().unblockCommand(player, name) ? 1 : 0;
    }

    private int toggleFavorite(final CommandSender sender, final CommandArguments arguments) {
        final Player player = this.requirePlayer(sender);
        if (player == null) {
            return 0;
        }

        final String name = this.string(arguments, CommandArgumentConstants.PLAYER);
        final Player target = name == null ? null : Utils.getPlayer(name);
        if (target == null) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }

        return this.module.toggleFavorite(player, target.getUniqueId()) ? 1 : 0;
    }

    private int jumpToFriend(final CommandSender sender, final CommandArguments arguments) {
        final Player player = this.requirePlayer(sender);
        if (player == null) {
            return 0;
        }

        final String name = this.string(arguments, CommandArgumentConstants.PLAYER);
        if (name == null) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }

        return this.module.userInterface().jumpToFriend(player, name) ? 1 : 0;
    }

    private int messageFriend(final CommandSender sender, final CommandArguments arguments) {
        final Player player = this.requirePlayer(sender);
        if (player == null) {
            return 0;
        }

        final String name = this.string(arguments, CommandArgumentConstants.PLAYER);
        final String message = this.string(arguments, CommandArgumentConstants.TEXT);
        if (name == null || message == null) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_MISSING_ARGUMENTS, sender);
            return 0;
        }

        return this.module.userInterface().messageFriend(player, name, message) ? 1 : 0;
    }

    // Helpers

    private Player requirePlayer(final CommandSender sender) {
        if (sender instanceof final Player player) {
            return player;
        }
        this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
        return null;
    }

    private String string(final CommandArguments arguments, final String key) {
        final Object raw = arguments.get(key);
        return raw instanceof final String value ? value.trim() : null;
    }

    private Collection<String> friendSuggestions(final CommandSender sender) {
        if (!(sender instanceof final Player player)) {
            return List.of();
        }
        return this.module.getFriends(player.getUniqueId()).stream()
                .map(record -> record.getFriendName())
                .toList();
    }

    private Collection<String> onlineFriendSuggestions(final CommandSender sender) {
        if (!(sender instanceof final Player player)) {
            return List.of();
        }
        return this.module.getOnlineFriends(player.getUniqueId()).stream()
                .map(record -> record.getFriendName())
                .toList();
    }

    private Collection<String> incomingSuggestions(final CommandSender sender) {
        if (!(sender instanceof final Player player)) {
            return List.of();
        }
        return this.module.requestRepository().getIncoming(player.getUniqueId()).stream()
                .map(FriendRequest::getSenderName)
                .toList();
    }

    private Collection<String> outgoingSuggestions(final CommandSender sender) {
        if (!(sender instanceof final Player player)) {
            return List.of();
        }
        return this.module.requestRepository().getOutgoing(player.getUniqueId()).stream()
                .map(FriendRequest::getTargetName)
                .toList();
    }

    private Collection<String> blockedSuggestions(final CommandSender sender) {
        if (!(sender instanceof final Player player)) {
            return List.of();
        }
        return this.module.repository().getBlocks(player.getUniqueId()).stream()
                .map(block -> block.getBlocked().getName())
                .toList();
    }

}