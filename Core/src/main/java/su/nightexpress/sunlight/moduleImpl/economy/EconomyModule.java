package su.nightexpress.sunlight.moduleImpl.economy;

import java.math.BigDecimal;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.ui.dialog.wrap.DialogRegistry;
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
import su.nightexpress.sunlight.moduleImpl.economy.dialog.CurrencyItemTextDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.CurrencyValueDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.BankSettingDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyBankDepositConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyBankWithdrawConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyExchangeConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyItemWithdrawConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyPayConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.ExchangeAmountDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.PayAmountDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.ItemWithdrawAmountDialog;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.integration.vault.EconomyVaultHook;
import su.nightexpress.sunlight.moduleImpl.economy.listener.EconomyListener;
import su.nightexpress.sunlight.moduleImpl.economy.menu.BankListMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.CurrencyItemMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.CurrencyListMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.CurrencySettingsMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.BankMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.ExchangeMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.HistoryMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.WalletMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.WalletPayPlayerMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.WalletWithdrawMenu;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
import su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService;
import su.nightexpress.sunlight.moduleImpl.economy.service.TransactionLogger;
import su.nightexpress.sunlight.moduleImpl.economy.service.BankService;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService;
import su.nightexpress.sunlight.moduleImpl.economy.service.SalaryService;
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
    private SalaryService salaryService;

    private WalletMenu walletMenu;
    private BankMenu bankMenu;
    private BankListMenu bankListMenu;
    private HistoryMenu historyMenu;
    private ExchangeMenu exchangeMenu;
    private WalletPayPlayerMenu walletPayPlayerMenu;
    private WalletWithdrawMenu walletWithdrawMenu;
    private CurrencyListMenu currencyListMenu;
    private CurrencyItemMenu currencyItemMenu;
    private CurrencySettingsMenu currencySettingsMenu;

    public EconomyModule(final ModuleDefinition<?> definition, final SunLightPlugin plugin) {
        super(definition, plugin);
        this.settings = new EconomySettings();
    }

    @Override
    protected void loadModule(final FileConfig config) throws ModuleLoadException {
        this.settings.load(config);
        this.settings.validate(this.plugin::warn);
        this.plugin.injectLang(EconomyLang.class);

        this.dataManager = new EconomyDataManager(this, this.plugin.dataHandler());

        this.service = new EconomyService(this);
        this.bankService = new BankService(this);
        this.historyService = new HistoryService(this, this.settings.historyPageSize());
        this.confirmationService = new ConfirmationService(this);
        this.salaryService = new SalaryService(this);

        this.transactionLogger = new TransactionLogger(this);
        this.transactionLogger.reload(path);
        if (this.settings.isTreasuryEnabled()) {
            this.service.getOrCreateTreasury();
        }
        this.service.rebuildBaltop();

        this.createMenus();
        this.registerDialogs();

        this.commandRegistry.addProvider(new EconomyCommandProvider(this));
        this.commandRegistry.addProvider(new AdminCommandProvider(this));
        this.commandRegistry.addProvider(new BankCommandProvider(this));
        this.addListener(new EconomyListener(this.plugin, this));

        this.addAsyncTask(() -> this.service.saveDirty(), Math.max(30, this.settings.dataSaveInterval()));
        this.addAsyncTask(() -> this.service.rebuildBaltop(), Math.max(60, this.settings.baltopRefreshInterval()));

        this.addAsyncTask(this.bankService::processBankInterest,
                Math.max(300, this.settings.bankInterestInterval()));
        this.addAsyncTask(this.bankService::processBankUpkeep,
                Math.max(300, this.settings.bankUpkeepInterval()));
        // Salary touches Bukkit online-player/permission/AFK APIs; keep it on main
        // thread.
        this.addAsyncTask(() -> this.plugin.runTask(this.salaryService::processScheduled),
                Math.max(60, this.settings.salaryInterval()));

        this.vaultHook = new EconomyVaultHook(this);
        this.vaultHook.hook();
    }

    @Override
    protected void unloadModule() {
        if (this.vaultHook != null) {
            this.vaultHook.unhook();
            this.vaultHook = null;
        }
        if (this.transactionLogger != null) {
            this.transactionLogger.shutdown();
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

    public SalaryService salaryService() {
        return salaryService;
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
        this.historyService.reload(this.settings.historyPageSize());
        this.transactionLogger.reload(this.path);
        if (this.salaryService != null) {
            this.salaryService.reload();
        }
        if (this.settings.isTreasuryEnabled()) {
            this.service.getOrCreateTreasury();
        }
        this.service.rebuildBaltop();
        this.createMenus();
        this.registerDialogs();
        if (this.vaultHook != null) {
            this.vaultHook.unhook();
            this.vaultHook.hook();
        }
    }

    private void createMenus() {
        this.walletMenu = new WalletMenu(this.plugin, this);
        this.bankMenu = new BankMenu(this.plugin, this);
        this.bankListMenu = new BankListMenu(this.plugin, this);
        this.historyMenu = new HistoryMenu(this.plugin, this);
        this.exchangeMenu = new ExchangeMenu(this.plugin, this);
        this.currencyListMenu = new CurrencyListMenu(this.plugin, this);
        this.currencyItemMenu = new CurrencyItemMenu(this.plugin, this);
        this.currencySettingsMenu = new CurrencySettingsMenu(this.plugin, this);
        this.walletPayPlayerMenu = new WalletPayPlayerMenu(this.plugin, this);
        this.walletWithdrawMenu = new WalletWithdrawMenu(this.plugin, this);
    }

    private void registerDialogs() {
        this.dialogRegistry.register(EconomyPayConfirmDialog.KEY, () -> new EconomyPayConfirmDialog(this));
        this.dialogRegistry.register(EconomyBankDepositConfirmDialog.KEY,
                () -> new EconomyBankDepositConfirmDialog(this));
        this.dialogRegistry.register(EconomyBankWithdrawConfirmDialog.KEY,
                () -> new EconomyBankWithdrawConfirmDialog(this));
        this.dialogRegistry.register(EconomyExchangeConfirmDialog.KEY, () -> new EconomyExchangeConfirmDialog(this));
        this.dialogRegistry.register(EconomyItemWithdrawConfirmDialog.KEY,
                () -> new EconomyItemWithdrawConfirmDialog(this));
        this.dialogRegistry.register(BankAmountDialog.KEY, () -> new BankAmountDialog());
        this.dialogRegistry.register(BankSettingDialog.KEY, () -> new BankSettingDialog());
        this.dialogRegistry.register(ExchangeAmountDialog.KEY, () -> new ExchangeAmountDialog(this));
        this.dialogRegistry.register(PayAmountDialog.KEY, () -> new PayAmountDialog(this));
        this.dialogRegistry.register(ItemWithdrawAmountDialog.KEY, () -> new ItemWithdrawAmountDialog(this));
        this.dialogRegistry.register(CurrencyItemTextDialog.KEY, () -> new CurrencyItemTextDialog());
        this.dialogRegistry.register(CurrencyValueDialog.KEY, () -> new CurrencyValueDialog());
    }

    public void openWallet(final Player player) {
        if (this.walletMenu != null && this.walletMenu.open(player))
            return;
        this.sendPrefixed(EconomyLang.WALLET_HEADER, player);
        final PlayerAccount acc = service.getAccount(player.getUniqueId());
        if (acc.isFrozen())
            this.sendPrefixed(EconomyLang.ERROR_FROZEN, player);
        for (final Currency currency : dataManager.getCurrencies().values()) {
            if (!currency.isUsable())
                continue;
            final BigDecimal bal = acc.getBalance(currency);
            this.sendPrefixed(EconomyLang.WALLET_ENTRY, player, b -> b
                    .with("%currency%", currency::name)
                    .with("%balance%", () -> currency.format(bal)));
        }
    }

    public BankAccount openBank(final Player player) {
        return this.openBank(player, false);
    }

    public BankAccount openBank(final Player player, final boolean returnToWallet) {
        BankAccount bank = bankService.primaryBank(player.getUniqueId());
        if (bank == null) {
            if (bankService.ownedBankCount(player.getUniqueId()) >= settings.maxBanksPerPlayer()) {
                this.sendPrefixed(EconomyLang.ERROR_BANK_LIMIT, player);
                return null;
            }
            bank = bankService.createBank(player.getName() + "'s Bank", player
                    .getUniqueId(), player.getName(), BankAccount.Type.PERSONAL);
            if (bank == null) {
                this.sendPrefixed(EconomyLang.ERROR_BANK_LIMIT, player);
                return null;
            }
            final BankAccount created = bank;
            this.sendPrefixed(EconomyLang.BANK_CREATED, player, b -> b.with("%bank%", created::name));
        }
        return openBank(player, bank, returnToWallet);
    }

    public BankAccount openBank(final Player player, final BankAccount bank) {
        return this.openBank(player, bank, false);
    }

    public BankAccount openBank(final Player player, final BankAccount bank, final boolean returnToWallet) {
        if (bank == null) {
            return openBank(player, returnToWallet);
        }
        bankService.selectBank(player, bank);
        if (this.bankMenu.open(player, bank, returnToWallet)) {
            return bank;
        }
        this.sendPrefixed(EconomyLang.BANK_VIEW_HEADER, player, b -> b
                .with("%bank%", bank::name)
                .with("%bank_id%", () -> String.valueOf(bank.id()))
                .with("%bank_type%", () -> bank.type().displayName()));
        for (final Currency currency : dataManager.getCurrencies().values()) {
            if (!currency.isUsable()) {
                continue;
            }
            this.sendPrefixed(EconomyLang.BANK_VIEW_ENTRY, player, b -> b
                    .with("%currency%", currency::name)
                    .with("%balance%", () -> currency.format(bank.getBalance(currency))));
        }
        return bank;
    }

    public void openBankList(final Player viewer, final UUID targetId) {
        if (this.bankListMenu != null && this.bankListMenu.open(viewer, targetId))
            return;
        final java.util.List<BankAccount> banks = bankService.banksOf(targetId);
        this.sendPrefixed(EconomyLang.BANK_LIST_TARGET_HEADER, viewer, b -> b
                .with("%player%", () -> Utils.nameOf(targetId))
                .with("%count%", () -> String.valueOf(banks.size())));
        for (final BankAccount bank : banks) {
            this.sendPrefixed(EconomyLang.BANK_LIST_ADMIN_ENTRY, viewer, b -> b
                    .with("%bank_id%", () -> String.valueOf(bank.id()))
                    .with("%bank%", bank::name)
                    .with("%bank_type%", () -> bank.type().displayName())
                    .with("%frozen%", () -> String.valueOf(bank.isFrozen())));
        }
        if (banks.isEmpty())
            this.sendPrefixed(EconomyLang.BANK_LIST_EMPTY, viewer);
    }

    public void openHistory(final CommandSender sender, final HistoryService.Filter filter, final int page) {
        this.openHistory(sender, filter, page, false);
    }

    public void openHistory(final CommandSender sender, final HistoryService.Filter filter, final int page, final boolean returnToWallet) {
        if (sender instanceof final Player player && this.historyMenu != null
                && this.historyMenu.open(player, filter, page, returnToWallet)) {
            return;
        }

        final HistoryService.Page history = this.historyService.query(filter, page);
        final UUID owner = filter == null ? null : filter.owner();
        this.sendPrefixed(EconomyLang.HISTORY_HEADER, sender, b -> b
                .with("%player%", () -> owner == null ? "All" : Utils.nameOf(owner))
                .with("%page%", () -> String.valueOf(history.page()))
                .with("%max_page%", () -> String.valueOf(history.pageCount()))
                .with("%total%", () -> String.valueOf(history.recordCount())));

        if (history.isEmpty()) {
            this.sendPrefixed(EconomyLang.HISTORY_EMPTY, sender);
            return;
        }

        final java.time.format.DateTimeFormatter timeFormat = java.time.format.DateTimeFormatter
                .ofPattern("dd.MM HH:mm")
                .withZone(java.time.ZoneId.systemDefault());

        for (final TransactionRecord record : history.records()) {
            final Currency currency = this.dataManager.getCurrency(record.currencyId());
            final String currencyName = currency == null ? record.currencyId() : currency.name();
            final String gross = currency == null ? formatAmount(record.gross()) : currency.format(record.gross());
            final String net = currency == null ? formatAmount(record.net()) : currency.format(record.net());
            final String fee = currency == null ? formatAmount(record.fee()) : currency.format(record.fee());
            final String tax = currency == null ? formatAmount(record.tax()) : currency.format(record.tax());
            final String time = record.timestamp() == null ? "unknown" : timeFormat.format(record.timestamp());
            final String from = record.fromName() == null || record.fromName().isBlank() ? "-" : record.fromName();
            final String to = record.toName() == null || record.toName().isBlank() ? "-" : record.toName();
            final String note = record.note() == null || record.note().isBlank() ? "-" : record.note();

            this.sendPrefixed(EconomyLang.HISTORY_ENTRY, sender, b -> b
                    .with("%time%", () -> time)
                    .with("%type%", () -> record.type() == null ? "OTHER" : record.type().name())
                    .with("%from%", () -> from)
                    .with("%to%", () -> to)
                    .with("%currency%", () -> currencyName)
                    .with("%gross%", () -> gross)
                    .with("%net%", () -> net)
                    .with("%fee%", () -> fee)
                    .with("%tax%", () -> tax)
                    .with("%note%", () -> note)
                    .with("%id%", () -> String.valueOf(record.id())));
        }
    }

    private static String formatAmount(final java.math.BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        final java.math.BigDecimal stripped = amount.stripTrailingZeros();
        if (stripped.scale() < 0) {
            return stripped.setScale(0).toPlainString();
        }
        return stripped.toPlainString();
    }

    public void openExchange(final Player player) {
        this.openExchange(player, null, false);
    }

    public void openExchange(final Player player, final Currency from, final boolean returnToWallet) {
        if (this.exchangeMenu != null)
            this.exchangeMenu.open(player, from, returnToWallet);
    }

    public void openCurrencyListMenu(final Player player) {
        if (this.currencyListMenu != null)
            this.currencyListMenu.open(player);
    }

    public void openCurrencyItemMenu(final Player player, final Currency currency) {
        if (this.currencyItemMenu != null && currency != null)
            this.currencyItemMenu.open(player, currency);
    }

    public void openCurrencySettingsMenu(final Player player, final Currency currency) {
        if (this.currencySettingsMenu != null && currency != null)
            this.currencySettingsMenu.open(player, currency);
    }

    public void openCurrencyItemTextDialog(final Player player, final Currency currency, final String initial,
            final boolean multiline, final java.util.function.BiConsumer<Player, String> onValue) {
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            this.sendPrefixed(EconomyLang.BEDROCK_CURRENCY_ITEM_USAGE, player, b -> b
                    .with("%currency%", currency::id));
            return;
        }
        this.dialogRegistry.show(player, CurrencyItemTextDialog.KEY,
                new CurrencyItemTextDialog.Data(initial, multiline, onValue), null);
    }

    public void openCurrencyValueDialog(final Player player, final String initial,
            final boolean multiline, final java.util.function.BiConsumer<Player, String> onValue) {
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            this.sendPrefixed(EconomyLang.ADMIN_CURRENCY_INVALID_VALUE, player,
                    b -> b.with("%error%", () -> "Dialogs are not available on Bedrock. Use /eco currency commands."));
            return;
        }
        this.dialogRegistry.show(player, CurrencyValueDialog.KEY,
                new CurrencyValueDialog.Data(initial, multiline, onValue), null);
    }

    public void openBankAmountDialog(final Player player, final BankAccount bank, final Currency currency,
            final String action, final java.util.function.BiConsumer<Player, java.math.BigDecimal> onAmount) {
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            this.sendPrefixed(EconomyLang.BEDROCK_BANK_AMOUNT_USAGE, player, b -> b
                    .with("%operation%", () -> action.toLowerCase(Locale.ROOT))
                    .with("%currency%", currency::id)
                    .with("%bank%", () -> String.valueOf(bank.id())));
            return;
        }
        this.dialogRegistry.show(player, BankAmountDialog.KEY,
                new BankAmountDialog.Data(bank, currency, action, onAmount), null);
    }

    public void openBankSettingDialog(final Player player, final BankAccount bank, final String field,
            final String label, final BigDecimal current,
            final java.util.function.BiConsumer<Player, java.math.BigDecimal> onValue) {
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            this.sendPrefixed(EconomyLang.BEDROCK_BANK_SETTING_USAGE, player, b -> b
                    .with("%bank%", () -> String.valueOf(bank.id()))
                    .with("%field%", () -> field.replace('_', ' ')));
            return;
        }
        this.sendPrefixed(EconomyLang.BANK_SETTING_PROMPT, player, b -> b
                .with("%bank%", () -> bank.name())
                .with("%field%", () -> label)
                .with("%current%", () -> current.signum() < 0 ? "inherit" : String.valueOf(current)));
        this.dialogRegistry.show(player, BankSettingDialog.KEY,
                new BankSettingDialog.Data(onValue), null);
    }

    public void openExchangeAmountDialog(final Player player, final Currency from, final Currency to) {
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            this.sendPrefixed(EconomyLang.BEDROCK_EXCHANGE_AMOUNT_USAGE, player, b -> b
                    .with("%from%", from::id)
                    .with("%to%", to::id));
            return;
        }
        this.dialogRegistry.show(player, ExchangeAmountDialog.KEY, new ExchangeAmountDialog.Data(from, to), null);
    }

    public void openPayPlayerMenu(final Player player, final Currency currency) {
        if (currency == null) return;
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            this.sendPrefixed(EconomyLang.WALLET_PAY_HINT, player, b -> b.with("%currency%", currency::id));
            return;
        }
        if (this.walletPayPlayerMenu != null && this.walletPayPlayerMenu.open(player, currency)) {
            return;
        }
        this.sendPrefixed(EconomyLang.WALLET_PAY_HINT, player, b -> b.with("%currency%", currency::id));
    }

    public void openPayAmountDialog(final Player player, final UUID targetId, final String targetName, final Currency currency) {
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            this.sendPrefixed(EconomyLang.WALLET_PAY_HINT, player, b -> b.with("%currency%", currency::id));
            return;
        }
        this.dialogRegistry.show(player, PayAmountDialog.KEY, new PayAmountDialog.Data(targetId, targetName, currency), null);
    }

    public void openItemWithdrawMenu(final Player player, final Currency currency) {
        if (currency == null) return;
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            this.sendPrefixed(EconomyLang.WALLET_ITEMWITHDRAW_HINT, player, b -> b.with("%currency%", currency::id));
            return;
        }
        if (this.walletWithdrawMenu != null && this.walletWithdrawMenu.open(player, currency)) {
            return;
        }
        this.openItemWithdrawAmountDialog(player, currency);
    }

    public void openItemWithdrawAmountDialog(final Player player, final Currency currency) {
        if (su.nightexpress.nightcore.util.Players.isBedrock(player)) {
            this.sendPrefixed(EconomyLang.WALLET_ITEMWITHDRAW_HINT, player, b -> b.with("%currency%", currency::id));
            return;
        }
        this.dialogRegistry.show(player, ItemWithdrawAmountDialog.KEY, new ItemWithdrawAmountDialog.Data(currency), null);
    }

}