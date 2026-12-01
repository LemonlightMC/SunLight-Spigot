package su.nightexpress.sunlight.moduleImpl.economy;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.util.NumberUtil;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.api.economy.EconomyProvider;
import su.nightexpress.sunlight.exception.ModuleLoadException;
import su.nightexpress.sunlight.hook.placeholder.PlaceholderRegistry;
import su.nightexpress.sunlight.module.Module;
import su.nightexpress.sunlight.module.ModuleDefinition;
import su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomySettings;
import su.nightexpress.sunlight.moduleImpl.economy.data.EconomyDataManager;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.moduleImpl.economy.menu.BankMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.ExchangeMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.HistoryMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.WalletMenu;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
import su.nightexpress.sunlight.moduleImpl.economy.service.TransactionLogger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public class EconomyModule extends Module implements EconomyProvider {

    private final EconomySettings settings;
    private EconomyDataManager dataManager;
    private EconomyService service;
    private TransactionLogger transactionLogger;

    private WalletMenu walletMenu;
    private BankMenu bankMenu;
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
        this.transactionLogger = new TransactionLogger(path.resolve(this.settings.getLogFileName()));
        if (this.settings.isTreasuryEnabled()) {
            this.service.getOrCreateTreasury();
        }
        this.service.rebuildBaltop();

        this.walletMenu = new WalletMenu(this.plugin, this);
        this.bankMenu = new BankMenu(this.plugin, this);
        this.historyMenu = new HistoryMenu(this.plugin, this);
        this.exchangeMenu = new ExchangeMenu(this.plugin, this);

        this.dialogRegistry.register(EconomyConfirmDialog.CONFIRM, () -> new EconomyConfirmDialog(this));

        this.commandRegistry.addProvider(new EconomyCommandProvider(this));
        this.addListener(new su.nightexpress.sunlight.moduleImpl.economy.listener.EconomyListener(this.plugin, this));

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
    }

    @Override
    protected void unloadModule() {
        if (this.service != null) {
            this.service.saveAll();
        }
    }

    @Override
    public void registerPlaceholders(final PlaceholderRegistry registry) {
        for (final Currency currency : this.dataManager.getCurrencies().values()) {
            final String id = currency.getId();
            registry.register("balance_" + id,
                    (player, payload) -> currency.format(this.service.getAccount(player.getUniqueId()).getBalance(id)));
            registry.register("balance_raw_" + id,
                    (player, payload) -> String.valueOf(this.service.getAccount(player.getUniqueId()).getBalance(id)));
        }
        registry.register("balance", (player, payload) -> {
            final Currency c = this.dataManager.getPrimaryCurrency();
            return c.format(this.service.getAccount(player.getUniqueId()).getBalance(c.getId()));
        });
    }

    public EconomySettings settings() {
        return settings;
    }

    public EconomyService service() {
        return service;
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
            final double bal = acc.getBalance(currency.getId());
            player.sendMessage(" §e" + currency.getName() + ": §a" + currency.format(bal));
        }
    }

    public void openBank(final Player player) {
        BankAccount bank = primaryBank(player);
        if (bank == null) {
            if (ownedBankCount(player.getUniqueId()) >= settings.getMaxBanksPerPlayer()) {
                player.sendMessage("§cYou cannot create more banks.");
                return;
            }
            final String id = "bank-" + player.getUniqueId().toString().substring(0, 8);
            bank = new BankAccount(id, player.getName() + "'s Bank", player.getUniqueId());
            dataManager.getBanks().put(bank.getId(), bank);
            bank.markDirty();
            dataManager.saveBank(bank);
            player.sendMessage("§aCreated personal bank: §f" + bank.getName());
        }
        if (this.bankMenu != null && this.bankMenu.open(player, bank))
            return;
        player.sendMessage("§6§l" + bank.getName() + " §7(" + bank.getId() + ", " + bank.getType() + ")");
        for (final Currency currency : dataManager.getCurrencies().values()) {
            if (!currency.isUsable())
                continue;
            player.sendMessage(
                    " §e" + currency.getName() + ": §a" + currency.format(bank.getBalance(currency.getId())));
        }
    }

    public void openHistory(final CommandSender sender, final UUID targetId, final int page) {
        if (sender instanceof final Player player && this.historyMenu != null
                && this.historyMenu.open(player, targetId, page))
            return;
        final var records = service.historyFor(targetId, page, settings.getHistoryPageSize());
        final int max = service.historyPages(targetId, settings.getHistoryPageSize());
        sender.sendMessage("§6§lTransactions §7- §f" + service.nameOf(targetId) + " §7(page " + page + "/" + max + ")");
        for (final var r : records) {
            final Currency c = dataManager.getCurrency(r.currencyId());
            final String curName = c == null ? r.currencyId() : c.getName();
            final String gross = c == null ? NumberUtil.format(r.gross()) : c.format(r.gross());
            final String net = c == null ? NumberUtil.format(r.net()) : c.format(r.net());
            sender.sendMessage("§8#" + r.id() + " §7" + r.type() + " §f" + curName + " §7gross §e" + gross + " §7fee §c"
                    + NumberUtil.format(r.fee()) + " §7tax §c" + NumberUtil.format(r.tax()) + " §7net §a" + net + " §8"
                    + r.status());
        }
        if (records.isEmpty())
            sender.sendMessage("§7No transactions found.");
    }

    public void openExchange(final Player player) {
        if (this.exchangeMenu != null)
            this.exchangeMenu.open(player);
    }

    public BankAccount primaryBank(final Player player) {
        return dataManager.getBanks().values().stream().filter(b -> b.getMembers().containsKey(player.getUniqueId()))
                .findFirst().orElse(null);
    }

    public BankAccount findBank(final String idOrName) {
        if (idOrName == null)
            return null;
        final BankAccount direct = dataManager.getBanks().get(idOrName.toLowerCase(Locale.ROOT));
        if (direct != null)
            return direct;
        return dataManager.getBanks().values().stream().filter(b -> b.getName().equalsIgnoreCase(idOrName)).findFirst()
                .orElse(null);
    }

    public long ownedBankCount(final UUID ownerId) {
        return dataManager.getBanks().values().stream().filter(b -> b.getOwnerId().equals(ownerId)).count();
    }

    public void openConfirmDialog(final Player player, final ConfirmationService.Pending pending) {
        this.dialogRegistry.show(player, EconomyConfirmDialog.CONFIRM, pending, null);
        final Currency c = dataManager.getCurrency(pending.currencyId);
        final String gross = c == null ? NumberUtil.format(pending.gross) : c.format(pending.gross);
        final String net = c == null ? NumberUtil.format(pending.net) : c.format(pending.net);
        player.sendMessage("§eConfirm: §f" + pending.operation + " §7gross §e" + gross + " §7fee §c"
                + NumberUtil.format(pending.fee) + " §7tax §c" + NumberUtil.format(pending.tax) + " §7net §a" + net
                + " §8(/eco confirm)");
    }

    // EconomyProvider API
    @Override
    public Collection<String> getCurrencyIds() {
        return new ArrayList<>(dataManager.getCurrencies().keySet());
    }

    @Override
    public Optional<String> getPrimaryCurrencyId() {
        return Optional.ofNullable(dataManager.getPrimaryCurrency()).map(Currency::getId);
    }

    @Override
    public double getBalance(final UUID playerId, final String currencyId) {
        final Currency c = service.resolveCurrency(currencyId);
        return c == null ? 0D : service.getAccount(playerId).getBalance(c.getId());
    }

    @Override
    public boolean deposit(final UUID playerId, final String currencyId, final double amount, final String reason) {
        final Currency c = service.resolveCurrency(currencyId);
        if (c == null)
            return false;
        service.depositRaw(playerId, c, amount, TransactionType.OTHER, reason == null ? "api" : reason);
        return true;
    }

    @Override
    public boolean withdraw(final UUID playerId, final String currencyId, final double amount, final String reason) {
        final Currency c = service.resolveCurrency(currencyId);
        if (c == null)
            return false;
        return service.withdrawRaw(playerId, c, amount, TransactionType.OTHER, reason == null ? "api" : reason);
    }

    @Override
    public boolean transfer(final UUID from, final UUID to, final String currencyId, final double amount,
            final String reason) {
        final Currency c = service.resolveCurrency(currencyId);
        if (c == null)
            return false;
        return service.pay(from, to, c, amount, true, true).success;
    }

    @Override
    public String format(final String currencyId, final double amount) {
        final Currency c = service.resolveCurrency(currencyId);
        return c == null ? NumberUtil.format(amount) : c.format(amount);
    }
}