package su.nightexpress.sunlight.moduleImpl.economy.integration.vault;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@SuppressWarnings("deprecation")
public class VaultEconomyProvider implements Economy {

    private final EconomyModule module;

    public VaultEconomyProvider(final EconomyModule module) {
        this.module = module;
    }

    private Currency currency() {
        Currency currency = this.module.dataManager().getPrimaryCurrency();
        if (currency == null) {
            currency = this.module.dataManager().getCurrencies().values().stream().findFirst().orElse(null);
        }
        return currency;
    }

    private PlayerAccount account(final OfflinePlayer player) {
        final UUID id = player.getUniqueId();
        final String name = player.getName() != null ? player.getName() : id.toString();
        final PlayerAccount account = this.module.dataManager().getOrCreateAccount(id, name);
        if (player.getName() != null && !player.getName().equals(account.name())) {
            account.setName(player.getName());
            account.markDirty();
        }
        return account;
    }

    private static EconomyResponse fail(final double amount, final double balance, final String message) {
        return new EconomyResponse(amount, balance, ResponseType.FAILURE, message);
    }

    private static EconomyResponse ok(final double amount, final double balance) {
        return new EconomyResponse(amount, balance, ResponseType.SUCCESS, null);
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
        final Currency currency = this.currency();
        return currency != null ? currency.decimalPlaces() : 0;
    }

    @Override
    public String format(final double amount) {
        final Currency currency = this.currency();
        if (currency != null)
            return currency.format(amount);
        return String.format(Locale.US, "%.2f", amount);
    }

    @Override
    public String currencyNamePlural() {
        final Currency currency = this.currency();
        return currency == null ? "" : currency.namePlural();
    }

    @Override
    public String currencyNameSingular() {
        final Currency currency = this.currency();
        return currency == null ? "" : currency.name();
    }

