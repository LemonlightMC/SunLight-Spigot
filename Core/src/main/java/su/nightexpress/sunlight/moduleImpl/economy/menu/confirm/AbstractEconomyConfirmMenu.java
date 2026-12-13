package su.nightexpress.sunlight.moduleImpl.economy.menu.confirm;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationPending;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public abstract class AbstractEconomyConfirmMenu<T extends ConfirmationPending> extends AbstractMenu {

    protected static final int SLOT_INFO = 13;
    protected static final int SLOT_CONFIRM = 11;
    protected static final int SLOT_CANCEL = 15;

    protected final EconomyModule module;
    protected final Class<T> pendingType;

    protected AbstractEconomyConfirmMenu(EconomyModule module, String title, Class<T> pendingType) {
        super(MenuType.GENERIC_9X3, title);
        this.module = module;
        this.pendingType = pendingType;
    }

    public boolean open(Player player) {
        return this.show(module.plugin(), player);
    }

    protected abstract List<String> infoLore(Player player, T pending);

    protected abstract String infoName();

    @Override
    public void registerActions() {
    }

    @Override
    public void registerConditions() {
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.GRAY_STAINED_GLASS_PANE, IntStream.range(0, 27).toArray());
    }

    @Override
    protected void onLoad(FileConfig config) {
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
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> list) {
        Player player = context.getPlayer();
        ConfirmationPending pending = this.module.confirmationService().get(player.getUniqueId());
        if (!this.pendingType.isInstance(pending)) {
            list.add(MenuItem.builder()
                    .defaultState(NightItem.fromType(Material.BARRIER)
                            .setDisplayName(RED.wrap("No pending confirmation"))
                            .setLore(List.of(GRAY.wrap("This confirmation has expired."))),
                            e -> e.getViewer().closeMenu())
                    .slots(SLOT_INFO)
                    .build());
            list.add(this.cancelButton());
            return;
        }

        List<String> lore = new ArrayList<>(this.infoLore(player, this.pendingType.cast(pending)));
        lore.add("");
        lore.add(YELLOW.wrap("Choose confirm or cancel."));

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.PAPER)
                        .setDisplayName(YELLOW.wrap(this.infoName()))
                        .setLore(lore), e -> {
                        })
                .slots(SLOT_INFO)
                .build());

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.LIME_DYE)
                        .setDisplayName(GREEN.wrap("Confirm"))
                        .setLore(List.of(GRAY.wrap("Click to confirm this operation."))), e -> {
                            e.getViewer().closeMenu();
                            this.module.confirmationService().confirm(player.getUniqueId());
                        })
                .slots(SLOT_CONFIRM)
                .build());

        list.add(this.cancelButton());
    }

    protected MenuItem cancelButton() {
        return MenuItem.builder()
                .defaultState(NightItem.fromType(Material.RED_DYE)
                        .setDisplayName(RED.wrap("Cancel"))
                        .setLore(List.of(GRAY.wrap("Click to cancel."))), e -> {
                            e.getViewer().closeMenu();
                            this.module.confirmationService().cancel(e.getPlayer().getUniqueId());
                        })
                .slots(SLOT_CANCEL)
                .build();
    }

    @Override
    public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {
    }

    @Override
    public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {
    }
}
