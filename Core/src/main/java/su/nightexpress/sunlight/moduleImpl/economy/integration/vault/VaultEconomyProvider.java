package su.nightexpress.sunlight.moduleImpl.economy.integration.vault;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultAdminTransfer;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.math.BigDecimal;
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
        return this.module.service().getAccount(player.getUniqueId());
    }

    /**
     * Resolves a player name without minting a fake offline UUID for unknown names
     * (unlike the deprecated {@code Bukkit.getOfflinePlayer(String)}).
     */
    private OfflinePlayer resolvePlayer(final String playerName) {
        final UUID id = this.module.service().resolvePlayerId(playerName);
        return id == null ? null : Bukkit.getOfflinePlayer(id);
    }

    private static String messageOf(final EconomyResultAdminTransfer result) {
        return result == null || result.messageKey == null ? "Transaction failed." : result.messageKey.getPath();
    }

    private static EconomyResponse fail(final double amount, final double balance, final String message) {
        return new EconomyResponse(amount, balance, ResponseType.FAILURE, message);
    }

    private static EconomyResponse ok(final double amount, final double balance) {
        return new EconomyResponse(amount, balance, ResponseType.SUCCESS, null);
    }

    private static BigDecimal bd(final double value) {
        return BigDecimal.valueOf(value);
    }

    private static double dbl(final BigDecimal value) {
        return value == null ? 0D : value.doubleValue();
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
            return currency.format(bd(amount));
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
        return this.hasAccount(this.resolvePlayer(playerName));
    }

    @Override
    public boolean hasAccount(final OfflinePlayer player) {
        return player != null;
    }

    @Override
    @Deprecated
    public boolean hasAccount(final String playerName, final String worldName) {
        return this.hasAccount(this.resolvePlayer(playerName));
    }

    @Override
    public boolean hasAccount(final OfflinePlayer player, final String worldName) {
        return this.hasAccount(player);
    }

    @Override
    @Deprecated
    public double getBalance(final String playerName) {
        return this.getBalance(this.resolvePlayer(playerName));
    }

    @Override
    public double getBalance(final OfflinePlayer player) {
        final Currency currency = this.currency();
        if (currency == null || player == null)
            return 0D;
        return dbl(this.account(player).getBalance(currency));
    }

    @Override
    @Deprecated
    public double getBalance(final String playerName, final String world) {
        return this.getBalance(this.resolvePlayer(playerName));
    }

    @Override
    public double getBalance(final OfflinePlayer player, final String world) {
        return this.getBalance(player);
    }

    @Override
    @Deprecated
    public boolean has(final String playerName, final double amount) {
        return this.has(this.resolvePlayer(playerName), amount);
    }

    @Override
    public boolean has(final OfflinePlayer player, final double amount) {
        return this.getBalance(player) >= amount;
    }

    @Override
    @Deprecated
    public boolean has(final String playerName, final String worldName, final double amount) {
        return this.has(this.resolvePlayer(playerName), amount);
    }

    @Override
    public boolean has(final OfflinePlayer player, final String worldName, final double amount) {
        return this.has(player, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse withdrawPlayer(final String playerName, final double amount) {
        return this.withdrawPlayer(this.resolvePlayer(playerName), amount);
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
        final EconomyResultAdminTransfer result = this.module.service().externalWithdraw(
                account.id(), account.name(), currency, bd(amount), "vault_withdraw");
        if (!result.success) {
            return fail(amount, dbl(account.getBalance(currency)), messageOf(result));
        }
        return ok(amount, dbl(account.getBalance(currency)));
    }

    @Override
    @Deprecated
    public EconomyResponse withdrawPlayer(final String playerName, final String worldName, final double amount) {
        return this.withdrawPlayer(this.resolvePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(final OfflinePlayer player, final String worldName, final double amount) {
        return this.withdrawPlayer(player, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse depositPlayer(final String playerName, final double amount) {
        return this.depositPlayer(this.resolvePlayer(playerName), amount);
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
        final EconomyResultAdminTransfer result = this.module.service().externalDeposit(
                account.id(), account.name(), currency, bd(amount), TransactionType.DEPOSIT, "vault_deposit");
        if (!result.success) {
            return fail(amount, dbl(account.getBalance(currency)), messageOf(result));
        }
        return ok(amount, dbl(account.getBalance(currency)));
    }

    @Override
    @Deprecated
    public EconomyResponse depositPlayer(final String playerName, final String worldName, final double amount) {
        return this.depositPlayer(this.resolvePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse depositPlayer(final OfflinePlayer player, final String worldName, final double amount) {
        return this.depositPlayer(player, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse createBank(final String name, final String player) {
        return this.createBank(name, this.resolvePlayer(player));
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
        final BankAccount bank = this.module.bankService().createBankWithId(id, name, owner, ownerName,
                BankAccount.Type.PERSONAL);
        if (bank == null) {
            return fail(0D, 0D, "Bank already exists.");
        }
        return ok(0D, 0D);
    }

    @Override
    public EconomyResponse deleteBank(final String name) {
        final BankAccount bank = this.bank(name);
        if (bank == null)
            return fail(0D, 0D, "Bank not found.");
        this.module.bankService().disbandBank(bank);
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
        final double balance = dbl(bank.getBalance(currency));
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
        final double balance = dbl(bank.getBalance(currency));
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
            return fail(amount, dbl(bank.getBalance(currency)), "Cannot withdraw negative amount.");
        if (amount == 0D)
            return ok(0D, dbl(bank.getBalance(currency)));
        final EconomyResultAdminTransfer result = this.module.bankService().vaultBankWithdraw(bank, currency,
                bd(amount), "vault_bank_withdraw");
        if (!result.success) {
            return fail(amount, dbl(bank.getBalance(currency)), messageOf(result));
        }
        return ok(amount, dbl(bank.getBalance(currency)));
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
            return fail(amount, dbl(bank.getBalance(currency)), "Cannot deposit negative amount.");
        if (amount == 0D)
            return ok(0D, dbl(bank.getBalance(currency)));
        final EconomyResultAdminTransfer result = this.module.bankService().vaultBankDeposit(bank, currency,
                bd(amount), "vault_bank_deposit");
        if (!result.success) {
            return fail(amount, dbl(bank.getBalance(currency)), messageOf(result));
        }
        return ok(amount, dbl(bank.getBalance(currency)));
    }

    @Override
    @Deprecated
    public EconomyResponse isBankOwner(final String name, final String playerName) {
        return this.isBankOwner(name, this.resolvePlayer(playerName));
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
        return this.isBankMember(name, this.resolvePlayer(playerName));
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
        final List<String> names = new ArrayList<>();
        for (final BankAccount bank : this.module.dataManager().getBanks().values()) {
            names.add(bank.name());
        }
        return names;
    }

    @Override
    @Deprecated
    public boolean createPlayerAccount(final String playerName) {
        return this.createPlayerAccount(this.resolvePlayer(playerName));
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
        return this.createPlayerAccount(this.resolvePlayer(playerName));
    }

    @Override
    public boolean createPlayerAccount(final OfflinePlayer player, final String worldName) {
        return this.createPlayerAccount(player);
    }

    private BankAccount bank(final String name) {
        if (name == null || name.isBlank())
            return null;
        final UUID id = bankId(name.toLowerCase(Locale.ROOT).trim());
        return this.module.dataManager().getBanks().get(id);
    }

    private double bankBalanceAmount(final BankAccount bank) {
        final Currency currency = this.currency();
        if (currency == null || bank == null)
            return 0D;
        return dbl(bank.getBalance(currency));
    }

    private static UUID bankId(final String key) {
        return UUID.nameUUIDFromBytes(("vault-bank:" + key).getBytes(StandardCharsets.UTF_8));
    }
}