    @Override
    @Deprecated
    public boolean hasAccount(final String playerName) {
        return this.hasAccount(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public boolean hasAccount(final OfflinePlayer player) {
        return player != null;
    }

    @Override
    @Deprecated
    public boolean hasAccount(final String playerName, final String worldName) {
        return this.hasAccount(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public boolean hasAccount(final OfflinePlayer player, final String worldName) {
        return this.hasAccount(player);
    }

    @Override
    @Deprecated
    public double getBalance(final String playerName) {
        return this.getBalance(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public double getBalance(final OfflinePlayer player) {
        final Currency currency = this.currency();
        if (currency == null || player == null)
            return 0D;
        return this.account(player).getBalance(currency);
    }

    @Override
    @Deprecated
    public double getBalance(final String playerName, final String world) {
        return this.getBalance(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public double getBalance(final OfflinePlayer player, final String world) {
        return this.getBalance(player);
    }

    @Override
    @Deprecated
    public boolean has(final String playerName, final double amount) {
        return this.has(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public boolean has(final OfflinePlayer player, final double amount) {
        return this.getBalance(player) >= amount;
    }

    @Override
    @Deprecated
    public boolean has(final String playerName, final String worldName, final double amount) {
        return this.has(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public boolean has(final OfflinePlayer player, final String worldName, final double amount) {
        return this.has(player, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse withdrawPlayer(final String playerName, final double amount) {
        return this.withdrawPlayer(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(final OfflinePlayer player, final double amount) {
        final Currency currency = this.currency();
        if (currency == null || player == null)
            return fail(amount, 0D, "No currency configured.");
        if (!currency.isUsable())
            return fail(amount, 0D, "Currency is disabled.");
        if (amount < 0D)
            return fail(amount, this.getBalance(player), "Cannot withdraw negative amount.");
        if (amount == 0D)
            return ok(0D, this.getBalance(player));

        final PlayerAccount account = this.account(player);
        if (account.isFrozen())
            return fail(amount, account.getBalance(currency), "Account is frozen.");
        final double balance = account.getBalance(currency);
        if (balance < amount)
            return fail(amount, balance, "Insufficient funds.");
        if (!account.withdraw(currency, amount, false).success) {
            return fail(amount, account.getBalance(currency), "Withdrawal failed.");
        }
        this.module.dataManager().saveAccount(account);
        return ok(amount, account.getBalance(currency));
    }

    @Override
    @Deprecated
    public EconomyResponse withdrawPlayer(final String playerName, final String worldName, final double amount) {
        return this.withdrawPlayer(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(final OfflinePlayer player, final String worldName, final double amount) {
        return this.withdrawPlayer(player, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse depositPlayer(final String playerName, final double amount) {
        return this.depositPlayer(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse depositPlayer(final OfflinePlayer player, final double amount) {
        final Currency currency = this.currency();
        if (currency == null || player == null)
            return fail(amount, 0D, "No currency configured.");
        if (!currency.isUsable())
            return fail(amount, 0D, "Currency is disabled.");
        if (amount < 0D)
            return fail(amount, this.getBalance(player), "Cannot deposit negative amount.");
        if (amount == 0D)
            return ok(0D, this.getBalance(player));

        final PlayerAccount account = this.account(player);
        if (account.isFrozen())
            return fail(amount, account.getBalance(currency), "Account is frozen.");
        if (!account.deposit(currency, amount).success) {
            return fail(amount, account.getBalance(currency), "Deposit failed.");
        }
        this.module.dataManager().saveAccount(account);
        return ok(amount, account.getBalance(currency));
    }

    @Override
    @Deprecated
    public EconomyResponse depositPlayer(final String playerName, final String worldName, final double amount) {
        return this.depositPlayer(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse depositPlayer(final OfflinePlayer player, final String worldName, final double amount) {
        return this.depositPlayer(player, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse createBank(final String name, final String player) {
        return this.createBank(name, Bukkit.getOfflinePlayer(player));
    }

    @Override
    public EconomyResponse createBank(final String name, final OfflinePlayer player) {
        if (name == null || name.isBlank())
            return fail(0D, 0D, "Bank name is empty.");
        final String key = name.toLowerCase(Locale.ROOT).trim();
        final UUID id = bankId(key);
        if (this.module.dataManager().getBanks().containsKey(id)) {
            return fail(0D, 0D, "Bank already exists.");
        }
        final UUID owner = player == null ? new UUID(0L, 0L) : player.getUniqueId();
        final String ownerName = player == null || player.getName() == null ? "Server" : player.getName();
        final BankAccount bank = new BankAccount(id, name, owner, ownerName, BankAccount.Type.PERSONAL);
        bank.initDefaults(module);
        this.module.dataManager().getBanks().put(id, bank);
        this.module.dataManager().saveBank(bank);
        return ok(0D, 0D);
    }

    @Override
    public EconomyResponse deleteBank(final String name) {
        final BankAccount bank = this.bank(name);
        if (bank == null)
            return fail(0D, 0D, "Bank not found.");
        this.module.dataManager().getBanks().remove(bank.id());
        this.module.dataManager().deleteBank(bank);
        return ok(0D, 0D);
    }

    @Override
    public EconomyResponse bankBalance(final String name) {
        final Currency currency = this.currency();
        final BankAccount bank = this.bank(name);
        if (currency == null)
            return fail(0D, 0D, "No currency configured.");
        if (bank == null)
            return fail(0D, 0D, "Bank not found.");
        final double balance = bank.getBalance(currency);
        return ok(0D, balance);
    }

    @Override
    public EconomyResponse bankHas(final String name, final double amount) {
        final Currency currency = this.currency();
        final BankAccount bank = this.bank(name);
        if (currency == null)
            return fail(amount, 0D, "No currency configured.");
        if (bank == null)
            return fail(amount, 0D, "Bank not found.");
        final double balance = bank.getBalance(currency);
        if (balance >= amount)
            return ok(amount, balance);
        return fail(amount, balance, "Insufficient funds.");
    }

    @Override
    public EconomyResponse bankWithdraw(final String name, final double amount) {
        final Currency currency = this.currency();
        final BankAccount bank = this.bank(name);
        if (currency == null)
            return fail(amount, 0D, "No currency configured.");
        if (bank == null)
            return fail(amount, 0D, "Bank not found.");
        if (amount < 0D)
            return fail(amount, bank.getBalance(currency), "Cannot withdraw negative amount.");
        final double balance = bank.getBalance(currency);
        final double next = balance - amount;
        if (next < currency.minBalance())
            return fail(amount, balance, "Insufficient funds.");
        bank.setBalance(currency, currency.normalize(next));
        this.module.dataManager().saveBank(bank);
        return ok(amount, bank.getBalance(currency));
    }

    @Override
    public EconomyResponse bankDeposit(final String name, final double amount) {
        final Currency currency = this.currency();
        final BankAccount bank = this.bank(name);
        if (currency == null)
            return fail(amount, 0D, "No currency configured.");
        if (bank == null)
            return fail(amount, 0D, "Bank not found.");
        if (amount < 0D)
            return fail(amount, bank.getBalance(currency), "Cannot deposit negative amount.");
        final double balance = bank.getBalance(currency);
        final double next = balance + amount;
        if (next > currency.maxBalance())
            return fail(amount, balance, "Exceeds maximum balance.");
        bank.setBalance(currency, currency.normalize(next));
        this.module.dataManager().saveBank(bank);
        return ok(amount, bank.getBalance(currency));
    }

    @Override
    @Deprecated
    public EconomyResponse isBankOwner(final String name, final String playerName) {
        return this.isBankOwner(name, Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public EconomyResponse isBankOwner(final String name, final OfflinePlayer player) {
        final BankAccount bank = this.bank(name);
        if (bank == null)
            return fail(0D, 0D, "Bank not found.");
        if (player != null && bank.isOwner(player.getUniqueId()))
            return ok(0D, bankBalanceAmount(bank));
        return fail(0D, bankBalanceAmount(bank), "Not owner.");
    }

    @Override
    @Deprecated
    public EconomyResponse isBankMember(final String name, final String playerName) {
        return this.isBankMember(name, Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public EconomyResponse isBankMember(final String name, final OfflinePlayer player) {
        final BankAccount bank = this.bank(name);
        if (bank == null)
            return fail(0D, 0D, "Bank not found.");
        if (player != null && bank.members().containsKey(player.getUniqueId()))
            return ok(0D, bankBalanceAmount(bank));
        return fail(0D, bankBalanceAmount(bank), "Not member.");
    }

    @Override
    public List<String> getBanks() {
        final List<String> ids = new ArrayList<>();
        for (final UUID id : this.module.dataManager().getBanks().keySet()) {
            ids.add(id.toString());
        }
        return ids;
    }

    @Override
    @Deprecated
    public boolean createPlayerAccount(final String playerName) {
        return this.createPlayerAccount(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public boolean createPlayerAccount(final OfflinePlayer player) {
        if (player == null)
            return false;
        this.account(player);
        return true;
    }

    @Override
    @Deprecated
    public boolean createPlayerAccount(final String playerName, final String worldName) {
        return this.createPlayerAccount(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public boolean createPlayerAccount(final OfflinePlayer player, final String worldName) {
        return this.createPlayerAccount(player);
    }

    private BankAccount bank(final String name) {
        if (name == null)
            return null;
        final String key = name.toLowerCase(Locale.ROOT).trim();
        final BankAccount byName = this.module.dataManager().getBanks().get(bankId(key));
        if (byName != null)
            return byName;
        try {
            return this.module.dataManager().getBanks().get(UUID.fromString(key));
        } catch (final IllegalArgumentException exception) {
            return null;
        }
    }

    private static UUID bankId(final String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }

    private double bankBalanceAmount(final BankAccount bank) {
        final Currency currency = this.currency();
        return currency == null ? 0D : bank.getBalance(currency);
    }
}
