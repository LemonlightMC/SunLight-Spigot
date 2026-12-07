package su.nightexpress.sunlight.moduleImpl.kits.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import org.bukkit.inventory.ItemStack;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.config.Writeable;
import su.nightexpress.nightcore.integration.item.AdaptedItem;
import su.nightexpress.nightcore.integration.item.codec.AdaptedItemCodec;
import su.nightexpress.nightcore.util.Numbers;

public class KitContent implements Writeable {

    private final Map<Integer, AdaptedItem> itemBySlotMap;

    public KitContent(Map<Integer, AdaptedItem> itemBySlotMap) {
        this.itemBySlotMap = itemBySlotMap;
    }

    public static KitContent empty() {
        return new KitContent(new HashMap<>());
    }

    public static KitContent copyOf(KitContent other) {
        return new KitContent(new HashMap<>(other.getItemBySlotMap()));
    }

    public static KitContent read(FileConfig config, String path) {
        Map<Integer, AdaptedItem> itemBySlotMap = new HashMap<>();

        config.getSection(path).forEach(sId -> {
            int slot = Numbers.parseInteger(sId).orElse(-1);
            if (slot < 0)
                return;

            AdaptedItem adaptedItem = AdaptedItemCodec.INSTANCE.read(config, path + "." + sId, null);
            if (adaptedItem == null)
                return;

            itemBySlotMap.put(slot, adaptedItem);
        });

        return new KitContent(itemBySlotMap);
    }

    @Override
    public void write(FileConfig config, String path) {
        config.remove(path);

        this.itemBySlotMap.forEach((slot, adaptedItem) -> AdaptedItemCodec.INSTANCE.write(config, path + "." + slot, adaptedItem));
    }

    public List<ItemStack> give(BiConsumer<Integer, ItemStack> consumer) {
        List<ItemStack> leftovers = new ArrayList<>();
        this.itemBySlotMap.forEach((slot, adaptedItem) -> {
            ItemStack itemStack = adaptedItem.createItem();
            if (itemStack != null) {
                consumer.accept(slot, itemStack);
            }
        });

        return leftovers;
    }

    public Map<Integer, AdaptedItem> getItemBySlotMap() {
        return this.itemBySlotMap;
    }
}
