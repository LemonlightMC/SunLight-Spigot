package su.nightexpress.sunlight.moduleImpl.economy.integration.vault;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class VaultEconomyProvider implements Economy {

    private final EconomyModule module;

    public VaultEconomyProvider(EconomyModule module) {
        this.module = module;
    }

    private Currency currency() {
        Currency currency = this.module.dataManager().getPrimaryCurrency();
        if (currency == null) {
            currency = this.module.dataManager().getCurrencies().values().stream().findFirst().orElse(null);
        }
        return currency;
    }

    private EconomyAccount account(OfflinePlayer player) {
        UUID id = player.getUniqueId();
        String name = player.getName() != null ? player.getName() : id.toString();
        EconomyAccount account = this.module.dataManager().getOrCreateAccount(id, name);
        if (player.getName() != null && !player.getName().equals(account.getOwnerName())) {
            account.setOwnerName(player.getName());
            account.markDirty();
        }
        return account;
    }

    private static EconomyResponse fail(double amount, double balance, String message) {
        return new EconomyResponse(amount, balance, ResponseType.FAILURE, message);
    }

    private static EconomyResponse ok(double amount, double balance) {
        return new EconomyResponse(amount, balance, ResponseType.SUCCESS, null);
    }

    private static EconomyResponse notImplemented(String message) {
        return new EconomyResponse(0D, 0D, ResponseType.NOT_IMPLEMENTED, message);
    }

    @Override
    public boolean isEnabled() {
        return this.module.plugin().isEnabled();
    }

    @Override
    public String getName() {
        return "SunLight Economy";
    }

    @Override
    public boolean hasBankSupport() {
        return true;
    }

    @Override
    public int fractionalDigits() {
        Currency currency = this.currency();
        return currency != null && currency.isDecimals() ? 2 : 0;
    }

    @Override
    public String format(double amount) {
        Currency currency = this.currency();
        if (currency != null) return currency.format(amount);
        return String.format(Locale.US, "%.2f", amount);
    }

    @Override
    public String currencyNamePlural() {
        Currency currency = this.currency();
        return currency == null ? "" : currency.getNamePlural();
    }

    @Override
    public String currencyNameSingular() {
        Currency currency = this.currency();
        return currency == null ? "" : currency.getName();
    }

    @Override
    @Deprecated
    public boolean hasAccount(String playerName) {
        return this.hasAccount(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public boolean hasAccount(OfflinePlayer player) {
        return player != null;
    }

    @Override
    @Deprecated
    public boolean hasAccount(String playerName, String worldName) {
        return this.hasAccount(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public boolean hasAccount(OfflinePlayer player, String worldName) {
        return this.hasAccount(player);
    }

    @Override
    @Deprecated
    public double getBalance(String playerName) {
        return this.getBalance(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public double getBalance(OfflinePlayer player) {
        Currency currency = this.currency();
        if (currency == null || player == null) return 0D;
        return this.account(player).getBalance(currency.getId());
    }

    @Override
    @Deprecated
    public double getBalance(String playerName, String world) {
        return this.getBalance(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public double getBalance(OfflinePlayer player, String world) {
        return this.getBalance(player);
    }

    @Override
    @Deprecated
    public boolean has(String playerName, double amount) {
        return this.has(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public boolean has(OfflinePlayer player, double amount) {
        return this.getBalance(player) >= amount;
    }

    @Override
    @Deprecated
    public boolean has(String playerName, String worldName, double amount) {
        return this.has(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public boolean has(OfflinePlayer player, String worldName, double amount) {
        return this.has(player, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse withdrawPlayer(String playerName, double amount) {
        return this.withdrawPlayer(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(OfflinePlayer player, double amount) {
        Currency currency = this.currency();
        if (currency == null || player == null) return fail(amount, 0D, "No currency configured.");
        if (amount < 0D) return fail(amount, this.getBalance(player), "Cannot withdraw negative amount.");
        if (amount == 0D) return ok(0D, this.getBalance(player));

        EconomyAccount account = this.account(player);
        double balance = account.getBalance(currency.getId());
        if (balance < amount) return fail(amount, balance, "Insufficient funds.");
        if (!account.withdraw(currency.getId(), amount, currency)) {
            return fail(amount, account.getBalance(currency.getId()), "Withdrawal failed.");
        }
        this.module.dataManager().saveAccount(account);
        return ok(amount, account.getBalance(currency.getId()));
    }

    @Override
    @Deprecated
    public EconomyResponse withdrawPlayer(String playerName, String worldName, double amount) {
        return this.withdrawPlayer(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(OfflinePlayer player, String worldName, double amount) {
        return this.withdrawPlayer(player, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse depositPlayer(String playerName, double amount) {
        return this.depositPlayer(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse depositPlayer(OfflinePlayer player, double amount) {
        Currency currency = this.currency();
        if (currency == null || player == null) return fail(amount, 0D, "No currency configured.");
        if (amount < 0D) return fail(amount, this.getBalance(player), "Cannot deposit negative amount.");
        if (amount == 0D) return ok(0D, this.getBalance(player));

        EconomyAccount account = this.account(player);
        if (!account.deposit(currency.getId(), amount, currency)) {
            return fail(amount, account.getBalance(currency.getId()), "Deposit failed.");
        }
        this.module.dataManager().saveAccount(account);
        return ok(amount, account.getBalance(currency.getId()));
    }

    @Override
    @Deprecated
    public EconomyResponse depositPlayer(String playerName, String worldName, double amount) {
        return this.depositPlayer(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse depositPlayer(OfflinePlayer player, String worldName, double amount) {
        return this.depositPlayer(player, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse createBank(String name, String player) {
        return this.createBank(name, Bukkit.getOfflinePlayer(player));
    }

    @Override
    public EconomyResponse createBank(String name, OfflinePlayer player) {
        if (name == null || name.isBlank()) return fail(0D, 0D, "Bank name is empty.");
        String id = name.toLowerCase(Locale.ROOT).trim();
        if (this.module.dataManager().getBanks().containsKey(id)) {
            return fail(0D, 0D, "Bank already exists.");
        }
        UUID owner = player == null ? new UUID(0L, 0L) : player.getUniqueId();
        BankAccount bank = new BankAccount(id, name, owner);
        this.module.dataManager().getBanks().put(id, bank);
        this.module.dataManager().saveBank(bank);
        return ok(0D, 0D);
    }

    @Override
    public EconomyResponse deleteBank(String name) {
        BankAccount bank = this.bank(name);
        if (bank == null) return fail(0D, 0D, "Bank not found.");
        this.module.dataManager().getBanks().remove(bank.getId());
        this.module.dataManager().deleteBank(bank);
        return ok(0D, 0D);
    }

    @Override
    public EconomyResponse bankBalance(String name) {
        Currency currency = this.currency();
        BankAccount bank = this.bank(name);
        if (currency == null) return fail(0D, 0D, "No currency configured.");
        if (bank == null) return fail(0D, 0D, "Bank not found.");
        double balance = bank.getBalance(currency.getId());
        return ok(0D, balance);
    }

    @Override
    public EconomyResponse bankHas(String name, double amount) {
        Currency currency = this.currency();
        BankAccount bank = this.bank(name);
        if (currency == null) return fail(amount, 0D, "No currency configured.");
        if (bank == null) return fail(amount, 0D, "Bank not found.");
        double balance = bank.getBalance(currency.getId());
        if (balance >= amount) return ok(amount, balance);
        return fail(amount, balance, "Insufficient funds.");
    }

    @Override
    public EconomyResponse bankWithdraw(String name, double amount) {
        Currency currency = this.currency();
        BankAccount bank = this.bank(name);
        if (currency == null) return fail(amount, 0D, "No currency configured.");
        if (bank == null) return fail(amount, 0D, "Bank not found.");
        if (amount < 0D) return fail(amount, bank.getBalance(currency.getId()), "Cannot withdraw negative amount.");
        double balance = bank.getBalance(currency.getId());
        double next = balance - amount;
        if (next < currency.getMinBalance()) return fail(amount, balance, "Insufficient funds.");
        bank.setBalance(currency.getId(), currency.normalize(next));
        this.module.dataManager().saveBank(bank);
        return ok(amount, bank.getBalance(currency.getId()));
    }

    @Override
    public EconomyResponse bankDeposit(String name, double amount) {
        Currency currency = this.currency();
        BankAccount bank = this.bank(name);
        if (currency == null) return fail(amount, 0D, "No currency configured.");
        if (bank == null) return fail(amount, 0D, "Bank not found.");
        if (amount < 0D) return fail(amount, bank.getBalance(currency.getId()), "Cannot deposit negative amount.");
        double balance = bank.getBalance(currency.getId());
        double next = balance + amount;
        if (next > currency.getMaxBalance()) return fail(amount, balance, "Exceeds maximum balance.");
        bank.setBalance(currency.getId(), currency.normalize(next));
        this.module.dataManager().saveBank(bank);
        return ok(amount, bank.getBalance(currency.getId()));
    }

    @Override
    @Deprecated
    public EconomyResponse isBankOwner(String name, String playerName) {
        return this.isBankOwner(name, Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public EconomyResponse isBankOwner(String name, OfflinePlayer player) {
        BankAccount bank = this.bank(name);
        if (bank == null) return fail(0D, 0D, "Bank not found.");
        if (player != null && bank.isOwner(player.getUniqueId())) return ok(0D, bankBalanceAmount(bank));
        return fail(0D, bankBalanceAmount(bank), "Not owner.");
    }

    @Override
    @Deprecated
    public EconomyResponse isBankMember(String name, String playerName) {
        return this.isBankMember(name, Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public EconomyResponse isBankMember(String name, OfflinePlayer player) {
        BankAccount bank = this.bank(name);
        if (bank == null) return fail(0D, 0D, "Bank not found.");
        if (player != null && bank.getMembers().containsKey(player.getUniqueId())) return ok(0D, bankBalanceAmount(bank));
        return fail(0D, bankBalanceAmount(bank), "Not member.");
    }

    @Override
    public List<String> getBanks() {
        return new ArrayList<>(this.module.dataManager().getBanks().keySet());
    }

    @Override
    @Deprecated
    public boolean createPlayerAccount(String playerName) {
        return this.createPlayerAccount(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public boolean createPlayerAccount(OfflinePlayer player) {
        if (player == null) return false;
        this.account(player);
        return true;
    }

    @Override
    @Deprecated
    public boolean createPlayerAccount(String playerName, String worldName) {
        return this.createPlayerAccount(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public boolean createPlayerAccount(OfflinePlayer player, String worldName) {
        return this.createPlayerAccount(player);
    }

    private BankAccount bank(String name) {
        if (name == null) return null;
        return this.module.dataManager().getBanks().get(name.toLowerCase(Locale.ROOT).trim());
    }

    private double bankBalanceAmount(BankAccount bank) {
        Currency currency = this.currency();
        return currency == null ? 0D : bank.getBalance(currency.getId());
    }
}
