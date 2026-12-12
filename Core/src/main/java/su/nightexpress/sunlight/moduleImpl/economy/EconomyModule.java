package su.nightexpress.sunlight.moduleImpl.economy;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.util.NumberUtil;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.exception.ModuleLoadException;
import su.nightexpress.sunlight.hook.placeholder.PlaceholderRegistry;
import su.nightexpress.sunlight.module.Module;
import su.nightexpress.sunlight.module.ModuleDefinition;
import su.nightexpress.sunlight.moduleImpl.economy.command.AdminCommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.command.BankCommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomySettings;
import su.nightexpress.sunlight.moduleImpl.economy.data.EconomyDataManager;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.BankAmountDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.ExchangeAmountDialog;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.integration.vault.EconomyVaultHook;
import su.nightexpress.sunlight.moduleImpl.economy.listener.EconomyListener;
import su.nightexpress.sunlight.moduleImpl.economy.menu.BankListMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.BankMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.ExchangeMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.HistoryMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.WalletMenu;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
import su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService;
import su.nightexpress.sunlight.moduleImpl.economy.service.TransactionLogger;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationPending;
import su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService.History;
import su.nightexpress.sunlight.utils.Utils;

import java.util.Locale;
import java.util.UUID;

public class EconomyModule extends Module {

    private final EconomySettings settings;
    private EconomyDataManager dataManager;
    private EconomyService service;
    private HistoryService historyService;
    private TransactionLogger transactionLogger;
    private EconomyVaultHook vaultHook;

    private WalletMenu walletMenu;
    private BankMenu bankMenu;
    private BankListMenu bankListMenu;
    private HistoryMenu historyMenu;
    private ExchangeMenu exchangeMenu;

    public EconomyModule(final ModuleDefinition<?> definition, final SunLightPlugin plugin) {
        super(definition, plugin);
        this.settings = new EconomySettings();
    }

    @Override
    protected void loadModule(final FileConfig config) throws ModuleLoadException {
        this.settings.load(config);
        this.plugin.injectLang(EconomyLang.class);

        this.dataManager = new EconomyDataManager(this.plugin.dataHandler());
        this.dataManager.init("sunlight_eco");
        this.dataManager.setHistoryRetention(this.settings.getHistoryRetention());

        this.service = new EconomyService(this);
        this.historyService = new HistoryService(this, settings.getHistoryPageSize());

        this.transactionLogger = new TransactionLogger(path.resolve(this.settings.getLogFileName()));
        if (this.settings.isTreasuryEnabled()) {
            this.service.getOrCreateTreasury();
        }
        this.service.rebuildBaltop();

        this.walletMenu = new WalletMenu(this.plugin, this);
        this.bankMenu = new BankMenu(this.plugin, this);
        this.bankListMenu = new BankListMenu(this.plugin, this);
        this.historyMenu = new HistoryMenu(this.plugin, this);
        this.exchangeMenu = new ExchangeMenu(this.plugin, this);

        this.dialogRegistry.register(EconomyConfirmDialog.CONFIRM, () -> new EconomyConfirmDialog(this));
        this.dialogRegistry.register(BankAmountDialog.KEY, () -> new BankAmountDialog(this));
        this.dialogRegistry.register(ExchangeAmountDialog.KEY, () -> new ExchangeAmountDialog(this));

        this.commandRegistry.addProvider(new EconomyCommandProvider(this));
        this.commandRegistry.addProvider(new AdminCommandProvider(this));
        this.commandRegistry.addProvider(new BankCommandProvider(this));
        this.addListener(new EconomyListener(this.plugin, this));

        this.addAsyncTask(() -> this.service.saveDirty(), Math.max(30, this.settings.getDataSaveInterval()));
        this.addAsyncTask(() -> this.service.rebuildBaltop(), Math.max(60, this.settings.getBaltopRefreshInterval()));

        if (this.settings.getBankInterestPercent() > 0D) {
            this.addAsyncTask(() -> this.plugin.runTask(this.service::processBankInterest),
                    Math.max(300, this.settings.getBankInterestInterval()));
        }
        if (this.settings.getBankUpkeepPercent() > 0D) {
            this.addAsyncTask(() -> this.plugin.runTask(this.service::processBankUpkeep),
                    Math.max(300, this.settings.getBankUpkeepInterval()));
        }
        if (this.settings.isSalaryEnabled()) {
            this.addAsyncTask(() -> this.plugin.runTask(this.service::processSalaries),
                    Math.max(300, this.settings.getSalaryInterval()));
        }

        this.vaultHook = new EconomyVaultHook(this);
        this.vaultHook.hook();
    }

    @Override
    protected void unloadModule() {
        if (this.vaultHook != null) {
            this.vaultHook.unhook();
            this.vaultHook = null;
        }
        if (this.service != null) {
            this.service.saveAll();
        }
        if (this.dataManager != null) {
            this.dataManager.shutdown();
        }
    }

    @Override
    public void registerPlaceholders(final PlaceholderRegistry registry) {
        EconomyPlaceholders.registerPlaceholders(this, registry);
    }

