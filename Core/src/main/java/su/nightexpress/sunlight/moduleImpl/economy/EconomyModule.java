package su.nightexpress.sunlight.moduleImpl.economy;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.ui.dialog.wrap.DialogRegistry;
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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomySettings;
import su.nightexpress.sunlight.moduleImpl.economy.data.EconomyDataManager;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.BankAmountDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyBankDepositConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyBankWithdrawConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyExchangeConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyItemWithdrawConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyPayConfirmDialog;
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
import su.nightexpress.sunlight.moduleImpl.economy.service.BankService;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService;
import su.nightexpress.sunlight.utils.Utils;

import java.util.Locale;
import java.util.UUID;

public class EconomyModule extends Module {

    private final EconomySettings settings;
    private EconomyDataManager dataManager;

    private EconomyService service;
    private BankService bankService;
    private HistoryService historyService;
    private TransactionLogger transactionLogger;
    private EconomyVaultHook vaultHook;
    private ConfirmationService confirmationService;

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
        this.settings.validate(this.plugin::warn);
        this.plugin.injectLang(EconomyLang.class);

        this.dataManager = new EconomyDataManager(this);
        this.dataManager.setHistoryRetention(this.settings.historyRetention());

        this.service = new EconomyService(this);
        this.bankService = new BankService(this);
        this.historyService = new HistoryService(this, settings.historyPageSize());
        this.confirmationService = new ConfirmationService(this);

        this.transactionLogger = new TransactionLogger(path.resolve(this.settings.logFileName()));
        if (this.settings.isTreasuryEnabled()) {
            this.service.getOrCreateTreasury();
        }
        this.service.rebuildBaltop();

        this.walletMenu = new WalletMenu(this.plugin, this);
        this.bankMenu = new BankMenu(this.plugin, this);
        this.bankListMenu = new BankListMenu(this.plugin, this);
        this.historyMenu = new HistoryMenu(this.plugin, this);
        this.exchangeMenu = new ExchangeMenu(this.plugin, this);

        this.dialogRegistry.register(EconomyPayConfirmDialog.KEY, () -> new EconomyPayConfirmDialog(this));
        this.dialogRegistry.register(EconomyBankDepositConfirmDialog.KEY,
                () -> new EconomyBankDepositConfirmDialog(this));
        this.dialogRegistry.register(EconomyBankWithdrawConfirmDialog.KEY,
                () -> new EconomyBankWithdrawConfirmDialog(this));
        this.dialogRegistry.register(EconomyExchangeConfirmDialog.KEY, () -> new EconomyExchangeConfirmDialog(this));
        this.dialogRegistry.register(EconomyItemWithdrawConfirmDialog.KEY,
                () -> new EconomyItemWithdrawConfirmDialog(this));
        this.dialogRegistry.register(BankAmountDialog.KEY, () -> new BankAmountDialog());
        this.dialogRegistry.register(ExchangeAmountDialog.KEY, () -> new ExchangeAmountDialog(this));

        this.commandRegistry.addProvider(new EconomyCommandProvider(this));
        this.commandRegistry.addProvider(new AdminCommandProvider(this));
        this.commandRegistry.addProvider(new BankCommandProvider(this));
        this.addListener(new EconomyListener(this.plugin, this));

        this.addAsyncTask(() -> this.service.saveDirty(), Math.max(30, this.settings.dataSaveInterval()));
        this.addAsyncTask(() -> this.service.rebuildBaltop(), Math.max(60, this.settings.baltopRefreshInterval()));

        if (this.settings.bankInterestPercent() > 0D) {
            this.addAsyncTask(() -> this.plugin.runTask(this.bankService::processBankInterest),
                    Math.max(300, this.settings.bankInterestInterval()));
        }
        if (this.settings.bankUpkeepPercent() > 0D) {
            this.addAsyncTask(() -> this.plugin.runTask(this.bankService::processBankUpkeep),
                    Math.max(300, this.settings.bankUpkeepInterval()));
        }
        if (this.settings.isSalaryEnabled()) {
            this.addAsyncTask(() -> this.plugin.runTask(this.service::processSalaries),
                    Math.max(300, this.settings.salaryInterval()));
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

    public DialogRegistry dialogRegistry() {
        return dialogRegistry;
    }

    public EconomyService service() {
        return service;
    }

    public BankService bankService() {
        return bankService;
    }

    public HistoryService historyService() {
        return historyService;
    }

    public ConfirmationService confirmationService() {
        return confirmationService;
    }

    public EconomyDataManager dataManager() {
        return dataManager;
    }

    public TransactionLogger transactionLogger() {
        return transactionLogger;
    }

    public void reloadEconomy() {
        this.settings.load(this.getConfig());
        this.settings.validate(this.plugin::warn);
        this.dataManager.loadCurrencies();
        this.dataManager.setHistoryRetention(this.settings.historyRetention());
        this.historyService = new HistoryService(this, this.settings.historyPageSize());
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
        BankAccount bank = bankService.primaryBank(player.getUniqueId());
        if (bank == null) {
            if (bankService.ownedBankCount(player.getUniqueId()) >= settings.maxBanksPerPlayer()) {
                player.sendMessage("§cYou cannot create more banks.");
                return;
            }
            bank = bankService.createBank(player
                    .getUniqueId(), player.getName() + "'s Bank", BankAccount.Type.PERSONAL);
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
        bankService.selectBank(player, bank);
        if (this.bankMenu.open(player, bank)) {
            return;
        }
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
        final java.util.List<BankAccount> banks = bankService.banksOf(targetId);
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

        final HistoryService.HistoryPage history = historyService.getPage(targetId, page, currency, payer, receiver,
                bank);
        sender.sendMessage("§6§lTransactions §7- §f" + Utils.nameOf(targetId) + " §7(page " + history.page() + "/"
                + history.pages() + ", " + history.total() + " total)");
        if (history.isEmpty()) {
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

}