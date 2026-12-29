package su.nightexpress.sunlight.moduleImpl.economy.menu;

import org.bukkit.Bukkit;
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
import su.nightexpress.nightcore.util.profile.PlayerProfiles;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class WalletPayPlayerMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, String> currencyByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> navigatingByViewer = new ConcurrentHashMap<>();

    public WalletPayPlayerMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X5, GOLD.wrap("Pay: Select Player"));
        this.plugin = plugin;
        this.module = module;
        this.load(plugin);
    }

    public boolean open(final Player viewer, final Currency currency) {
        if (currency == null) return false;
        this.currencyByViewer.put(viewer.getUniqueId(), currency.id());
        this.navigatingByViewer.remove(viewer.getUniqueId());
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
        final UUID id = context.getPlayer().getUniqueId();
        this.currencyByViewer.remove(id);
        final boolean navigating = Boolean.TRUE.equals(this.navigatingByViewer.remove(id));
        if (!navigating && event.getReason() == InventoryCloseEvent.Reason.PLAYER) {
            this.plugin.runTask(() -> this.module.openWallet(context.getPlayer()));
        }
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.of(0,1,2,3,5,6,7,8,9,17,18,26,27,35,36,37,38,39,40,41,42,43,44).toArray());
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final Player player = context.getPlayer();
        final UUID viewerId = player.getUniqueId();
        final String currencyId = this.currencyByViewer.get(viewerId);
        final Currency currency = currencyId == null ? null : this.module.dataManager().getCurrency(currencyId);
        if (currency == null || !currency.isUsable()) {
            this.plugin.runTask(() -> this.module.openWallet(player));
            player.closeInventory();
            return;
        }

        final List<String> infoLore = new ArrayList<>();
        infoLore.add(GRAY.wrap("Currency: ") + WHITE.wrap(currency.displayName()));
        infoLore.add(GRAY.wrap("Select a player to pay."));
        infoLore.add("");
        infoLore.add(YELLOW.wrap("Click a player head to continue."));
        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.SUNFLOWER)
                .setDisplayName(GOLD.wrap("Pay Player"))
                .setLore(infoLore), e -> {
        }).slots(4).build());

        final List<Player> targets = new ArrayList<>(Bukkit.getOnlinePlayers());
        targets.removeIf(p -> p.getUniqueId().equals(viewerId));
        targets.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));

        int slot = 10;
        for (final Player target : targets) {
            if (slot > 34) break;
            while (isBorderSlot(slot)) slot++;
            if (slot > 34) break;

            final NightItem head = NightItem.fromType(Material.PLAYER_HEAD)
                    .setSkullOwner(PlayerProfiles.create(target.getUniqueId(), target.getName()))
                    .setDisplayName(GREEN.wrap(target.getName()))
                    .setLore(List.of(
                            GRAY.wrap("Click to pay this player."),
                            DARK_GRAY.wrap("Currency: " + currency.id())
                    ));

            final int s = slot;
            list.add(MenuItem.builder().defaultState(head, e -> {
                this.navigatingByViewer.put(viewerId, Boolean.TRUE);
                this.currencyByViewer.remove(viewerId);
                this.module.openPayAmountDialog(player, target.getUniqueId(), target.getName(), currency);
            }).slots(s).build());
            slot++;
        }

        if (targets.isEmpty()) {
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER)
                    .setDisplayName(RED.wrap("No players online"))
                    .setLore(List.of(GRAY.wrap("There is nobody else to pay."))), e -> {
            }).slots(22).build());
        }

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.ARROW)
                .setDisplayName(GRAY.wrap("Back"))
                .setLore(List.of(DARK_GRAY.wrap("Return to wallet"))), e -> {
            this.navigatingByViewer.put(viewerId, Boolean.TRUE);
            this.currencyByViewer.remove(viewerId);
            e.getViewer().closeMenu();
            this.plugin.runTask(() -> this.module.openWallet(player));
        }).slots(40).build());
    }

    private static boolean isBorderSlot(final int slot) {
        return slot < 9 || slot % 9 == 0 || slot % 9 == 8 || slot >= 36;
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
