package su.nightexpress.sunlight.moduleImpl.economy.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;

import java.util.*;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class BankMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;

    public BankMenu(SunLightPlugin plugin, EconomyModule module) {
        super(MenuType.GENERIC_9X6, AQUA.wrap("Bank"));
        this.plugin = plugin;
        this.module = module;
    }

    public boolean open(Player player, BankAccount bank) {
        if (bank != null) module.selectBank(player, bank);
        return this.show(this.plugin, player);
    }

    @Override public void registerActions() {}
    @Override public void registerConditions() {}
    @Override protected void onLoad(FileConfig config) {}
    @Override protected void onClick(ViewerContext context, InventoryClickEvent event) {}
    @Override protected void onDrag(ViewerContext context, InventoryDragEvent event) {}
    @Override protected void onClose(ViewerContext context, InventoryCloseEvent event) {}

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(45, 54).toArray());
    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> list) {
        Player player = context.getPlayer();
        BankAccount bank = module.primaryBank(player);
        if (bank == null) {
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(RED.wrap("No bank found")).setLore(List.of(GRAY.wrap("Use /bank create <name>"))), e -> {}).slots(22).build());
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")), e -> e.getViewer().closeMenu()).slots(49).build());
            return;
        }

        List<String> infoLore = new ArrayList<>();
        infoLore.add(GRAY.wrap("ID: ") + WHITE.wrap(bank.getId()));
        infoLore.add(GRAY.wrap("Type: ") + WHITE.wrap(bank.getType().name().toLowerCase(Locale.ROOT)));
        infoLore.add(GRAY.wrap("Owner: ") + WHITE.wrap(module.service().nameOf(bank.getOwnerId())));
        infoLore.add(GRAY.wrap("Members: ") + WHITE.wrap(String.valueOf(bank.getMembers().size())));
        infoLore.add(GRAY.wrap("Frozen: ") + WHITE.wrap(String.valueOf(bank.isFrozen())));
        infoLore.add(GRAY.wrap("Approval threshold: ") + WHITE.wrap(formatLimit(bank.getApprovalThreshold())));
        infoLore.add(GRAY.wrap("Daily withdraw limit: ") + WHITE.wrap(formatLimit(bank.getDailyWithdrawLimit())));
        infoLore.add(GRAY.wrap("Daily deposit limit: ") + WHITE.wrap(formatLimit(bank.getDailyDepositLimit())));
        infoLore.add("");
        infoLore.add(YELLOW.wrap("Click to switch bank"));
        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.CHEST).setDisplayName(AQUA.wrap(bank.getName())).setLore(infoLore), e -> {
            List<BankAccount> banks = module.banksOf(player.getUniqueId());
            if (banks.size() <= 1) { player.sendMessage("§7You have no other banks."); return; }
            int idx = 0;
            for (int i = 0; i < banks.size(); i++) if (banks.get(i).getId().equalsIgnoreCase(bank.getId())) { idx = i; break; }
            BankAccount next = banks.get((idx + 1) % banks.size());
            module.selectBank(player, next);
            this.plugin.runTask(() -> this.show(this.plugin, player));
        }).slots(4).build());

        List<Currency> currencies = module.dataManager().getCurrencies().values().stream().filter(Currency::isUsable).sorted(Comparator.comparing(Currency::getId)).toList();
        int slot = 9;
        for (Currency c : currencies) {
            if (slot >= 36) break;
            List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("Balance: ") + GREEN.wrap(c.format(bank.getBalance(c.getId()))));
            lore.add("");
            lore.add(YELLOW.wrap("Left-click: deposit"));
            lore.add(YELLOW.wrap("Right-click: withdraw"));
            lore.add(DARK_GRAY.wrap("Shift-click: deposit/withdraw all"));
            NightItem item = NightItem.fromType(c.isPrimary() ? Material.GOLD_INGOT : Material.SUNFLOWER)
                    .setDisplayName(GOLD.wrap(c.getName()) + DARK_GRAY.wrap(" (" + c.getId() + ")")).setLore(lore);
            list.add(MenuItem.builder().defaultState(item, e -> {
                BankAccount b = module.primaryBank(player);
                if (b == null) return;
                ClickType click = e.getEvent().getClick();
                if (click.isShiftClick() && click.isLeftClick()) {
                    double amount = module.service().getAccount(player.getUniqueId()).getBalance(c.getId());
                    if (amount <= 0D) { player.sendMessage("§cNo funds to deposit."); return; }
                    EconomyService.OperationResult res = module.service().bankDeposit(player.getUniqueId(), b, c, amount, player.hasPermission(EconomyPerms.BYPASS_CONFIRM), player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
                    handleResult(player, b, c, "BANK_DEPOSIT", res);
                    this.plugin.runTask(() -> this.show(this.plugin, player));
                    return;
                }
                if (click.isShiftClick() && click.isRightClick()) {
                    double amount = b.getBalance(c.getId());
                    if (amount <= 0D) { player.sendMessage("§cNo funds to withdraw."); return; }
                    EconomyService.OperationResult res = module.service().bankWithdraw(player.getUniqueId(), b, c, amount, player.hasPermission(EconomyPerms.BYPASS_CONFIRM), player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
                    handleResult(player, b, c, "BANK_WITHDRAW", res);
                    this.plugin.runTask(() -> this.show(this.plugin, player));
                    return;
                }
                if (click.isRightClick()) {
                    module.openBankAmountDialog(player, b, c, "withdraw", (p, amount) -> {
                        EconomyService.OperationResult res = module.service().bankWithdraw(p.getUniqueId(), b, c, amount, p.hasPermission(EconomyPerms.BYPASS_CONFIRM), p.hasPermission(EconomyPerms.BYPASS_FEE) || p.hasPermission(EconomyPerms.BYPASS_TAX));
                        handleResult(p, b, c, "BANK_WITHDRAW", res);
                        this.plugin.runTask(() -> this.show(this.plugin, player));
                    });
                    return;
                }
                module.openBankAmountDialog(player, b, c, "deposit", (p, amount) -> {
                    EconomyService.OperationResult res = module.service().bankDeposit(p.getUniqueId(), b, c, amount, p.hasPermission(EconomyPerms.BYPASS_CONFIRM), p.hasPermission(EconomyPerms.BYPASS_FEE) || p.hasPermission(EconomyPerms.BYPASS_TAX));
                    handleResult(p, b, c, "BANK_DEPOSIT", res);
                    this.plugin.runTask(() -> this.show(this.plugin, player));
                });
            }).slots(slot++).build());
        }

        int pending = bank.getPendingWithdrawalRequests().size();
        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.WRITABLE_BOOK).setDisplayName(ORANGE.wrap("Pending Requests")).setLore(List.of(GRAY.wrap("Pending: ") + WHITE.wrap(String.valueOf(pending)), "", YELLOW.wrap("Click to view in chat"))), e -> {
            BankAccount b = module.primaryBank(player);
            if (b == null) return;
            List<BankWithdrawalRequest> reqs = b.getPendingWithdrawalRequests();
            player.sendMessage("§6Pending requests for §f" + b.getName() + "§6: §f" + reqs.size());
            for (BankWithdrawalRequest r : reqs) {
                Currency c = module.dataManager().getCurrency(r.currencyId());
                String amt = c == null ? String.valueOf(r.gross()) : c.format(r.gross());
                player.sendMessage(" §e" + r.id() + " §7" + module.service().nameOf(r.actorId()) + " §f" + amt + " §7/bank approve " + r.id());
            }
            if (reqs.isEmpty()) player.sendMessage("§7No pending requests.");
        }).slots(45).build());

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.PLAYER_HEAD).setDisplayName(YELLOW.wrap("Members")).setLore(List.of(GRAY.wrap("Members: ") + WHITE.wrap(String.valueOf(bank.getMembers().size())), "", YELLOW.wrap("Click to view in chat"))), e -> {
            BankAccount b = module.primaryBank(player);
            if (b == null) return;
            player.sendMessage("§6Members of §f" + b.getName() + "§6:");
            b.getMembers().forEach((uid, role) -> player.sendMessage(" §e" + module.service().nameOf(uid) + " §8- §f" + role.name().toLowerCase(Locale.ROOT)));
        }).slots(46).build());

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.COMPARATOR).setDisplayName(LIGHT_PURPLE.wrap("Settings / Info")).setLore(List.of(GRAY.wrap("Approval: ") + WHITE.wrap(formatLimit(bank.getApprovalThreshold())), GRAY.wrap("Withdraw limit: ") + WHITE.wrap(formatLimit(bank.getDailyWithdrawLimit())), GRAY.wrap("Deposit limit: ") + WHITE.wrap(formatLimit(bank.getDailyDepositLimit())), "", YELLOW.wrap("Use /bank settings, /bank approval, /bank limits"))), e -> {
            player.sendMessage("§6Bank settings: /bank limits withdraw|deposit [value] [bank], /bank approval [value] [bank], /bank type <type> [bank], /bank memberlimit <member> <value> [bank]");
        }).slots(47).build());

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BOOK).setDisplayName(GREEN.wrap("Bank List")).setLore(List.of(GRAY.wrap("Your banks: ") + WHITE.wrap(String.valueOf(module.banksOf(player.getUniqueId()).size())), "", YELLOW.wrap("Click to list banks"))), e -> {
            module.openBankList(player, player.getUniqueId());
        }).slots(48).build());

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")), e -> e.getViewer().closeMenu()).slots(49).build());
    }

    private void handleResult(Player player, BankAccount bank, Currency currency, String op, EconomyService.OperationResult res) {
        if (res.confirmation != null) {
            module.openConfirmDialog(player, res.confirmation);
            return;
        }
        if (res.success && "APPROVAL_PENDING".equals(res.messageKey)) {
            player.sendMessage("§eWithdrawal request §f" + res.requestId + " §epending approval for " + currency.format(res.gross) + ".");
            return;
        }
        if (!res.success) {
            player.sendMessage("§cBank operation failed: " + res.messageKey);
            return;
        }
        player.sendMessage("§a" + op + " OK: net " + currency.format(res.net) + " (fee " + currency.format(res.fee) + ")");
    }

    private String formatLimit(double value) { return value < 0D ? "unlimited" : String.valueOf(value); }

    @Override public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {}
    @Override public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {}
}
