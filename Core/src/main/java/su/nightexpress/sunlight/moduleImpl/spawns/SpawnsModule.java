package su.nightexpress.sunlight.moduleImpl.spawns;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.util.FileUtil;
import su.nightexpress.nightcore.util.StringUtil;
import su.nightexpress.nightcore.util.Strings;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.config.Lang;
import su.nightexpress.sunlight.hook.placeholder.PlaceholderRegistry;
import su.nightexpress.sunlight.module.Module;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.module.ModuleDefinition;
import su.nightexpress.sunlight.moduleImpl.spawns.command.SpawnCommands;
import su.nightexpress.sunlight.moduleImpl.spawns.config.SpawnsLang;
import su.nightexpress.sunlight.moduleImpl.spawns.config.SpawnsPerms;
import su.nightexpress.sunlight.moduleImpl.spawns.config.SpawnsSettings;
import su.nightexpress.sunlight.moduleImpl.spawns.dialog.SpawnsDialogKeys;
import su.nightexpress.sunlight.moduleImpl.spawns.dialog.impl.SpawnNameDialog;
import su.nightexpress.sunlight.moduleImpl.spawns.dialog.impl.SpawnPriorityDialog;
import su.nightexpress.sunlight.moduleImpl.spawns.dialog.impl.SpawnRulesDialog;
import su.nightexpress.sunlight.moduleImpl.spawns.editor.SpawnListEditor;
import su.nightexpress.sunlight.moduleImpl.spawns.editor.SpawnSettingsEditor;
import su.nightexpress.sunlight.moduleImpl.spawns.event.PlayerSpawnTeleportEvent;
import su.nightexpress.sunlight.moduleImpl.spawns.listener.SpawnListener;
import su.nightexpress.sunlight.moduleImpl.spawns.model.Spawn;
import su.nightexpress.sunlight.teleport.TeleportContext;
import su.nightexpress.sunlight.teleport.TeleportFlag;
import su.nightexpress.sunlight.teleport.TeleportManager;
import su.nightexpress.sunlight.teleport.TeleportType;
import su.nightexpress.sunlight.utils.EconomyUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SpawnsModule extends Module {

    private final TeleportManager teleportManager;
    public final SpawnsSettings settings;
    private final Map<String, Spawn> spawnMap;

    private SpawnListEditor listEditor;
    private SpawnSettingsEditor settingsEditor;

    public SpawnsModule(final ModuleDefinition<SpawnsModule> definition, final SunLightPlugin plugin) {
        super(definition, plugin);
        this.teleportManager = plugin.teleportManager();
        this.settings = new SpawnsSettings();
        this.spawnMap = new HashMap<>();
    }

    @Override
    protected void loadModule(final FileConfig config) {
        this.settings.load(config);
        this.plugin.injectLang(SpawnsLang.class);

        this.loadDialogs();
        this.loadSpawns();

        this.listEditor = new SpawnListEditor(this.plugin, this);
        this.settingsEditor = new SpawnSettingsEditor(this.plugin, this);

        this.addListener(new SpawnListener(this.plugin, this));

        this.addAsyncTask(this::saveSpawns, 60); // TODO Config

        this.commandRegistry.addProvider(new SpawnCommands(this));
    }

    @Override
    protected void unloadModule() {
        this.saveSpawns();
        this.spawnMap.clear();
    }

    @Override
    public void registerPlaceholders(final PlaceholderRegistry registry) {

    }

    private void loadDialogs() {
        this.dialogRegistry.register(SpawnsDialogKeys.SPAWN_NAME, SpawnNameDialog::new);
        this.dialogRegistry.register(SpawnsDialogKeys.SPAWN_PRIORITY, SpawnPriorityDialog::new);
        this.dialogRegistry.register(SpawnsDialogKeys.SPAWN_LOGIN_RULES,
                () -> new SpawnRulesDialog(Spawn::loginRule));
        this.dialogRegistry.register(SpawnsDialogKeys.SPAWN_RESPAWN_RULES,
                () -> new SpawnRulesDialog(Spawn::respawnRule));
    }

    private void loadSpawns() {
        FileUtil.findYamlFiles(this.getSystemPath() + "/spawns/").forEach(file -> {
            final String name = FileUtil.getNameWithoutExtension(file);
            final String id = Strings.varStyle(name).orElse(null);
            if (id == null) {
                this.error("Invalid spawn file name: '%s'".formatted(file));
                return;
            }

            this.loadSpawn(new Spawn(id, file));
        });

        this.info("Loaded " + this.spawnMap.size() + " spawns!");
    }

    private void loadSpawn(final Spawn spawn) {
        try {
            spawn.load();
            this.spawnMap.put(spawn.id(), spawn);
        } catch (final IllegalStateException exception) {
            exception.printStackTrace();
            this.warn("Spawn not loaded: '" + spawn.file() + "'!");
        }
    }

    private void saveSpawns() {
        for (final Spawn spawn : this.spawnMap.values()) {
            spawn.saveIfDirty();
        }
    }

    public void openEditor(final Player player) {
        this.listEditor.show(this.plugin, player);
    }

    public void openSpawnSettings(final Player player, final Spawn spawn) {
        this.settingsEditor.show(this.plugin, player, spawn);
    }

    public List<Spawn> listSpawns() {
        return List.copyOf(this.spawnMap.values());
    }

    public Set<String> getSpawnIds() {
        return this.spawnMap.keySet();
    }

    public Spawn getSpawn(final String id) {
        return this.spawnMap.get(id.toLowerCase());
    }

    public Spawn getDefaultSpawn() {
        return this.getSpawn(this.settings.getDefaultSpawnId());
    }

    public Spawn getSpawnOrDefault(final String id) {
        return this.spawnMap.getOrDefault(id.toLowerCase(), this.getDefaultSpawn());
    }

    public Spawn getNewbieSpawn(final Player player) {
        return this.getSpawn(this.settings.getNewPlayersSpawnId());
    }

    public Spawn getLoginSpawn(final Player player) {
        return this.listSpawns().stream().filter(spawn -> spawn.isAvailableForJoin(player)).max(Comparator.comparingInt(
                Spawn::priority)).orElse(null);
    }

    public Spawn getDeathSpawn(final Player player) {
        return this.listSpawns().stream().filter(spawn -> spawn.isAvailableForRespawn(player)).max(Comparator
                .comparingInt(Spawn::priority)).orElse(null);
    }

    public boolean createSpawn(final Player player, String id) {
        final Location location = player.getLocation();
        if (location == null)
            return false;

        id = StringUtil.lowerCaseUnderscore(id);

        Spawn spawn = this.getSpawn(id);
        if (spawn == null) {
            final Path file = Path.of(this.getSystemPath() + "/spawns/", id + ".yml");

            spawn = new Spawn(id, file);
            spawn.setName(StringUtil.capitalizeUnderscored(id));
        }
        spawn.setLocation(location);
        spawn.save();

        this.loadSpawn(spawn);
        final Spawn finalSpawn = spawn;
        this.sendPrefixed(SpawnsLang.SPAWN_SET_FEEDBACK, player, replacer -> replacer.with(finalSpawn.placeholders()));
        return true;
    }

    public boolean deleteSpawn(final Spawn spawn) {
        try {
            if (Files.deleteIfExists(spawn.file())) {
                this.spawnMap.remove(spawn.id());
                return true;
            }
        } catch (final IOException exception) {
            exception.printStackTrace();
        }
        return false;
    }

    public void teleport(final Spawn spawn, final Player player) {
        this.teleport(spawn, player, true, false);
    }

    public boolean teleport(final Spawn spawn, final Player player, final boolean forced, final boolean silent) {
        if (!spawn.isActive()) {
            if (!silent)
                SpawnsLang.ERROR_SPAWN_INACTIVE.message().send(player);
            return false;
        }

        if (!forced) {
            if (!spawn.hasPermission(player)) {
                if (!silent)
                    this.sendPrefixed(CoreLang.ERROR_NO_PERMISSION, player); // TODO CUstom
                return false;
            }
        }

        final PlayerSpawnTeleportEvent event = new PlayerSpawnTeleportEvent(player, spawn);
        plugin.getPluginManager().callEvent(event);
        if (event.isCancelled())
            return false;

        final double cost = this.settings.getTeleportCost();
        final boolean charge = !forced && cost > 0D && !EconomyUtils.hasBypass(player, SpawnsPerms.BYPASS_COST)
                && EconomyUtils
                        .hasCurrency();

        if (charge && !EconomyUtils.canAfford(player, cost)) {
            if (!silent)
                this.sendPrefixed(Lang.COST_ERROR_NOT_ENOUGH_FUNDS, player, builder -> builder
                        .with(SLPlaceholders.GENERIC_AMOUNT, () -> EconomyUtils.format(cost)));
            return false;
        }

        final Location location = spawn.getLocation();

        final TeleportContext teleportContext = TeleportContext.builder(this, player, location)
                .withFlag(TeleportFlag.LOOK_FOR_SURFACE)
                .withFlag(TeleportFlag.AVOID_LAVA)
                .withFlag(TeleportFlag.CENTERED)
                .withFlagIf(TeleportFlag.BYPASS_WARMUP, () -> forced)
                .callback(() -> {
                    if (charge)
                        EconomyUtils.withdraw(player, cost);

                    if (!silent)
                        this.sendPrefixed(SpawnsLang.SPAWN_TELEPORT_NOTIFY, player, replacer -> replacer.with(spawn
                                .placeholders()));
                })
                .build();

        return this.teleportManager.teleport(teleportContext, TeleportType.SPAWN);
    }
}
