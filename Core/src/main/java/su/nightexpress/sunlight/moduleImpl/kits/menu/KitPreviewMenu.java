package su.nightexpress.sunlight.moduleImpl.kits.menu;

import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MenuType;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.configuration.ConfigProperty;
import su.nightexpress.nightcore.configuration.ConfigTypes;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractObjectMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.kits.KitFiles;
import su.nightexpress.sunlight.moduleImpl.kits.KitsModule;
import su.nightexpress.sunlight.moduleImpl.kits.model.Kit;
import su.nightexpress.sunlight.moduleImpl.kits.model.KitContent;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class KitPreviewMenu extends AbstractObjectMenu<Kit> {

    private final KitsModule module;

    private List<Integer> fusedSlots;

    public KitPreviewMenu(SunLightPlugin plugin, KitsModule module) {
        super(MenuType.GENERIC_9X6, "Kit Preview", Kit.class);
        this.module = module;

        FileConfig config = FileConfig.load(module.getLocalUIPath(), KitFiles.FILE_UI_KIT_PREVIEW);
        this.sanitizeLegacyConfig(config);
        this.load(plugin, config);
    }

    private void sanitizeLegacyConfig(FileConfig config) {
        boolean changed = false;
        for (String key : new String[] {"Content.Hotbar-Slots", "Content.Inventory-Slots", "Content.Armor-Slots", "Content.Extra-Slots"}) {
            // Old/broken format: key was stored as a section (e.g. with Item/Slots sub-keys)
            // instead of an int array, which makes nightcore log "Invalid material 'null'".
            Object value = config.get(key);
            boolean brokenSection = config.contains(key + ".Item") || config.contains(key + ".Slots")
                    || (value != null && !(value instanceof List<?>) && !(value instanceof int[]) && !(value instanceof String));
            if (brokenSection) {
                Object oldSlots = config.get(key + ".Slots");
                config.remove(key);
                if (oldSlots instanceof List<?> list && !list.isEmpty()) {
                    config.set(key, list);
                }
                else if (oldSlots instanceof String s && !s.isBlank()) {
                    config.set(key, s);
                }
                // Otherwise leave missing so resolveWithDefaults() writes the correct default.
                changed = true;
            }
            else if (value instanceof List<?> list && list.isEmpty()) {
                // Empty list is not useful; let defaults restore it.
                config.remove(key);
                changed = true;
            }
        }
        if (changed) {
            config.saveChanges();
        }
    }

    @Override
    public void registerActions() {

    }

    @Override
    public void registerConditions() {

    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.GRAY_STAINED_GLASS_PANE, IntStream.range(5, 9).toArray());
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(9, 18).toArray());

        this.addDefaultButton("return", MenuItem.button()
                .defaultState(NightItem.fromType(Material.ARROW).setDisplayName(WHITE.wrap("Back to Kits")),
                        context -> {
                            this.module.openKitsMenu(context.getPlayer());
                        })
                .slots(8)
                .build());
    }

    @Override
    protected void onLoad(FileConfig config) {
        int[] hotbarSlots = ConfigProperty
                .of(ConfigTypes.INT_ARRAY, "Content.Hotbar-Slots", IntStream.range(45, 54).toArray())
                .resolveWithDefaults(config);
        int[] itemSlots = ConfigProperty
                .of(ConfigTypes.INT_ARRAY, "Content.Inventory-Slots", IntStream.range(18, 45).toArray())
                .resolveWithDefaults(config);
        int[] armorSlots = ConfigProperty
                .of(ConfigTypes.INT_ARRAY, "Content.Armor-Slots", IntStream.range(0, 4).toArray())
                .resolveWithDefaults(config);
        int[] extraSlots = ConfigProperty.of(ConfigTypes.INT_ARRAY, "Content.Extra-Slots", new int[] { 4 })
                .resolveWithDefaults(config);

        this.fusedSlots = new ArrayList<>();
        this.fusedSlots.addAll(IntStream.of(hotbarSlots).boxed().toList());
        this.fusedSlots.addAll(IntStream.of(itemSlots).boxed().toList());
        this.fusedSlots.addAll(IntStream.of(armorSlots).boxed().toList());
        this.fusedSlots.addAll(IntStream.of(extraSlots).boxed().toList());
    }

    @Override
    protected void onClick(ViewerContext context, InventoryClickEvent event) {

    }

    @Override
    protected void onDrag(ViewerContext context, InventoryDragEvent event) {

    }

    @Override
    protected void onClose(ViewerContext context, InventoryCloseEvent event) {

    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> items) {
        Kit kit = this.getObject(context);
        KitContent content = kit.definition().getContent();

        content.getItemBySlotMap().forEach((slotIndex, item) -> {
            if (slotIndex >= this.fusedSlots.size())
                return;

            int slot = this.fusedSlots.get(slotIndex);

            ItemStack itemStack = item.createItem();
            if (itemStack != null) {
                inventory.setItem(slot, itemStack);
            }
        });
    }

    @Override
    public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {

    }

    @Override
    public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {

    }
}
