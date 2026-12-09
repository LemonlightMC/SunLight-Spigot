package su.nightexpress.sunlight.moduleImpl.homes;

import org.bukkit.Tag;
import org.bukkit.inventory.ItemStack;

import su.nightexpress.nightcore.integration.item.AdaptedItem;
import su.nightexpress.nightcore.integration.item.ItemBridge;
import su.nightexpress.nightcore.util.BukkitThing;

import java.util.HashMap;
import java.util.Map;

public class HomeDefaults {

    public static final String DEFAULT_HOME_ID = "default";

    public static final String DEFAULT_LIST_ALIAS = "homelist";
    public static final String DEFAULT_TELEPORT_ALIAS = "home";

    public static Map<String, AdaptedItem> getDefaultIconPresets() {
        Map<String, AdaptedItem> map = new HashMap<>();

        Tag.BEDS.getValues().forEach(material -> {
            try {
                AdaptedItem adapted = ItemBridge.get().adapt(new ItemStack(material));
                if (adapted != null) {
                    map.put(BukkitThing.getValue(material), adapted);
                }
            }
            catch (Throwable ignored) {
                // Ignore broken third-party item providers (e.g. version-mismatched integrations).
            }
        });

        return map;
    }
}
