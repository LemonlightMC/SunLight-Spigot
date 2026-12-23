package su.nightexpress.sunlight.moduleImpl.spawns.command;

import java.util.stream.Collectors;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.spawns.model.Spawn;
import su.nightexpress.sunlight.moduleImpl.spawns.SpawnsModule;
import su.nightexpress.sunlight.moduleImpl.spawns.config.SpawnsLang;
import su.nightexpress.sunlight.moduleImpl.spawns.config.SpawnsPerms;
import su.nightexpress.sunlight.utils.Utils;

public class SpawnCommands extends CommandProvider<SpawnsModule> {

    private static final String COMMAND_ROOT = "spawns";
    private static final String COMMAND_CREATE = "create";
    private static final String COMMAND_DELETE = "delete";
    private static final String COMMAND_EDITOR = "editor";
    private static final String COMMAND_TELEPORT = "teleport";
    private static final String COMMAND_LIST = "list";

    public SpawnCommands(final SpawnsModule module) {
        super(module, "spawn");
    }

    @Override
    public void setup() {
        this.register(new CommandAPICommand(COMMAND_ROOT)
                .withFullDescription(SpawnsLang.COMMAND_SPAWN_TELEPORT_DESC.text())
                .withPermission(SpawnsPerms.COMMAND_SPAWNS_TELEPORT)
                .withAliases("spawn")
                .withSubcommands(
                        new CommandAPICommand(COMMAND_CREATE)
                                .withFullDescription(SpawnsLang.COMMAND_SPAWN_SET_DESC.text())
                                .withPermission(SpawnsPerms.COMMAND_SPAWNS_CREATE)
                                .withRequirement(sender -> sender instanceof Player)
                                .withAliases("spawn_create")
                                .withOptionalArguments(CommandArgumentConstants.string(CommandArgumentConstants.NAME,
                                        info -> this.module.getSpawnIds()))
                                .executes(this::setSpawn),
                        new CommandAPICommand(COMMAND_DELETE)
                                .withFullDescription(SpawnsLang.COMMAND_SPAWN_DELETE_DESC.text())
                                .withPermission(SpawnsPerms.COMMAND_SPAWNS_DELETE)
                                .withAliases("spawn_delete")
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.NAME,
                                        info -> this.module.getSpawnIds()))
                                .executes(this::deleteSpawn),
                        new CommandAPICommand(COMMAND_EDITOR)
                                .withFullDescription(SpawnsLang.COMMAND_SPAWN_EDITOR_DESC.text())
                                .withPermission(SpawnsPerms.COMMAND_SPAWNS_EDITOR)
                                .withRequirement(sender -> sender instanceof Player)
                                .withAliases("spawn_editor", "editspawn")
                                .executes(this::openEditor),
                        new CommandAPICommand(COMMAND_LIST)
                                .withFullDescription(SpawnsLang.COMMAND_SPAWN_LIST_DESC.text())
                                .withPermission(SpawnsPerms.COMMAND_SPAWNS_LIST)
                                .withAliases("spawn_list")
                                .executes(this::listSpawns),
                        new CommandAPICommand(COMMAND_TELEPORT)
                                .withFullDescription(SpawnsLang.COMMAND_SPAWN_TELEPORT_DESC.text())
                                .withPermission(SpawnsPerms.COMMAND_SPAWNS_TELEPORT)
                                .withAliases("spawn_teleport")
                                .withOptionalArguments(
                                        CommandArgumentConstants.string(CommandArgumentConstants.NAME,
                                                info -> this.module.getSpawnIds()),
                                        CommandArgumentConstants.targetArgument())
                                .executes(this::teleport)));
    }

    private int setSpawn(final CommandSender sender, final CommandArguments arguments) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }
        final Object spawnObj = arguments.get(CommandArgumentConstants.NAME);
        final String spawnId = spawnObj instanceof final String value ? value : SLPlaceholders.DEFAULT;
        return this.module.createSpawn(player, spawnId) ? 1 : 0;
    }

    private int deleteSpawn(final CommandSender sender, final CommandArguments arguments) {
        final Object spawnObj = arguments.get(CommandArgumentConstants.NAME);
        final Spawn spawn = spawnObj instanceof final String spawnId ? this.module.getSpawn(spawnId) : null;
        if (spawn == null) {
            this.module.sendPrefixed(SpawnsLang.COMMAND_SYNTAX_INVALID_SPAWN, sender);
            return 0;
        }

        this.module.sendPrefixed(SpawnsLang.SPAWN_DELETE_FEEDBACK, sender,
                replacer -> replacer.with(spawn.placeholders()));

        return this.module.deleteSpawn(spawn) ? 1 : 0;
    }

    private int openEditor(final CommandSender sender, final CommandArguments arguments) {
        if (!(sender instanceof final Player player)) {
            this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
            return 0;
        }
        this.module.openEditor(player);
        return 1;
    }

    private int listSpawns(final CommandSender sender, final CommandArguments arguments) {
        final java.util.List<Spawn> spawns = this.module.listSpawns();
        if (spawns.isEmpty()) {
            this.module.sendPrefixed(SpawnsLang.SPAWN_LIST_EMPTY, sender);
            return 0;
        }

        final String entries = spawns.stream()
                .sorted(java.util.Comparator.comparingInt(Spawn::priority).reversed().thenComparing(Spawn::name))
                .map(spawn -> SpawnsLang.SPAWN_LIST_ENTRY.text()
                        .replace(su.nightexpress.sunlight.moduleImpl.spawns.SpawnsPlaceholders.SPAWN_ID, spawn.id())
                        .replace(su.nightexpress.sunlight.moduleImpl.spawns.SpawnsPlaceholders.SPAWN_NAME, spawn.name())
                        .replace(SLPlaceholders.GENERIC_AMOUNT, String.valueOf(spawn.priority())))
                .collect(Collectors.joining("\n"));

        this.module.sendPrefixed(SpawnsLang.SPAWN_LIST, sender, replacer -> replacer
                .with(SLPlaceholders.GENERIC_ENTRY, () -> entries)
                .with(SLPlaceholders.GENERIC_AMOUNT, () -> String.valueOf(spawns.size())));
        return 1;
    }

    private int teleport(final CommandSender sender, final CommandArguments arguments) {
        final Object spawnObj = arguments.get(CommandArgumentConstants.NAME);
        final Spawn spawn;
        if (spawnObj == null) {
            spawn = this.module.getDefaultSpawn();
            if (spawn == null) {
                this.module.sendPrefixed(SpawnsLang.ERROR_NO_DEFAULT_SPAWN, sender);
                return 0;
            }
        } else if (spawnObj instanceof final String spawnId) {
            spawn = this.module.getSpawn(spawnId);
            if (spawn == null) {
                this.module.sendPrefixed(SpawnsLang.COMMAND_SYNTAX_INVALID_SPAWN, sender);
                return 0;
            }
        } else {
            this.module.sendPrefixed(SpawnsLang.ERROR_NO_DEFAULT_SPAWN, sender);
            return 0;
        }

        final TargetWithForce parsed = TargetWithForce.parse(this.module, sender, arguments,
                SpawnsPerms.COMMAND_SPAWNS_TELEPORT_OTHERS);
        if (parsed == null) {
            return 0;
        }

        final boolean force = parsed.force();
        final boolean silent = parsed.target().silent();
        return parsed.target().runAs(this.module, sender,
                (user, targetPlayer) -> {
                    if (!this.module.teleport(spawn, targetPlayer, force, silent)) {
                        return;
                    }

                    if (force) {
                        this.module.sendPrefixed(SpawnsLang.SPAWN_TELEPORT_FEEDBACK, sender, replacer -> replacer
                                .with(spawn.placeholders())
                                .with(CommonPlaceholders.PLAYER.resolver(targetPlayer)));
                    }
                });
    }

    private record TargetWithForce(CommandArgumentConstants.Target target, boolean force) {

        static TargetWithForce parse(final SpawnsModule module, final CommandSender sender,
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
