package su.nightexpress.sunlight.moduleImpl.warps.command;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.StringArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.warps.Warp;
import su.nightexpress.sunlight.moduleImpl.warps.WarpsModule;
import su.nightexpress.sunlight.moduleImpl.warps.core.WarpsLang;
import su.nightexpress.sunlight.moduleImpl.warps.core.WarpsPerms;
import su.nightexpress.sunlight.utils.Utils;

public class WarpsCommandProvider extends CommandProvider<WarpsModule> {

    private static final String ARGUMENT_WARP = "warp";

    private static final String COMMAND_CREATE = "create";
    private static final String COMMAND_UPDATE = "update";
    private static final String COMMAND_DELETE = "delete";
    private static final String COMMAND_MENU = "menu";
    private static final String COMMAND_JUMP = "jump";
    private static final String COMMAND_EDIT = "edit";

    public WarpsCommandProvider(final WarpsModule module) {
        super(module, "warps");
    }

    @Override
    public void setup() {
        register(new CommandAPICommand("warps")
                .withFullDescription(WarpsLang.COMMAND_WARPS_ROOT_DESC.text())
                .withPermission(WarpsPerms.COMMAND_WARPS_ROOT)
                .withAliases("warp")
                .withOptionalArguments(CommandArgumentConstants.string(ARGUMENT_WARP,
                        info -> this.jumpSuggestions(info.sender())))
                .executes(this::warpShortcut)
                .withSubcommands(
                        new CommandAPICommand(COMMAND_CREATE)
                                .withFullDescription(WarpsLang.COMMAND_WARPS_CREATE_DESC.text())
                                .withPermission(WarpsPerms.COMMAND_WARPS_CREATE)
                                .withRequirement(sender -> sender instanceof Player)
                                .withArguments(new StringArgument(CommandArgumentConstants.NAME))
                                .executes(this::createWarp),
                        new CommandAPICommand(COMMAND_UPDATE)
                                .withFullDescription(WarpsLang.COMMAND_WARPS_UPDATE_DESC.text())
                                .withPermission(WarpsPerms.COMMAND_WARPS_UPDATE)
                                .withRequirement(sender -> sender instanceof Player)
                                .withArguments(CommandArgumentConstants.string(ARGUMENT_WARP,
                                        info -> this.module.getWarps().stream().map(Warp::getId).toList()))
                                .executes(this::updateWarp),
                        new CommandAPICommand(COMMAND_DELETE)
                                .withFullDescription(WarpsLang.COMMAND_WARPS_DELETE_DESC.text())
                                .withPermission(WarpsPerms.COMMAND_WARPS_DELETE)
                                .withArguments(CommandArgumentConstants.string(ARGUMENT_WARP,
                                        info -> this.module.getWarps().stream().map(Warp::getId).toList()))
                                .executes(this::deleteWarp),
                        new CommandAPICommand(COMMAND_EDIT)
                                .withFullDescription(WarpsLang.COMMAND_WARPS_EDIT_DESC.text())
                                .withPermission(WarpsPerms.COMMAND_WARPS_EDIT)
                                .withRequirement(sender -> sender instanceof Player)
                                .withArguments(CommandArgumentConstants.string(ARGUMENT_WARP,
                                        info -> this.module.getWarps().stream().map(Warp::getId).toList()))
                                .executes(this::editWarp),
                        new CommandAPICommand(COMMAND_MENU)
                                .withFullDescription(WarpsLang.COMMAND_WARPS_LIST_DESC.text())
                                .withPermission(WarpsPerms.COMMAND_WARPS_LIST)
                                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                                .executes(this::openWarps),
                        new CommandAPICommand(COMMAND_JUMP)
                                .withFullDescription(WarpsLang.COMMAND_WARPS_JUMP_DESC.text())
                                .withPermission(WarpsPerms.COMMAND_WARPS_JUMP)
                                .withArguments(CommandArgumentConstants.string(ARGUMENT_WARP,
                                        info -> this.jumpSuggestions(info.sender())))
                                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                                .executes(this::jumpToWarp)
                ));
    }

    private List<String> jumpSuggestions(final CommandSender sender) {
        if (!(sender instanceof final Player player)) {
            return this.module.getWarps().stream().map(Warp::getId).toList();
        }
        return this.module.getAvailableWarps(player).stream().map(Warp::getId).toList();
    }

    private int warpShortcut(final CommandSender sender, final CommandArguments arguments) {
        final Object warpObj = arguments.get(ARGUMENT_WARP);
        if (warpObj instanceof final String warpId && !warpId.isBlank()) {
            if (!(sender instanceof final Player player)) {
                this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
                return 0;
            }
            if (!sender.hasPermission(WarpsPerms.COMMAND_WARPS_JUMP)) {
                return 0;
            }

            final Warp warp = this.module.getWarpById(warpId);
            if (warp == null || !warp.isActive()) {
                this.module.sendPrefixed(WarpsLang.COMMAND_SYNTAX_INVALID_WARP, sender);
                return 0;
            }

            return this.module.teleportToWarp(warp, player, false) ? 1 : 0;
        }

        if (sender instanceof final Player player) {
            if (!sender.hasPermission(WarpsPerms.COMMAND_WARPS_LIST)) {
                return 0;
            }
            return this.module.openWarpsMenu(player) ? 1 : 0;
        }

        return 0;
    }

