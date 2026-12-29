package su.nightexpress.sunlight.moduleImpl.economy.menu;

import java.math.BigDecimal;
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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm.Role;
import su.nightexpress.sunlight.utils.Utils;

import java.util.*;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class BankMenu extends AbstractMenu {

        private final SunLightPlugin plugin;
        private final EconomyModule module;
        private final java.util.Map<java.util.UUID, Boolean> returnToWalletByViewer = new java.util.concurrent.ConcurrentHashMap<>();

        public BankMenu(final SunLightPlugin plugin, final EconomyModule module) {
                super(MenuType.GENERIC_9X6, AQUA.wrap("Bank"));
                this.plugin = plugin;
                this.module = module;
                this.load(plugin);
        }

        public boolean open(final Player player, final BankAccount bank) {
                return this.open(player, bank, false);
        }

        public boolean open(final Player player, final BankAccount bank, final boolean returnToWallet) {
                if (bank != null) {
                        module.bankService().selectBank(player, bank);
                }
                final java.util.UUID id = player.getUniqueId();
                if (returnToWallet) {
                        this.returnToWalletByViewer.put(id, Boolean.TRUE);
                } else {
                        this.returnToWalletByViewer.remove(id);
                }
                return this.show(this.plugin, player);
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
                final java.util.UUID id = context.getPlayer().getUniqueId();
                final boolean returnToWallet = Boolean.TRUE.equals(this.returnToWalletByViewer.remove(id));
                if (returnToWallet && event.getReason() == InventoryCloseEvent.Reason.PLAYER) {
                        this.plugin.runTask(() -> this.module.openWallet(context.getPlayer()));
                }
        }

        @Override
        public void defineDefaultLayout() {
                this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(45, 54).toArray());
        }

        @Override
        public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
                        final List<MenuItem> list) {
                final Player player = context.getPlayer();
                final BankAccount bank = module.bankService().primaryBank(player.getUniqueId());
                if (bank == null) {
                        list.add(MenuItem.builder()
                                        .defaultState(NightItem.fromType(Material.BARRIER)
                                                        .setDisplayName(RED.wrap("No bank found"))
                                                        .setLore(List.of(GRAY.wrap("Use /bank create <name>"))), e -> {
                                                        })
                                        .slots(22).build());
                        list.add(MenuItem.builder()
                                        .defaultState(NightItem.fromType(Material.BARRIER)
                                                        .setDisplayName(GRAY.wrap(Boolean.TRUE.equals(this.returnToWalletByViewer.get(player.getUniqueId())) ? "Back" : "Close")),
                                                        e -> {
                                                                if (Boolean.TRUE.equals(this.returnToWalletByViewer.remove(player.getUniqueId()))) {
                                                                        this.plugin.runTask(() -> this.module.openWallet(player));
                                                                        e.getViewer().closeMenu();
                                                                        return;
                                                                }
                                                                e.getViewer().closeMenu();
                                                        })
                                        .slots(49).build());
                        return;
                }

                final List<String> infoLore = new ArrayList<>();
                infoLore.add(GRAY.wrap("Type: ") + WHITE.wrap(bank.type().displayName()));
                infoLore.add(GRAY.wrap("Owner: ") + WHITE.wrap(bank.ownerName()));
                infoLore.add(GRAY.wrap("Members: ") + WHITE.wrap(String.valueOf(bank.memberCount())));
                infoLore.add(GRAY.wrap("Frozen: ") + WHITE.wrap(String.valueOf(bank.isFrozen())));
                infoLore.add(GRAY.wrap("Approval threshold: ") + WHITE.wrap(formatLimit(bank.approvalThreshold())));
                infoLore.add(GRAY.wrap("Daily withdraw limit: ") + WHITE.wrap(formatLimit(bank.dailyWithdrawLimit())));
                infoLore.add(GRAY.wrap("Daily deposit limit: ") + WHITE.wrap(formatLimit(bank.dailyDepositLimit())));
                infoLore.add("");
                infoLore.add(YELLOW.wrap("Click to switch bank"));
                list.add(MenuItem.builder()
                                .defaultState(
                                                NightItem.fromType(Material.CHEST)
                                                                .setDisplayName(AQUA.wrap(bank.name()))
                                                                .setLore(infoLore),
                                                e -> {
                                                        final List<BankAccount> banks = module.bankService()
                                                                        .banksOf(player.getUniqueId());
                                                        if (banks.size() <= 1) {
                                                                module.sendPrefixed(EconomyLang.BANK_NO_OTHER_BANKS,
                                                                                player);
                                                                return;
                                                        }
                                                        int idx = 0;
                                                        for (int i = 0; i < banks.size(); i++)
                                                                if (banks.get(i).id().equals(bank.id())) {
                                                                        idx = i;
                                                                        break;
                                                                }
                                                        final BankAccount next = banks.get((idx + 1) % banks.size());
                                                        module.bankService().selectBank(player, next);
                                                        this.plugin.runTask(() -> this.show(this.plugin, player));
                                                })
                                .slots(4).build());

                final List<Currency> currencies = module.dataManager().getCurrencies().values().stream()
                                .filter(Currency::isUsable)
                                .sorted(Comparator.comparing(Currency::id)).toList();
                int slot = 9;
                for (final Currency c : currencies) {
                        if (slot >= 36)
                                break;
                        final List<String> lore = new ArrayList<>();
                        lore.add(GRAY.wrap("Balance: ") + GREEN.wrap(c.format(bank.getBalance(c))));
                        lore.add("");
                        lore.add(YELLOW.wrap("Left-click: deposit"));
                        lore.add(YELLOW.wrap("Right-click: withdraw"));
                        lore.add(DARK_GRAY.wrap("Shift-click: deposit/withdraw all"));
                        final NightItem item = NightItem
                                        .fromType(c.isPrimary() ? Material.GOLD_INGOT : Material.SUNFLOWER)
                                        .setDisplayName(GOLD.wrap(c.name()) + DARK_GRAY.wrap(" (" + c.id() + ")"))
                                        .setLore(lore);
                        list.add(MenuItem.builder().defaultState(item, e -> {
                                final BankAccount b = module.bankService().primaryBank(player.getUniqueId());
                                if (b == null)
                                        return;
                                final ClickType click = e.getEvent().getClick();
                                if (click.isShiftClick() && click.isLeftClick()) {
                                        final BigDecimal amount = module.service().getAccount(player.getUniqueId())
                                                        .getBalance(c);
                                        if (amount .signum() <= 0) {
                                                module.sendPrefixed(EconomyLang.ERROR_NO_FUNDS_DEPOSIT, player);
                                                return;
                                        }
                                        final EconomyResult<?> res = module.bankService().bankDeposit(
                                                        player.getUniqueId(),
                                                        player.getName(), b, c,
                                                        amount, player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                                        player.hasPermission(EconomyPerms.BYPASS_FEE)
                                                                        || player.hasPermission(
                                                                                        EconomyPerms.BYPASS_TAX));
                                        handleResult(player, b, c, "BANK_DEPOSIT", res);
                                        this.plugin.runTask(() -> this.show(this.plugin, player));
                                        return;
                                }
                                if (click.isShiftClick() && click.isRightClick()) {
                                        final BigDecimal amount = b.getBalance(c);
                                        if (amount .signum() <= 0) {
                                                module.sendPrefixed(EconomyLang.ERROR_NO_FUNDS_WITHDRAW, player);
                                                return;
                                        }
                                        final EconomyResult<?> res = module.bankService().bankWithdraw(
                                                        player.getUniqueId(),
                                                        player.getName(), b, c,
                                                        amount, player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                                        player.hasPermission(EconomyPerms.BYPASS_FEE)
                                                                        || player.hasPermission(
                                                                                        EconomyPerms.BYPASS_TAX));
                                        handleResult(player, b, c, "BANK_WITHDRAW", res);
                                        this.plugin.runTask(() -> this.show(this.plugin, player));
                                        return;
                                }
                                if (click.isRightClick()) {
                                        module.openBankAmountDialog(player, b, c, "withdraw", (p, amount) -> {
                                                final EconomyResult<?> res = module.bankService().bankWithdraw(
                                                                p.getUniqueId(),
                                                                p.getName(), b, c,
                                                                amount, p.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                                                p.hasPermission(EconomyPerms.BYPASS_FEE) || p
                                                                                .hasPermission(EconomyPerms.BYPASS_TAX));
                                                handleResult(p, b, c, "BANK_WITHDRAW", res);
                                                this.plugin.runTask(() -> this.show(this.plugin, player));
                                        });
                                        return;
                                }
                                module.openBankAmountDialog(player, b, c, "deposit", (p, amount) -> {
                                        final EconomyResult<?> res = module.bankService().bankDeposit(p.getUniqueId(),
                                                        p.getName(), b, c,
                                                        amount,
                                                        p.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                                        p.hasPermission(EconomyPerms.BYPASS_FEE)
                                                                        || p.hasPermission(EconomyPerms.BYPASS_TAX));
                                        handleResult(p, b, c, "BANK_DEPOSIT", res);
                                        this.plugin.runTask(() -> this.show(this.plugin, player));
                                });
                        }).slots(slot++).build());
                }

                this.addSettingItem(list, player, bank, 36, "interest_percent", "Interest Percent",
                                bank.interestPercent(),
                                bank.interestPercent(),
                                module.settings().bankInterestPercent(), Material.SUNFLOWER);
                this.addSettingItem(list, player, bank, 37, "interest_cap", "Interest Cap",
                                bank.interestCap(), bank.interestCap(),
                                module.settings().bankInterestCap(), Material.GOLD_NUGGET);
                this.addSettingItem(list, player, bank, 38, "upkeep_percent", "Upkeep Percent",
                                bank.upkeepPercent(),
                                bank.upkeepPercent(),
                                module.settings().bankUpkeepPercent(), Material.HOPPER);
                this.addSettingItem(list, player, bank, 39, "upkeep_cap", "Upkeep Cap",
                                bank.upkeepCap(), bank.upkeepCap(),
                                module.settings().bankUpkeepCap(), Material.HOPPER_MINECART);
                this.addSettingItem(list, player, bank, 40, "audit_cap", "Audit Cap",
                                BigDecimal.valueOf(bank.auditCap()), BigDecimal.valueOf(bank.auditCap()),
                                BigDecimal.valueOf(module.settings().bankAuditCap()), Material.WRITABLE_BOOK);
                this.addAuditToggleItem(list, player, bank, 41);
                this.addSettingItem(list, player, bank, 42, "salary_owner", "Salary Owner",
                                bank.salaryAmount(Role.OWNER),
                                module.bankService().effectiveSalaryAmount(bank, BankPerm.Role.OWNER),
                                module.settings().salaryRoleAmount(BankPerm.Role.OWNER), Material.EMERALD);
                this.addSettingItem(list, player, bank, 43, "salary_manager", "Salary Manager",
                                bank.salaryAmount(Role.MANAGER),
                                module.bankService().effectiveSalaryAmount(bank, BankPerm.Role.MANAGER),
                                module.settings().salaryRoleAmount(BankPerm.Role.MANAGER), Material.GOLD_INGOT);
                this.addSettingItem(list, player, bank, 44, "salary_member", "Salary Member",
                                bank.salaryAmount(Role.MEMBER),
                                module.bankService().effectiveSalaryAmount(bank, BankPerm.Role.MEMBER),
                                module.settings().salaryRoleAmount(BankPerm.Role.MEMBER), Material.IRON_INGOT);

                final int pending = bank.pendingWithdrawalRequests().size();
                list.add(MenuItem.builder()
                                .defaultState(NightItem.fromType(Material.WRITABLE_BOOK)
                                                .setDisplayName(ORANGE.wrap("Pending Requests"))
                                                .setLore(List.of(
                                                                GRAY.wrap("Pending: ")
                                                                                + WHITE.wrap(String.valueOf(pending)),
                                                                "",
                                                                YELLOW.wrap("Click to view in chat"))),
                                                e -> {
                                                        final BankAccount b = module.bankService()
                                                                        .primaryBank(player.getUniqueId());
                                                        if (b == null)
                                                                return;
                                                        final List<BankWithdrawalRequest> reqs = b
                                                                        .pendingWithdrawalRequests();
                                                        module.sendPrefixed(EconomyLang.BANK_REQUESTS_HEADER, player,
                                                                        m -> m
                                                                                        .with("%bank%", b::name)
                                                                                        .with("%count%", () -> String
                                                                                                        .valueOf(reqs.size())));
                                                        for (final BankWithdrawalRequest r : reqs) {
                                                                module.sendPrefixed(EconomyLang.BANK_REQUESTS_ENTRY,
                                                                                player, m -> m
                                                                                                .with("%request_id%",
                                                                                                                r::id)
                                                                                                .with("%account%",
                                                                                                                () -> r.account()
                                                                                                                                .name())
                                                                                                .with("%amount%",
                                                                                                                () -> r.currency()
                                                                                                                                .format(r.gross()))
                                                                                                .with("%currency%",
                                                                                                                () -> r.currency()
                                                                                                                                .name()));
                                                        }
                                                        if (reqs.isEmpty())
                                                                module.sendPrefixed(EconomyLang.BANK_REQUESTS_EMPTY,
                                                                                player);
                                                })
                                .slots(45).build());

                list.add(MenuItem.builder()
                                .defaultState(NightItem.fromType(Material.PLAYER_HEAD)
                                                .setDisplayName(YELLOW.wrap("Members"))
                                                .setLore(List.of(
                                                                GRAY.wrap("Members: ") + WHITE.wrap(
                                                                                String.valueOf(bank.members().size())),
                                                                "", YELLOW.wrap("Click to view in chat"))),
                                                e -> {
                                                        final BankAccount b = module.bankService()
                                                                        .primaryBank(player.getUniqueId());
                                                        if (b == null)
                                                                return;
                                                        module.sendPrefixed(EconomyLang.BANK_MEMBERS_HEADER, player,
                                                                        m -> m.with("%bank%", b::name));
                                                        b.members().forEach((uid, member) -> module
                                                                        .sendPrefixed(EconomyLang.BANK_MEMBER_SIMPLE_ENTRY,
                                                                                        player, m -> m
                                                                                                        .with("%member%",
                                                                                                                        () -> Utils.nameOf(
                                                                                                                                        uid))
                                                                                                        .with("%role%", () -> member
                                                                                                                        .role()
                                                                                                                        .displayName())));
                                                })
                                .slots(46).build());

                list.add(MenuItem.builder()
                                .defaultState(NightItem.fromType(Material.COMPARATOR)
                                                .setDisplayName(LIGHT_PURPLE.wrap("Settings / Info"))
                                                .setLore(List.of(
                                                                GRAY.wrap("Approval: ") + WHITE.wrap(
                                                                                formatLimit(bank.approvalThreshold())),
                                                                GRAY.wrap("Withdraw limit: ") + WHITE.wrap(
                                                                                formatLimit(bank.dailyWithdrawLimit())),
                                                                GRAY.wrap("Deposit limit: ") + WHITE.wrap(
                                                                                formatLimit(bank.dailyDepositLimit())),
                                                                "",
                                                                YELLOW.wrap("Use /bank settings, /bank approval, /bank limits"))),
                                                e -> {
                                                        module.sendPrefixed(EconomyLang.BANK_SETTINGS_USAGE, player);
                                                })
                                .slots(47).build());

                list.add(MenuItem.builder()
                                .defaultState(NightItem.fromType(Material.BOOK).setDisplayName(GREEN.wrap("Bank List"))
                                                .setLore(List.of(
                                                                GRAY.wrap("Your banks: ")
                                                                                + WHITE.wrap(String
                                                                                                .valueOf(module.bankService()
                                                                                                                .banksOf(player.getUniqueId())
                                                                                                                .size())),
                                                                "", YELLOW.wrap("Click to list banks"))),
                                                e -> {
                                                        module.openBankList(player, player.getUniqueId());
                                                })
                                .slots(48).build());

                list.add(
                                MenuItem.builder()
                                                .defaultState(NightItem.fromType(Material.BARRIER)
                                                                .setDisplayName(GRAY.wrap(Boolean.TRUE.equals(this.returnToWalletByViewer.get(player.getUniqueId())) ? "Back" : "Close")),
                                                                e -> {
                                                                        if (Boolean.TRUE.equals(this.returnToWalletByViewer.remove(player.getUniqueId()))) {
                                                                                this.plugin.runTask(() -> this.module.openWallet(player));
                                                                                e.getViewer().closeMenu();
                                                                                return;
                                                                        }
                                                                        e.getViewer().closeMenu();
                                                                })
                                                .slots(49).build());
        }

        private void addSettingItem(final List<MenuItem> list, final Player player, final BankAccount bank,
                        final int slot,
                        final String field, final String label, final BigDecimal override, final BigDecimal effective,
                        final BigDecimal global, final Material material) {
                final boolean admin = player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN);
                final List<String> lore = new ArrayList<>();
                lore.add(GRAY.wrap("Override: ") + WHITE.wrap(override .signum() < 0 ? "inherit" : String.valueOf(override)));
                lore.add(GRAY.wrap("Effective: ") + WHITE.wrap(formatSettingValue(field, effective)));
                lore.add(GRAY.wrap("Global: ") + WHITE.wrap(formatSettingValue(field, global)));
                lore.add("");
                lore.add(admin ? YELLOW.wrap("Click to edit") : SOFT_RED.wrap("Admin only"));
                list.add(MenuItem.builder()
                                .defaultState(NightItem.fromType(material).setDisplayName(AQUA.wrap(label))
                                                .setLore(lore), e -> {
                                                        if (!admin) {
                                                                module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION,
                                                                                player);
                                                                return;
                                                        }
                                                        module.openBankSettingDialog(player, bank, field, label,
                                                                        override, (p, value) -> {
                                                                                module.bankService().applyBankSetting(
                                                                                                bank, field, value);
                                                                                bank.addAudit(p.getName() + " set "
                                                                                                + field + "=" + value);
                                                                                module.dataManager().saveBank(bank);
                                                                                module.sendPrefixed(
                                                                                                EconomyLang.ADMIN_BANK_SETTING_SET,
                                                                                                p, b -> b
                                                                                                                .with("%bank%", bank::name)
                                                                                                                .with("%field%", () -> field)
                                                                                                                .with("%value%", () -> String
                                                                                                                                .valueOf(value)));
                                                                                this.plugin.runTask(() -> this
                                                                                                .show(this.plugin, p));
                                                                        });
                                                })
                                .slots(slot).build());
        }

        private void addAuditToggleItem(final List<MenuItem> list, final Player player, final BankAccount bank,
                        final int slot) {
                final boolean admin = player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN);
                final List<String> lore = new ArrayList<>();
                lore.add(GRAY.wrap("Enabled: ") + WHITE.wrap(String.valueOf(bank.isAuditEnabled())));
                lore.add(GRAY.wrap("Entries: ") + WHITE.wrap(String.valueOf(bank.auditLog().size())));
                lore.add("");
                lore.add(admin ? YELLOW.wrap("Click to toggle") : SOFT_RED.wrap("Admin only"));
                list.add(MenuItem.builder()
                                .defaultState(NightItem.fromType(Material.BOOK)
                                                .setDisplayName(AQUA.wrap("Audit Enabled"))
                                                .setLore(lore), e -> {
                                                        if (!admin) {
                                                                module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION,
                                                                                player);
                                                                return;
                                                        }
                                                        if (bank.isAuditEnabled()) {
                                                                bank.addAudit(player.getName()
                                                                                + " disabled bank audit");
                                                                bank.setAuditEnabled(false);
                                                        } else {
                                                                bank.setAuditEnabled(true);
                                                                bank.addAudit(player.getName() + " enabled bank audit");
                                                        }
                                                        module.dataManager().saveBank(bank);
                                                        this.plugin.runTask(() -> this.show(this.plugin, player));
                                                })
                                .slots(slot).build());
        }

        private String formatSettingValue(final String field, final BigDecimal value) {
                if (value .signum() < 0) {
                        return field.endsWith("_cap") ? "unlimited" : "inherit";
                }
                return String.valueOf(value);
        }

        private void handleResult(final Player player, final BankAccount bank, final Currency currency, final String op,
                        final EconomyResult res) {
                if (res.confirmation != null) {
                        module.confirmationService().openConfirm(player, res.confirmation);
                        return;
                }
                if (res.isPendingApproval()) {
                        module.sendPrefixed(EconomyLang.BANK_APPROVAL_PENDING, player, b -> b
                                        .with("%request_id%", () -> res.requestId == null ? "?" : res.requestId)
                                        .with("%gross%", () -> currency.format(res.gross))
                                        .with("%currency_name%", currency::name)
                                        .with("%bank%", bank::name));
                        return;
                }
                if (!res.success) {
                        if (res.messageKey != null) {
                                module.sendPrefixed(res.messageKey, player);
                        } else {
                                module.sendPrefixed(EconomyLang.ERROR_BANK_OPERATION_FAILED, player);
                        }
                        return;
                }
                module.sendPrefixed(EconomyLang.BANK_OPERATION_OK, player, b -> b
                                .with("%operation%", () -> op)
                                .with("%net%", () -> currency.format(res.net))
                                .with("%fee%", () -> currency.format(res.fee)));
        }

        private String formatLimit(final BigDecimal value) {
                return value .signum() < 0 ? "unlimited" : String.valueOf(value);
        }

        @Override
        public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
        }

        @Override
        public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
        }
}