    public EconomySettings settings() {
        return settings;
    }

    public EconomyService service() {
        return service;
    }

    public HistoryService historyService() {
        return historyService;
    }

    public EconomyDataManager dataManager() {
        return dataManager;
    }

    public TransactionLogger transactionLogger() {
        return transactionLogger;
    }

    public void reloadEconomy() {
        this.settings.load(this.getConfig());
        this.dataManager.loadCurrencies();
        this.dataManager.setHistoryRetention(this.settings.getHistoryRetention());
        this.service.rebuildBaltop();
    }

    public void openWallet(final Player player) {
        if (this.walletMenu != null && this.walletMenu.open(player))
            return;
        player.sendMessage("§6§lWallet");
        final EconomyAccount acc = service.getAccount(player.getUniqueId());
        if (acc.isFrozen())
            player.sendMessage("§cYour account is frozen.");
        for (final Currency currency : dataManager.getCurrencies().values()) {
            if (!currency.isUsable())
                continue;
            final double bal = acc.getBalance(currency.id());
            player.sendMessage(" §e" + currency.name() + ": §a" + currency.format(bal));
        }
    }

    public void openBank(final Player player) {
        BankAccount bank = primaryBank(player);
        if (bank == null) {
            if (ownedBankCount(player.getUniqueId()) >= settings.getMaxBanksPerPlayer()) {
                player.sendMessage("§cYou cannot create more banks.");
                return;
            }
            bank = createBank(player, player.getName() + "'s Bank", BankAccount.Type.PERSONAL);
            if (bank == null) {
                player.sendMessage("§cYou cannot create more banks.");
                return;
            }
            player.sendMessage("§aCreated personal bank: §f" + bank.name());
        }
        openBank(player, bank);
    }

    public void openBank(final Player player, final BankAccount bank) {
        if (bank == null) {
            openBank(player);
            return;
        }
        selectBank(player, bank);
        if (this.bankMenu != null && this.bankMenu.open(player, bank))
            return;
        player.sendMessage("§6§l" + bank.name() + " §7(" + bank.id() + ", " + bank.type() + ")");
        for (final Currency currency : dataManager.getCurrencies().values()) {
            if (!currency.isUsable())
                continue;
            player.sendMessage(
                    " §e" + currency.name() + ": §a" + currency.format(bank.getBalance(currency.id())));
        }
    }

    public void openBankList(final Player viewer, final UUID targetId) {
        if (this.bankListMenu != null && this.bankListMenu.open(viewer, targetId))
            return;
        final java.util.List<BankAccount> banks = banksOf(targetId);
        viewer.sendMessage("§6§lBanks of §f" + Utils.nameOf(targetId) + " §7(" + banks.size() + ")");
        for (final BankAccount bank : banks) {
            viewer.sendMessage(" §e" + bank.id() + " §7- §f" + bank.name() + " §8("
                    + bank.typeName() + ", frozen=" + bank.isFrozen() + ")");
        }
        if (banks.isEmpty())
            viewer.sendMessage("§7No banks.");
    }

    public void openHistory(final CommandSender sender, final UUID targetId, final int page) {
        openHistory(sender, targetId, page, null, null, null, null);
    }

    public void openHistory(final CommandSender sender, final UUID targetId, final int page, final String currency,
            final UUID payer, final UUID receiver, final String bank) {
        if (sender instanceof final Player player && this.historyMenu != null
                && this.historyMenu.open(player, targetId, page, currency, payer, receiver, bank)) {
            return;
        }
        final History history = historyService.history(targetId, currency, payer, receiver, bank);
        sender.sendMessage("§6§lTransactions §7- §f" + Utils.nameOf(targetId) + " §7(page " + page + "/"
                + history.pageCount() + ", " + history.recordCount() + " total)");
        if (!history.hasRecords()) {
            sender.sendMessage("§7No transactions found.");
            return;
        }
        for (final TransactionRecord record : history.records()) {
            final Currency c = dataManager.getCurrency(record.currencyId());
            final String curName = c == null ? record.currencyId() : c.name();
            final String gross = c == null ? NumberUtil.format(record.gross()) : c.format(record.gross());
            final String net = c == null ? NumberUtil.format(record.net()) : c.format(record.net());

            sender.sendMessage(
                    "§8#" + record.id() + " §7" + record.type() + " §f" + curName + " §7gross §e" + gross + " §7fee §c"
                            + NumberUtil.format(record.fee()) + " §7tax §c" + NumberUtil.format(record.tax())
                            + " §7net §a" + net + " §8"
                            + record.status());
        }

    }

    public void openExchange(final Player player) {
        if (this.exchangeMenu != null)
            this.exchangeMenu.open(player);
    }