    private Warp getWarp(final CommandArguments arguments, final CommandSender sender) {
        final Object warpObj = arguments.get(ARGUMENT_WARP);
        final Warp warp = warpObj instanceof final String warpId ? this.module.getWarpById(warpId) : null;
        if (warp == null) {
            this.module.sendPrefixed(WarpsLang.COMMAND_SYNTAX_INVALID_WARP, sender);
            return null;
        }
        return warp;
    }

    private int createWarp(final CommandSender sender, final CommandArguments arguments) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }
        final Object nameObj = arguments.get(CommandArgumentConstants.NAME);
        if (!(nameObj instanceof final String name)) {
            return 0;
        }

        return this.module.create(player, name, false) ? 1 : 0;
    }

    private int updateWarp(final CommandSender sender, final CommandArguments arguments) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }
        final Warp warp = this.getWarp(arguments, sender);
        if (warp == null) {
            return 0;
        }

        return this.module.updateWarp(player, warp) ? 1 : 0;
    }

    private int deleteWarp(final CommandSender sender, final CommandArguments arguments) {
        final Warp warp = this.getWarp(arguments, sender);
        if (warp == null) {
            return 0;
        }

        return this.module.removeWarp(sender, warp, false) ? 1 : 0;
    }

    private int editWarp(final CommandSender sender, final CommandArguments arguments) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }
        final Warp warp = this.getWarp(arguments, sender);
        if (warp == null) {
            return 0;
        }

        return this.module.openWarpSettings(player, warp) ? 1 : 0;
    }

    private int openWarps(final CommandSender sender, final CommandArguments arguments) {
        final CommandArgumentConstants.Target target = CommandArgumentConstants.target(this.module, sender, arguments,
                WarpsPerms.COMMAND_WARPS_LIST_OTHERS);
        if (target == null) {
            return 0;
        }

        return target.runAs(this.module, sender,
                (user, targetPlayer) -> {
                    if (!targetPlayer.isOnline()) {
                        this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
                        return;
                    }
                    if (!this.module.openWarpsMenu(targetPlayer)) {
                        return;
                    }
                    if (sender != targetPlayer) {
                        this.module.sendPrefixed(WarpsLang.BROWSER_FEEDBACK, sender, replacer -> replacer.with(
                                CommonPlaceholders.PLAYER.resolver(targetPlayer)));
                    }
                });
    }

    private int jumpToWarp(final CommandSender sender, final CommandArguments arguments) {
        final Warp warp = this.getWarp(arguments, sender);
        if (warp == null || !warp.isActive()) {
            if (warp != null) {
                this.module.sendPrefixed(WarpsLang.COMMAND_SYNTAX_INVALID_WARP, sender);
            }
            return 0;
        }

        final TargetWithForce parsed = TargetWithForce.parse(this.module, sender, arguments,
                WarpsPerms.COMMAND_WARPS_JUMP_OTHERS);
        if (parsed == null) {
            return 0;
        }

        final boolean force = parsed.force();
        return parsed.target().runAs(this.module, sender,
                (user, targetPlayer) -> {
                    if (sender != targetPlayer) {
                        this.module.sendPrefixed(WarpsLang.WARP_TELEPORT_FEEDBACK, sender, replacer -> replacer
                                .with(CommonPlaceholders.PLAYER.resolver(targetPlayer))
                                .with(warp.placeholders()));
                    }

                    this.module.teleportToWarp(warp, targetPlayer, force);
                });
    }

    private record TargetWithForce(CommandArgumentConstants.Target target, boolean force) {

        static TargetWithForce parse(final WarpsModule module, final CommandSender sender,
                final CommandArguments arguments, final String othersPermission) {
            final Object rawObj = arguments.get(CommandArgumentConstants.TARGET);
            final String raw = rawObj instanceof final String value ? value : null;

            boolean force = false;
            final StringBuilder cleaned = new StringBuilder();
            if (raw != null) {
                for (final String token : raw.trim().split("\\s+")) {
                    if (token.isBlank()) {
                        continue;
                    }
                    if (Utils.lowercase(token).equals(CommandArgumentConstants.FLAG_FORCE)) {
                        force = true;
                        continue;
                    }
                    if (cleaned.length() > 0) {
                        cleaned.append(' ');
                    }
                    cleaned.append(token);
                }
            }

            final CommandArgumentConstants.Target target = CommandArgumentConstants.target(module, sender,
                    cleaned.toString(), othersPermission);
            return target == null ? null : new TargetWithForce(target, force);
        }
    }
}
