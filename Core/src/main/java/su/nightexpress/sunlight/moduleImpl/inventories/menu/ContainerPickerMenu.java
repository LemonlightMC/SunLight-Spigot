package su.nightexpress.sunlight.moduleImpl.inventories.menu;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;

import su.nightexpress.nightcore.ui.inventory.item.ItemState;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.api.PortableContainer;
import su.nightexpress.sunlight.moduleImpl.inventories.InventoriesModule;
import su.nightexpress.sunlight.moduleImpl.inventories.InventoriesPerms;

public class ContainerPickerMenu extends AbstractMenu {

    private final InventoriesModule module;

    public ContainerPickerMenu(SunLightPlugin plugin, InventoriesModule module) {
        super(MenuType.GENERIC_9X3, "Portable Containers");
        this.module = module;
        this.load(plugin);
    }

    @Override
    public void registerActions() {
    }

    @Override
    public void registerConditions() {
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.GRAY_STAINED_GLASS_PANE, 0, 1, 2, 3, 5, 6, 7, 8, 18, 19, 20, 21, 23, 24, 25, 26);
    }

    @Override
    protected void onLoad(su.nightexpress.nightcore.config.FileConfig config) {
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
        Player player = context.getPlayer();
        PortableContainer[] containers = PortableContainer.values();
        int[] slots = {9, 10, 11, 12, 13, 14, 15, 16};
        for (int i = 0; i < containers.length && i < slots.length; i++) {
            PortableContainer container = containers[i];
            if (!canUse(player, container)) continue;

            items.add(MenuItem.button()
                    .defaultState(ItemState.builder()
                            .icon(NightItem.fromType(icon(container))
                                    .setDisplayName(YELLOW.and(BOLD).wrap(displayName(container)))
                                    .setLore(List.of(GRAY.wrap("Click to open.")))
                                    .hideAllComponents())
                            .action(ctx -> {
                                ctx.getViewer().closeMenu();
                                this.module.openContainer(ctx.getPlayer(), container);
                            })
                            .build())
                    .slots(slots[i])
                    .build());
        }
    }

    @Override
    public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {
    }

    @Override
    public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {
    }

    private static boolean canUse(Player player, PortableContainer container) {
        String perm = switch (container) {
            case ANVIL -> InventoriesPerms.COMMAND + ".container.anvil";
            case LOOM -> InventoriesPerms.COMMAND + ".container.loom";
            case WORKBENCH -> InventoriesPerms.COMMAND + ".container.workbench";
            case SMITHING_TABLE -> InventoriesPerms.COMMAND + ".container.smithing";
            case GRINDSTONE -> InventoriesPerms.COMMAND + ".container.grindstone";
            case CARTOGRAPHY_TABLE -> InventoriesPerms.COMMAND + ".container.cartography";
            case ENCHANTING_TABLE -> InventoriesPerms.COMMAND + ".container.enchanting";
            case STONECUTTER -> InventoriesPerms.COMMAND + ".container.stonecutter";
        };
        return player.hasPermission(perm);
    }

    private static Material icon(PortableContainer container) {
        return switch (container) {
            case ANVIL -> Material.ANVIL;
            case LOOM -> Material.LOOM;
            case WORKBENCH -> Material.CRAFTING_TABLE;
            case SMITHING_TABLE -> Material.SMITHING_TABLE;
            case GRINDSTONE -> Material.GRINDSTONE;
            case CARTOGRAPHY_TABLE -> Material.CARTOGRAPHY_TABLE;
            case ENCHANTING_TABLE -> Material.ENCHANTING_TABLE;
            case STONECUTTER -> Material.STONECUTTER;
        };
    }

    private static String displayName(PortableContainer container) {
        return switch (container) {
            case ANVIL -> "Anvil";
            case LOOM -> "Loom";
            case WORKBENCH -> "Workbench";
            case SMITHING_TABLE -> "Smithing Table";
            case GRINDSTONE -> "Grindstone";
            case CARTOGRAPHY_TABLE -> "Cartography Table";
            case ENCHANTING_TABLE -> "Enchanting Table";
            case STONECUTTER -> "Stonecutter";
        };
    }
}
