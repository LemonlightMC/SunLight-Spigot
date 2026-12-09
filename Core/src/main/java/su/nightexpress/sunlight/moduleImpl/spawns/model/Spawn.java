package su.nightexpress.sunlight.moduleImpl.spawns.model;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.nightcore.util.placeholder.PlaceholderResolvable;
import su.nightexpress.nightcore.util.placeholder.PlaceholderResolver;
import su.nightexpress.sunlight.moduleImpl.spawns.SpawnsPlaceholders;
import su.nightexpress.sunlight.moduleImpl.spawns.config.SpawnsPerms;
import su.nightexpress.sunlight.utils.PermissionUtils;

import java.nio.file.Path;
import java.util.Set;

public class Spawn implements PlaceholderResolvable {

    private final String id;
    private final Path file;

    private String name;
    private Location blockPos;
    private String worldName;
    private NightItem icon;
    private boolean permissionRequired;
    private int priority;
    private SpawnRule loginRule;
    private SpawnRule respawnRule;

    private boolean dirty;

    public Spawn(final String id, final Path file) {
        this.id = id;
        this.file = file;
    }

    public void load() {
        FileConfig.load(this.file).edit(this::load);
    }

    public boolean load(final FileConfig config) {
        if (config.contains("teleport_on_login")) {
            final boolean enabled = config.getBoolean("teleport_on_login.enabled");
            final Set<String> ranks = config.getStringSet("teleport_on_login.groups");

            final SpawnRule rule = new SpawnRule(enabled, ranks);
            config.set("Rules.login", rule);
            config.remove("teleport_on_login");
        }

        if (config.contains("teleport_on_death")) {
            final boolean enabled = config.getBoolean("teleport_on_death.enabled");
            final Set<String> ranks = config.getStringSet("teleport_on_death.groups");

            final SpawnRule rule = new SpawnRule(enabled, ranks);
            config.set("rules.respawn", rule);
            config.remove("teleport_on_death");
        }

        this.worldName = config.getString("world");
        this.blockPos = new Location(
                Bukkit.getWorld(NamespacedKey.fromString(worldName)),
                config.getDouble("x", 0),
                config.getDouble("y", 0),
                config.getDouble("z", 0),
                (float) config.getDouble("yaw", 0), (float) config.getDouble("pitch", 0));

        this.setName(config.getString("name", id));
        this.setIcon(config.getCosmeticItem("icon", NightItem.fromType(Material.GRASS_BLOCK)));
        this.setPermissionRequired(config.getBoolean("permission_Required"));
        this.setPriority(config.getInt("priority"));

        this.setLoginRule(SpawnRule.read(config, "rules.login"));
        this.setRespawnRule(SpawnRule.read(config, "rules.respawn"));

        return true;
    }

    public void saveIfDirty() {
        if (!this.dirty) {
            return;
        }
        save();
        this.dirty = false;
    }

    public void save() {
        FileConfig.load(this.file).edit(this::writeToFile);
    }

    public void writeToFile(final FileConfig config) {
        config.set("name", this.name);
        config.set("world", this.worldName);
        config.set("icon", this.icon);
        config.set("x", this.blockPos.getBlockX());
        config.set("y", this.blockPos.getBlockY());
        config.set("z", this.blockPos.getBlockZ());
        config.set("yaw", this.blockPos.getYaw());
        config.set("pitch", this.blockPos.getPitch());
        config.set("permission_required", this.permissionRequired);
        config.set("priority", this.priority);
        config.set("rules.login", this.loginRule);
        config.set("rules.respawn", this.respawnRule);
    }

    public PlaceholderResolver placeholders() {
        return SpawnsPlaceholders.SPAWN.resolver(this);
    }

    public boolean isAvailableForRespawn(final Player player) {
        return this.hasPermission(player) && this.respawnRule.isApplicable(player);
    }

    public boolean isAvailableForJoin(final Player player) {
        return this.hasPermission(player) && this.loginRule.isApplicable(player);
    }

    public boolean hasPermission(final Player player) {
        if (!this.isPermissionRequired())
            return true;

        return PermissionUtils.hasChildAccess(player, SpawnsPerms.SPAWN, id);
    }

    public boolean isActive() {
        return blockPos.isWorldLoaded();
    }

    public World world() {
        return this.blockPos.isWorldLoaded() ? this.blockPos.getWorld() : null;
    }

    public Location getLocation() {
        return this.blockPos;
    }

    public void setLocation(final Location location) {
        final World locWorld = location.getWorld();
        if (locWorld == null)
            return;

        this.worldName = locWorld.getName();
        this.blockPos = new Location(locWorld,
                location.getBlockX(), location.getBlockY(), location.getBlockZ(),
                location.getYaw(), location.getPitch());
    }

    public boolean isDirty() {
        return this.dirty;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public void markClean() {
        this.dirty = false;
    }

    public String id() {
        return this.id;
    }

    public Path file() {
        return this.file;
    }

    public String worldname() {
        return worldName;
    }

    public Location location() {
        return this.blockPos;
    }

    public String name() {
        return this.name;
    }

    public void setName(final String name) {
        this.name = name;
    }

    public NightItem icon() {
        return this.icon.copy();
    }

    public void setIcon(final NightItem icon) {
        this.icon = icon.copy();
    }

    public boolean isPermissionRequired() {
        return this.permissionRequired;
    }

    public void setPermissionRequired(final boolean isPermission) {
        this.permissionRequired = isPermission;
    }

    public int priority() {
        return this.priority;
    }

    public void setPriority(final int priority) {
        this.priority = priority;
    }

    public SpawnRule loginRule() {
        return this.loginRule;
    }

    public void setLoginRule(final SpawnRule loginRule) {
        this.loginRule = (SpawnRule) loginRule;
    }

    public SpawnRule respawnRule() {
        return this.respawnRule;
    }

    public void setRespawnRule(final SpawnRule respawnRule) {
        this.respawnRule = (SpawnRule) respawnRule;
    }
}