    public BankAccount primaryBank(final Player player) {
        if (player == null)
            return null;
        final EconomyAccount acc = service == null ? null : service.getAccount(player.getUniqueId());
        final String selected = acc == null ? null : acc.selectedBankId();
        if (selected != null) {
            final BankAccount bank = dataManager.getBanks().get(selected.toLowerCase(Locale.ROOT));
            if (bank != null && bank.members().containsKey(player.getUniqueId()))
                return bank;
            if (acc != null) {
                acc.setSelectedBankId(null);
                dataManager.saveAccount(acc);
            }
        }
        return dataManager.getBanks().values().stream()
                .filter(b -> b.members().containsKey(player.getUniqueId()))
                .sorted(java.util.Comparator.comparing(BankAccount::id))
                .findFirst().orElse(null);
    }

    public BankAccount resolveBank(final Player player, final String idOrName) {
        if (idOrName == null || idOrName.isBlank())
            return primaryBank(player);
        final BankAccount bank = findBank(idOrName);
        if (bank == null)
            return null;
        if (player.hasPermission(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms.COMMAND_BANK_ADMIN))
            return bank;
        return bank.members().containsKey(player.getUniqueId()) ? bank : null;
    }

    public boolean selectBank(final Player player, final BankAccount bank) {
        if (player == null || bank == null)
            return false;
        if (!bank.members().containsKey(player.getUniqueId()) && !player
                .hasPermission(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms.COMMAND_BANK_ADMIN))
            return false;
        final EconomyAccount acc = service.getAccount(player.getUniqueId());
        acc.setSelectedBankId(bank.id());
        dataManager.saveAccount(acc);
        return true;
    }

    public java.util.List<BankAccount> banksOf(final UUID playerId) {
        return dataManager.getBanks().values().stream()
                .filter(b -> b.members().containsKey(playerId))
                .sorted(java.util.Comparator.comparing(BankAccount::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public BankAccount createBank(final Player owner, final String name, final BankAccount.Type type) {
        if (owner == null || name == null || name.isBlank())
            return null;
        if (ownedBankCount(owner.getUniqueId()) >= settings.getMaxBanksPerPlayer())
            return null;
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "-").replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        if (base.isBlank())
            base = "bank";
        String id = base;
        int i = 2;
        while (dataManager.getBanks().containsKey(id))
            id = base + "-" + i++;
        final BankAccount bank = new BankAccount(id, name.trim(), owner.getUniqueId());
        if (type != null)
            bank.setType(type);
        dataManager.getBanks().put(bank.id(), bank);
        dataManager.saveBank(bank);
        selectBank(owner, bank);
        return bank;
    }

    public boolean disbandBank(final BankAccount bank) {
        if (bank == null)
            return false;
        dataManager.getBanks().remove(bank.id());
        dataManager.deleteBank(bank);
        for (final EconomyAccount acc : dataManager.getAccounts().values()) {
            if (bank.id().equalsIgnoreCase(acc.selectedBankId())) {
                acc.setSelectedBankId(null);
                acc.markDirty();
            }
        }
        return true;
    }

    public BankAccount findBank(final String idOrName) {
        if (idOrName == null)
            return null;
        final BankAccount direct = dataManager.getBanks().get(idOrName.toLowerCase(Locale.ROOT));
        if (direct != null)
            return direct;
        return dataManager.getBanks().values().stream().filter(b -> b.name().equalsIgnoreCase(idOrName)).findFirst()
                .orElse(null);
    }

    public long ownedBankCount(final UUID ownerId) {
        return dataManager.getBanks().values().stream().filter(b -> b.ownerId().equals(ownerId)).count();
    }

    public void openBankAmountDialog(final Player player, final BankAccount bank, final Currency currency,
            final String action, final java.util.function.BiConsumer<Player, Double> onAmount) {
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            player.sendMessage("§eEnter amount in chat is not supported here. Use: §f/bank "
                    + action.toLowerCase(Locale.ROOT) + " <amount> " + currency.id() + " " + bank.id());
            return;
        }
        this.dialogRegistry.show(player, BankAmountDialog.KEY,
                new BankAmountDialog.Data(bank, currency, action, onAmount), null);
    }

    public void openExchangeAmountDialog(final Player player, final Currency from, final Currency to) {
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            player.sendMessage("§eUse: §f/eco exchange " + from.id() + " " + to.id() + " <amount>");
            return;
        }
        this.dialogRegistry.show(player, ExchangeAmountDialog.KEY, new ExchangeAmountDialog.Data(from, to), null);
    }

    public void openConfirmDialog(final Player player, final ConfirmationPending pending) {
        this.dialogRegistry.show(player, EconomyConfirmDialog.CONFIRM, pending, null);
        final Currency c = dataManager.getCurrency(pending.currencyId);
        final String gross = c == null ? NumberUtil.format(pending.gross) : c.format(pending.gross);
        final String net = c == null ? NumberUtil.format(pending.net) : c.format(pending.net);
        player.sendMessage("§eConfirm: §f" + pending.operation + " §7gross §e" + gross + " §7fee §c"
                + NumberUtil.format(pending.fee) + " §7tax §c" + NumberUtil.format(pending.tax) + " §7net §a" + net
                + " §8(/eco confirm)");
    }
}