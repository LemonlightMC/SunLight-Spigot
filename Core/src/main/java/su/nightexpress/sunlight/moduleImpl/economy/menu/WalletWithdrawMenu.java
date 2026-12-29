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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultItemWithdraw;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;
import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.handleResult;

public class WalletWithdrawMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, String> currencyByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> navigatingByViewer = new ConcurrentHashMap<>();

    public WalletWithdrawMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X4, GOLD.wrap("Withdraw To Item"));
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
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.of(0, 1, 2, 3, 5, 6, 7, 8, 9, 17, 18, 26, 27, 35).toArray());
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(27, 36).toArray());
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final Player player = context.getPlayer();
        final UUID viewerId = player.getUniqueId();
        final String currencyId = this.currencyByViewer.get(viewerId);
        final Currency currency = currencyId == null ? null : this.module.dataManager().getCurrency(currencyId);
        if (currency == null || !currency.isUsable()) {
            this.navigatingByViewer.put(viewerId, Boolean.TRUE);
            player.closeInventory();
            this.plugin.runTask(() -> this.module.openWallet(player));
            return;
        }

        final PlayerAccount acc = this.module.service().getAccount(viewerId);
        final BigDecimal balance = acc.getBalance(currency);

        final List<String> infoLore = new ArrayList<>();
        infoLore.add(GRAY.wrap("Currency: ") + WHITE.wrap(currency.displayName()));
        infoLore.add(GRAY.wrap("Balance: ") + GREEN.wrap(currency.format(balance)));
        infoLore.add("");
        infoLore.add(YELLOW.wrap("Choose an amount to withdraw as an item."));
        list.add(MenuItem.builder().defaultState(NightItem.fromType(currency.itemMaterial())
                .setDisplayName(GOLD.wrap("Withdraw " + currency.displayName()))
                .setLore(infoLore), e -> {
        }).slots(4).build());

        final BigDecimal[] presets = new BigDecimal[] {
                BigDecimal.ONE,
                BigDecimal.TEN,
                new BigDecimal("64"),
                new BigDecimal("100"),
                new BigDecimal("500")
        };
        final int[] slots = new int[] { 19, 20, 21, 22, 23 };
        for (int i = 0; i < presets.length; i++) {
            final BigDecimal amount = presets[i];
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.GOLD_NUGGET)
                    .setDisplayName(YELLOW.wrap(currency.format(amount)))
                    .setLore(List.of(GRAY.wrap("Click to withdraw this amount."))), e -> {
                this.doWithdraw(player, currency, amount);
            }).slots(slots[i]).build());
        }

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.CHEST)
                .setDisplayName(GREEN.wrap("Withdraw All"))
                .setLore(List.of(
                        GRAY.wrap("Withdraw your full balance."),
                        GRAY.wrap("Balance: ") + WHITE.wrap(currency.format(balance))
                )), e -> {
            final BigDecimal current = this.module.service().getAccount(viewerId).getBalance(currency);
            if (current.signum() <= 0) {
                this.module.sendPrefixed(EconomyLang.ERROR_NO_FUNDS_WITHDRAW, player);
                return;
            }
            this.doWithdraw(player, currency, current);
        }).slots(24).build());

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.ANVIL)
                .setDisplayName(AQUA.wrap("Custom Amount"))
                .setLore(List.of(GRAY.wrap("Enter a custom amount."))), e -> {
            this.navigatingByViewer.put(viewerId, Boolean.TRUE);
            this.module.openItemWithdrawAmountDialog(player, currency);
        }).slots(25).build());

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.ARROW)
                .setDisplayName(GRAY.wrap("Back"))
                .setLore(List.of(DARK_GRAY.wrap("Return to wallet"))), e -> {
            this.navigatingByViewer.put(viewerId, Boolean.TRUE);
            this.currencyByViewer.remove(viewerId);
            e.getViewer().closeMenu();
            this.plugin.runTask(() -> this.module.openWallet(player));
        }).slots(31).build());
    }

    private void doWithdraw(final Player player, final Currency currency, final BigDecimal amount) {
        final EconomyResultItemWithdraw result = this.module.service().withdrawToItem(
                player.getUniqueId(), player.getName(), currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE)
                        || player.hasPermission(EconomyPerms.BYPASS_TAX));

        if (handleResult(this.module, player, result)) {
            if (result.confirmation == null) {
                this.plugin.runTask(() -> this.show(this.plugin, player));
            }
            return;
        }
        if (result.confirmation != null) {
            this.module.confirmationService().openConfirm(player, result.confirmation);
            return;
        }
        result.sendMessage(this.module, player);
        this.plugin.runTask(() -> this.show(this.plugin, player));
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
