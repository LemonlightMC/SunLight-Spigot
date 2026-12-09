package su.nightexpress.sunlight.moduleImpl.homes.config;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.configuration.AbstractConfig;
import su.nightexpress.nightcore.configuration.ConfigProperty;
import su.nightexpress.nightcore.configuration.ConfigType;
import su.nightexpress.nightcore.configuration.ConfigTypes;
import su.nightexpress.nightcore.integration.item.AdaptedItem;
import su.nightexpress.nightcore.integration.item.ItemBridge;
import su.nightexpress.nightcore.integration.item.codec.AdaptedItemCodec;
import su.nightexpress.nightcore.integration.permission.PermissionPlugins;
import su.nightexpress.nightcore.util.BukkitThing;
import su.nightexpress.nightcore.util.LowerCase;
import su.nightexpress.nightcore.util.RankTable;
import su.nightexpress.sunlight.moduleImpl.homes.HomeDefaults;
import su.nightexpress.sunlight.utils.Utils;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class HomesSettings extends AbstractConfig {

        private static final ConfigType<AdaptedItem> ADAPTED_ITEM_CONFIG_TYPE = ConfigType.of(
                        (config, path) -> AdaptedItemCodec.INSTANCE.read(config, path, null),
                        AdaptedItemCodec.INSTANCE::write);

        private static final ConfigType<RankTable> RANK_TABLE_CONFIG_TYPE = ConfigType.of(
                        RankTable::read,
                        FileConfig::set);

        private final ConfigProperty<Integer> dataSaveInterval = this.addProperty(ConfigTypes.INT, "Data.Save_Interval",
                        60,
                        "Sets how often (in seconds) loaded homes will save their changes to the database.");

        private final ConfigProperty<Boolean> bedModeEnabled = this.addProperty(ConfigTypes.BOOLEAN,
                        "Creation.BedMode.Enabled",
                        true,
                        "Sets whether or not players can use beds to set home locations.");

        private final ConfigProperty<Boolean> bedModeOverrideRespawn = this.addProperty(ConfigTypes.BOOLEAN,
                        "Creation.BedMode.OverrideRespawn",
                        false,
                        "When enabled, overrides vanilla bed respawn point mechanic.",
                        "Respawn point is set to the latest created/updated bed home.");

        private final ConfigProperty<Boolean> bedModeColors = this.addProperty(ConfigTypes.BOOLEAN,
                        "Creation.BedMode.Colors",
                        false,
                        "When enabled, each bed color will set different home point.");

        private final ConfigProperty<String> iconDefaultId = this.addProperty(ConfigTypes.STRING,
                        "Home.Icon.Default-Id",
                        BukkitThing.getValue(Material.RED_BED),
                        "");

        private final ConfigProperty<Map<String, AdaptedItem>> iconPresets = this.addProperty(
                        ConfigTypes.forMapWithLowerKeys(ADAPTED_ITEM_CONFIG_TYPE),
                        "Home.Icon.Presets",
                        java.util.Collections.emptyMap(),
                        "");

        private final ConfigProperty<Boolean> checkBuildAccess = this.addProperty(ConfigTypes.BOOLEAN,
                        "Creation.Check_Build_Access",
                        true,
                        "When enabled, simulates player block place event to check for build access.",
                        "If building is not allowed, home can't be created.");

        private final ConfigProperty<Set<String>> worldBlacklist = this.addProperty(ConfigTypes.STRING_SET_LOWER_CASE,
                        "Creation.World_Blacklist",
                        Set.of("world_name", "another_world"),
                        "A list of worlds, where homes can not be created.");

        private final ConfigProperty<RankTable> homesPerRank = this.addProperty(RANK_TABLE_CONFIG_TYPE,
                        "Creation.Amount_Per_Rank",
                        RankTable.builder(RankTable.Mode.RANK, 1)
                                        .addRankValue("vip", 3)
                                        .addRankValue("gold", 5)
                                        .addRankValue("admin", -1)
                                        .permissionPrefix("homes.amount.")
                                        .build(),
                        "Sets how much homes a player can create depends on their rank/permissions.",
                        "",
                        "If player is in multiple groups listed here, the greater value will be used.",
                        "If player is not in any group listed here, the 'default' value will be used if present.",
                        "",
                        "[*] Requires %s with a compatible permissions plugin OR %s to work.".formatted(
                                        PermissionPlugins.VAULT,
                                        PermissionPlugins.LUCK_PERMS),
                        "Use '-1' for unlimited amount.");

        private final ConfigProperty<Double> creationCost = this.addProperty(ConfigTypes.DOUBLE, "Creation.Cost",
                        0D,
                        "Sets how much it costs (in Vault currency) to create a new home.",
                        "Set to '0' to disable.");

        private final ConfigProperty<Double> teleportCost = this.addProperty(ConfigTypes.DOUBLE, "Teleport.Cost",
                        0D,
                        "Sets how much it costs (in Vault currency) to teleport to a home.",
                        "Set to '0' to disable.");

        public int getDataSaveInterval() {
                return this.dataSaveInterval.get();
        }

        public boolean isBedModeEnabled() {
                return this.bedModeEnabled.get();
        }

        public boolean isBedModeOverrideRespawn() {
                return this.bedModeOverrideRespawn.get();
        }

        public boolean isBedModeWithColors() {
                return this.bedModeColors.get();
        }

        public AdaptedItem getIconOrDefault(String iconId) {
                AdaptedItem preset = this.getIconPreset(iconId);
                if (preset != null) return preset;
                AdaptedItem def = this.getIconPreset(this.getDefaultIconId());
                if (def != null) return def;
                try {
                        AdaptedItem adapted = ItemBridge.get().adapt(new ItemStack(Material.RED_BED));
                        if (adapted != null) return adapted;
                }
                catch (Throwable ignored) {
                        // Broken third-party item provider; fall through to a non-adapting path.
                }
                return null;
        }

        public String getDefaultIconId() {
                return this.iconDefaultId.get();
        }

        public Map<String, AdaptedItem> getIconPresets() {
                Map<String, AdaptedItem> configured = this.iconPresets.get();
                if (configured == null || configured.isEmpty()) {
                        return Map.copyOf(HomeDefaults.getDefaultIconPresets());
                }
                return Map.copyOf(configured);
        }

        public AdaptedItem getIconPreset(String iconId) {
                AdaptedItem configured = this.iconPresets.get().get(Utils.lowercase(iconId));
                if (configured != null) return configured;
                return HomeDefaults.getDefaultIconPresets().get(Utils.lowercase(iconId));
        }

        public boolean isCheckBuildAccess() {
                return this.checkBuildAccess.get();
        }

        public boolean isBlacklistedWorld(String world) {
                return this.worldBlacklist.get().contains(Utils.lowercase(world));
        }

        public RankTable getHomesByRankAmount() {
                return this.homesPerRank.get();
        }

        public double getCreationCost() {
                return this.creationCost.get();
        }

        public double getTeleportCost() {
                return this.teleportCost.get();
        }
}
