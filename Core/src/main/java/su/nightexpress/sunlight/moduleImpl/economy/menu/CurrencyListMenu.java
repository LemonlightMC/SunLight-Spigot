package su.nightexpress.sunlight.moduleImpl.economy.menu;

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
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class CurrencyListMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;

    public CurrencyListMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X4, AQUA.wrap("Currencies"));
        this.plugin = plugin;
        this.module = module;
    }

    public boolean open(final Player viewer) {
        return this.show(this.plugin, viewer);
    }

    @Override
    public void registerActions() {
    }

    @Override
    public void registerConditions() {
    }

    @Override
    protected void onLoad(final FileConfig config) {
    }

    @Override
    protected void onClick(final ViewerContext context, final InventoryClickEvent event) {
    }

    @Override
    protected void onDrag(final ViewerContext context, final InventoryDragEvent event) {
    }

    @Override
    protected void onClose(final ViewerContext context, final InventoryCloseEvent event) {
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(27, 36).toArray());
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final List<Currency> currencies = new ArrayList<>(module.dataManager().getCurrencies().values());
        currencies.sort(Comparator.comparing(Currency::id, String.CASE_INSENSITIVE_ORDER));

        int slot = 0;
        for (final Currency currency : currencies) {
            if (slot >= 27) {
                break;
            }
            final List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("Material: ") + WHITE.wrap(currency.itemMaterial().name()));
            lore.add(GRAY.wrap("Enabled: ") + WHITE.wrap(String.valueOf(currency.isEnabled())));
            lore.add(GRAY.wrap("Primary: ") + WHITE.wrap(String.valueOf(currency.isPrimary())));
            lore.add("");
            lore.add(YELLOW.wrap("Click to configure this currency's item"));
            final NightItem item = NightItem.fromType(currency.itemMaterial())
                    .setDisplayName(GOLD.wrap(currency.name()) + DARK_GRAY.wrap(" (" + currency.id() + ")"))
                    .setLore(lore);
            list.add(MenuItem.builder().defaultState(item, e -> module.openCurrencyItemMenu(context.getPlayer(),
                    currency)).slots(slot++).build());
        }

        if (currencies.isEmpty()) {
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER)
                    .setDisplayName(RED.wrap("No currencies")), e -> {
                    }).slots(13).build());
        }

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")),
                        e -> e.getViewer().closeMenu())
                .slots(31).build());
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
