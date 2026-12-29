package su.nightexpress.sunlight.moduleImpl.ptp.command;

import java.util.List;
import java.util.Objects;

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
import su.nightexpress.sunlight.moduleImpl.ptp.PTPModule;
import su.nightexpress.sunlight.moduleImpl.ptp.PTPProperties;
import su.nightexpress.sunlight.moduleImpl.ptp.config.PTPLang;
import su.nightexpress.sunlight.moduleImpl.ptp.config.PTPPerms;
import su.nightexpress.sunlight.moduleImpl.ptp.request.TeleportMode;
import su.nightexpress.sunlight.moduleImpl.ptp.request.TeleportRequest;
import su.nightexpress.sunlight.moduleImpl.settings.SettingsAccess;
import su.nightexpress.sunlight.moduleImpl.settings.SettingsProperties;
import su.nightexpress.sunlight.utils.Utils;

public class PTPCommands extends CommandProvider<PTPModule> {

    private static final String COMMAND_TPA = "tpa";
    private static final String COMMAND_TPAHERE = "tpahere";
    private static final String COMMAND_TPAACCEPT = "tpaaccept";
    private static final String COMMAND_TPADENY = "tpadeny";
    private static final String COMMAND_TPATOGGLE = "tpatoggle";
    private static final String COMMAND_TPAUTOACCEPT = "tpautoaccept";

    private static final String ARG_MODE = "mode";

    // Names used in clickable request messages.
    public static final String ACCEPT_NAME = "tpyes";
    public static final String DECLINE_NAME = "tpno";

    public PTPCommands(final PTPModule module) {
        super(module, "ptp");
    }

    @Override
    public void setup() {
        this.register(new CommandAPICommand(COMMAND_TPA)
                .withFullDescription(PTPLang.COMMAND_REQUEST_DESC.text())
                .withPermission(PTPPerms.COMMAND_REQUEST)
                .withRequirement(sender -> sender instanceof Player)
                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                        info -> CommandArgumentConstants.onlinePlayerNames()))
                .executes((sender, arguments) -> { return this.sendRequest(sender, arguments, TeleportMode.REQUEST); }));

        this.register(new CommandAPICommand(COMMAND_TPAHERE)
                .withFullDescription(PTPLang.COMMAND_INVITE_DESC.text())
                .withPermission(PTPPerms.COMMAND_INVITE)
                .withRequirement(sender -> sender instanceof Player)
                .withAliases("tphere")
                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                        info -> CommandArgumentConstants.onlinePlayerNames()))
                .executes((sender, arguments) -> { return this.sendRequest(sender, arguments, TeleportMode.INVITE); }));

        this.register(new CommandAPICommand(COMMAND_TPAACCEPT)
                .withFullDescription(PTPLang.COMMAND_ACCEPT_DESC.text())
                .withPermission(PTPPerms.COMMAND_ACCEPT)
                .withRequirement(sender -> sender instanceof Player)
                .withAliases(ACCEPT_NAME)
                .withOptionalArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                        info -> this.requestSuggestions(info.sender())))
                .executes((sender, arguments) -> { return this.acceptOrDecline(sender, arguments, true); }));

        this.register(new CommandAPICommand(COMMAND_TPADENY)
                .withFullDescription(PTPLang.COMMAND_DECLINE_DESC.text())
                .withPermission(PTPPerms.COMMAND_DECLINE)
                .withRequirement(sender -> sender instanceof Player)
                .withAliases(DECLINE_NAME)
                .withOptionalArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                        info -> this.requestSuggestions(info.sender())))
                .executes((sender, arguments) -> { return this.acceptOrDecline(sender, arguments, false); }));

        this.register(new CommandAPICommand(COMMAND_TPATOGGLE)
                .withFullDescription(PTPLang.COMMAND_REQUESTS_TOGGLE_DESC.text())
                .withPermission(PTPPerms.COMMAND_REQUESTS)
                .withOptionalArguments(CommandArgumentConstants.string(ARG_MODE,
                        info -> List.of("toggle", "on", "off", "request", "here", "all")))
                .executes((sender, arguments) -> { return this.toggleRequests(sender, arguments); }));

        this.register(new CommandAPICommand(COMMAND_TPAUTOACCEPT)
                .withFullDescription(PTPLang.COMMAND_AUTO_ACCEPT_DESC.text())
                .withPermission(PTPPerms.COMMAND_AUTO_ACCEPT)
                .withRequirement(sender -> sender instanceof Player)
                .withOptionalArguments(CommandArgumentConstants.string(ARG_MODE, info -> List.of("toggle", "on", "off", "everyone", "friends", "nobody")))
                .executes((sender, arguments) -> { return this.toggleAutoAccept(sender, arguments); }));

        this.register(new CommandAPICommand("tpacancel")
                .withFullDescription(PTPLang.COMMAND_CANCEL_DESC.text())
                .withPermission(PTPPerms.COMMAND_CANCEL)
                .withRequirement(sender -> sender instanceof Player)
                .withOptionalArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                        info -> this.outgoingSuggestions(info.sender())))
                .executes((sender, arguments) -> { return this.cancel(sender, arguments); }));

        this.register(new CommandAPICommand("tparequests")
                .withFullDescription(PTPLang.COMMAND_REQUESTS_LIST_DESC.text())
                .withPermission(PTPPerms.COMMAND_REQUESTS_LIST)
                .withRequirement(sender -> sender instanceof Player)
                .executes((sender, arguments) -> { return this.listRequests(sender); }));
    }

    private List<String> requestSuggestions(final CommandSender sender) {
        if (!(sender instanceof final Player player)) {
            return List.of();
        }
        return this.module.getRequests(player).stream().map(TeleportRequest::getSender).filter(
                Objects::nonNull).map(Player::getName).toList();
    }

    private List<String> outgoingSuggestions(final CommandSender sender) {
        if (!(sender instanceof final Player player)) {
            return List.of();
        }
        return this.module.getOutgoingRequests(player.getUniqueId()).stream()
                .map(TeleportRequest::getTargetName).filter(name -> name != null && !name.isBlank()).toList();
    }

    private int cancel(final CommandSender sender, final CommandArguments arguments) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }
        final Object targetObj = arguments.get(CommandArgumentConstants.PLAYER);
        final String target = targetObj instanceof final String value ? value : null;
        return this.module.cancel(player, target) ? 1 : 0;
    }

    private int listRequests(final CommandSender sender) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }

        final var incoming = this.module.getRequests(player);
        final var outgoing = this.module.getOutgoingRequests(player.getUniqueId());

        if (incoming.isEmpty() && outgoing.isEmpty()) {
            this.module.sendPrefixed(PTPLang.REQUEST_LIST_EMPTY, player);
            return 1;
        }

        if (!incoming.isEmpty()) {
            this.module.sendPrefixed(PTPLang.REQUEST_LIST_INCOMING_HEADER, player, b -> b
                    .with(SLPlaceholders.GENERIC_AMOUNT, () -> String.valueOf(incoming.size())));
            for (TeleportRequest request : incoming) {
                this.module.sendPrefixed(PTPLang.REQUEST_LIST_INCOMING_ENTRY, player, b -> b
                        .with(SLPlaceholders.GENERIC_TARGET, () -> request.getSenderName())
                        .with(SLPlaceholders.GENERIC_TYPE, () -> request.getMode().name().toLowerCase())
                        .with(SLPlaceholders.GENERIC_TIME, () -> su.nightexpress.nightcore.util.time.TimeFormats.formatDuration(request.getExpireDate(), su.nightexpress.nightcore.util.time.TimeFormatType.LITERAL)));
            }
        }

        if (!outgoing.isEmpty()) {
            this.module.sendPrefixed(PTPLang.REQUEST_LIST_OUTGOING_HEADER, player, b -> b
                    .with(SLPlaceholders.GENERIC_AMOUNT, () -> String.valueOf(outgoing.size())));
            for (TeleportRequest request : outgoing) {
                this.module.sendPrefixed(PTPLang.REQUEST_LIST_OUTGOING_ENTRY, player, b -> b
                        .with(SLPlaceholders.GENERIC_TARGET, () -> request.getTargetName())
                        .with(SLPlaceholders.GENERIC_TYPE, () -> request.getMode().name().toLowerCase())
                        .with(SLPlaceholders.GENERIC_TIME, () -> su.nightexpress.nightcore.util.time.TimeFormats.formatDuration(request.getExpireDate(), su.nightexpress.nightcore.util.time.TimeFormatType.LITERAL)));
            }
        }

        return 1;
    }

    private int acceptOrDecline(final CommandSender sender, final CommandArguments arguments,
            final boolean accept) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }
        final Object fromObj = arguments.get(CommandArgumentConstants.PLAYER);
        final String from = fromObj instanceof final String value ? value : null;

        return (accept ? this.module.accept(player, from) : this.module.decline(player, from)) ? 1 : 0;
    }

    private int sendRequest(final CommandSender sender, final CommandArguments arguments,
            final TeleportMode mode) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }

        final Object targetObj = arguments.get(CommandArgumentConstants.PLAYER);
        if (!(targetObj instanceof final String targetName)) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }
        final Player target = Utils.getPlayer(targetName);
        if (target == null || !this.canSee(sender, target)) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }
        if (player == target) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_NOT_YOURSELF, sender);
            return 0;
        }

        return this.module.sendRequest(player, target, mode) ? 1 : 0;
    }

    private int toggleRequests(final CommandSender sender, final CommandArguments arguments) {
        final Object argObj = arguments.get(ARG_MODE);
        final String arg = argObj instanceof final String value ? value : null;

        final ToggleMode mode;
        final String scope;
        final String targetName;
        if (arg == null) {
            mode = ToggleMode.TOGGLE;
            scope = "all";
            targetName = null;
        } else if (isModeArg(arg)) {
            mode = parseMode(arg);
            scope = "all";
            targetName = null;
        } else if (isScopeArg(arg)) {
            mode = ToggleMode.TOGGLE;
            scope = arg.toLowerCase();
            targetName = null;
        } else {
            mode = ToggleMode.TOGGLE;
            scope = "all";
            targetName = arg;
        }

        if (targetName == null) {
            if (!(sender instanceof Player playerSender)) {
                this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
                return 0;
            }
            return this.applyRequestsToggle(sender, playerSender.getName(), mode, scope);
        }

        if (!sender.hasPermission(PTPPerms.COMMAND_REQUESTS_OTHERS)) {
            this.module.sendPrefixed(CoreLang.ERROR_NO_PERMISSION, sender);
            return 0;
        }

        return this.applyRequestsToggle(sender, targetName, mode, scope);
    }

    private int applyRequestsToggle(final CommandSender sender, final String targetName, final ToggleMode mode, final String scope) {
        final boolean affectRequest = scope.equals("all") || scope.equals("request") || scope.equals("tpa");
        final boolean affectInvite = scope.equals("all") || scope.equals("here") || scope.equals("invite") || scope.equals("tpahere");

        return this.loadPlayerAndRunInMainThread(sender, targetName, targetPlayer -> {
            final su.nightexpress.sunlight.user.SunUser user = this.module.userManager().getCachedOrCreate(targetPlayer);

            if (affectRequest) {
                final boolean state = mode.apply(user.getPropertyOrDefault(PTPProperties.TELEPORT_REQUESTS));
                user.setProperty(PTPProperties.TELEPORT_REQUESTS, state);
                if (SettingsAccess.isEnabled(this.module.plugin())) {
                    SettingsAccess.setEnabled(user, SettingsProperties.TPA_REQUEST_MODE, state);
                }
            }
            if (affectInvite) {
                final boolean state = mode.apply(user.getPropertyOrDefault(PTPProperties.TELEPORT_INVITES));
                user.setProperty(PTPProperties.TELEPORT_INVITES, state);
                if (SettingsAccess.isEnabled(this.module.plugin())) {
                    SettingsAccess.setEnabled(user, SettingsProperties.TPA_HERE_MODE, state);
                }
            }
            user.markDirty();

            final boolean requests = user.getPropertyOrDefault(PTPProperties.TELEPORT_REQUESTS);
            final boolean invites = user.getPropertyOrDefault(PTPProperties.TELEPORT_INVITES);
            final String stateText = affectRequest && affectInvite
                    ? CoreLang.STATE_ENABLED_DISALBED.get(requests && invites)
                    : CoreLang.STATE_ENABLED_DISALBED.get(affectRequest ? requests : invites);

            if (sender != targetPlayer) {
                this.module.sendPrefixed(PTPLang.REQUESTS_TOGGLE_FEEDBACK, sender, replacer -> replacer
                        .with(CommonPlaceholders.PLAYER.resolver(targetPlayer))
                        .with(SLPlaceholders.GENERIC_STATE, () -> stateText));
            }

            this.module.sendPrefixed(PTPLang.REQUESTS_TOGGLE_NOTIFY, targetPlayer, replacer -> replacer
                    .with(SLPlaceholders.GENERIC_STATE, () -> stateText));
        }) ? 1 : 0;
    }

    private int toggleAutoAccept(final CommandSender sender, final CommandArguments arguments) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }

        final Object modeObj = arguments.get(ARG_MODE);
        final String raw = modeObj instanceof final String value ? value.toLowerCase() : "toggle";

        final su.nightexpress.sunlight.user.SunUser user = this.module.userManager().getCachedOrCreate(player);
        final String newMode;
        switch (raw) {
            case "on", "enable", "true", "everyone", "all" -> newMode = "everyone";
            case "off", "disable", "false", "nobody", "none" -> newMode = "nobody";
            case "friends", "friend" -> newMode = "friends";
            default -> {
                boolean current = this.module.isAutoAcceptEnabled(player);
                newMode = current ? "nobody" : "everyone";
            }
        }

        user.setProperty(PTPProperties.AUTO_ACCEPT_MODE, newMode);
        user.setProperty(PTPProperties.AUTO_ACCEPT, !"nobody".equals(newMode));
        user.markDirty();

        if (SettingsAccess.isEnabled(this.module.plugin())) {
            su.nightexpress.sunlight.moduleImpl.settings.model.AudienceMode audienceMode =
                    su.nightexpress.sunlight.moduleImpl.settings.model.AudienceMode.byId(newMode);
            SettingsAccess.setMode(user, SettingsProperties.TPA_AUTO_ACCEPT_MODE, audienceMode);
        }

        this.module.sendPrefixed(PTPLang.AUTO_ACCEPT_TOGGLE_NOTIFY, player, replacer -> replacer
                .with(SLPlaceholders.GENERIC_STATE, () -> newMode));
        return 1;
    }

    private ToggleMode parseMode(final CommandArguments arguments) {
        final Object modeObj = arguments.get(ARG_MODE);
        if (!(modeObj instanceof final String value)) {
            return ToggleMode.TOGGLE;
        }
        return parseMode(value);
    }

    private static ToggleMode parseMode(final String value) {
        return switch (value.toLowerCase()) {
            case "on", "enable", "true" -> ToggleMode.ON;
            case "off", "disable", "false" -> ToggleMode.OFF;
            default -> ToggleMode.TOGGLE;
        };
    }

    private static boolean isModeArg(final String value) {
        return switch (value.toLowerCase()) {
            case "on", "off", "toggle", "enable", "disable", "true", "false" -> true;
            default -> false;
        };
    }

    private static boolean isScopeArg(final String value) {
        return switch (value.toLowerCase()) {
            case "request", "here", "invite", "tpahere", "tpa", "all" -> true;
            default -> false;
        };
    }
}
