package su.nightexpress.sunlight.moduleImpl.economy.integration.vault;

import net.milkbowl.vault2.economy.AccountPermission;
import net.milkbowl.vault2.economy.Economy;
import net.milkbowl.vault2.economy.EconomyResponse;
import net.milkbowl.vault2.economy.EconomyResponse.ResponseType;
import org.jetbrains.annotations.NotNull;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultAdminTransfer;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm.Role;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class VaultUnlockedEconomyProvider implements Economy {

    private final EconomyModule module;

    public VaultUnlockedEconomyProvider(final EconomyModule module) {
        this.module = module;
    }

    /* -------------------- helpers -------------------- */

    private Currency primary() {
        return this.module.dataManager().getPrimaryCurrency();
    }

    private Currency currency(final String currencyId) {
        return this.module.dataManager().getCurrency(currencyId);
    }

    private PlayerAccount account(final UUID accountId) {
        return this.account(accountId, null);
    }

    private PlayerAccount account(final UUID accountId, final String name) {
        final String accountName = (name != null && !name.isBlank()) ? name : accountId.toString();
        final PlayerAccount account = this.module.dataManager().getOrCreateAccount(accountId, accountName);
        if (name != null && !name.isBlank() && !name.equals(account.name())) {
            account.setName(name);
            account.markDirty();
        }
        return account;
    }

    private static EconomyResponse ok(final BigDecimal amount, final BigDecimal balance) {
        return new EconomyResponse(amount, balance, ResponseType.SUCCESS, "");
    }

    private static EconomyResponse fail(final BigDecimal amount, final BigDecimal balance, final String message) {
        return new EconomyResponse(amount, balance, ResponseType.FAILURE, message == null ? "" : message);
    }

    private static BigDecimal bd(final double value) {
        return BigDecimal.valueOf(value);
    }

    private static double dbl(final BigDecimal value) {
        return value == null ? 0D : value.doubleValue();
    }

    private static boolean isNegative(final BigDecimal amount) {
        return amount == null || amount.signum() < 0;
    }

    private static String messageOf(final EconomyResultAdminTransfer result) {
        return result == null || result.messageKey == null ? "Transaction failed." : result.messageKey.getPath();
    }

    private UUID bankId(final UUID accountId) {
        // Shared Vault accounts are stored under their Vault account id so
        // lookups stay stable across restarts.
        return accountId;
    }

    private BankAccount shared(final UUID accountId) {
        return this.module.dataManager().getBanks().get(this.bankId(accountId));
    }

    /* -------------------- plugin meta -------------------- */

    @Override
    public boolean isEnabled() {
        return this.module.plugin().isEnabled();
    }

    @Override
    public @NotNull String getName() {
        return "SunLight Economy";
    }

    @Override
    public boolean hasSharedAccountSupport() {
        return true;
    }

    @Override
    public boolean hasMultiCurrencySupport() {
        return true;
    }

    /* -------------------- currency -------------------- */

    @Override
    public int fractionalDigits(@NotNull final String pluginName) {
        final Currency currency = this.primary();
        return currency != null ? currency.decimalPlaces() : 0;
    }

    @Override
    public int fractionalDigits(@NotNull final String pluginName, @NotNull final String currency) {
        final Currency c = this.currency(currency);
        return c != null ? c.decimalPlaces() : 0;
    }

    @Override
    public @NotNull String format(@NotNull final BigDecimal amount) {
        return this.format("SunLight", amount);
    }

    @Override
    public @NotNull String format(@NotNull final String pluginName, @NotNull final BigDecimal amount) {
        final Currency currency = this.primary();
        return currency == null ? amount.toPlainString() : currency.format(dbl(amount));
    }

    @Override
    public @NotNull String format(@NotNull final BigDecimal amount, @NotNull final String currency) {
        return this.format("SunLight", amount, currency);
    }

    @Override
    public @NotNull String format(@NotNull final String pluginName, @NotNull final BigDecimal amount,
            @NotNull final String currency) {
        final Currency c = this.currency(currency);
        return c == null ? amount.toPlainString() : c.format(dbl(amount));
    }

    @Override
    public boolean hasCurrency(@NotNull final String currency) {
        return this.currency(currency) != null;
    }

    @Override
    public @NotNull String getDefaultCurrency(@NotNull final String pluginName) {
        final Currency currency = this.primary();
        return currency == null ? "" : currency.id();
    }

    @Override
    public @NotNull String defaultCurrencyNamePlural(@NotNull final String pluginName) {
        final Currency currency = this.primary();
        return currency == null ? "" : currency.namePlural();
    }

    @Override
    public @NotNull String defaultCurrencyNameSingular(@NotNull final String pluginName) {
        final Currency currency = this.primary();
        return currency == null ? "" : currency.name();
    }

    @Override
    public @NotNull Collection<String> currencies() {
        final List<String> ids = new ArrayList<>();
        for (final Currency currency : this.module.dataManager().getCurrencies().values()) {
            ids.add(currency.id());
        }
        return ids;
    }

    /* -------------------- accounts -------------------- */

    @Override
    public boolean createAccount(@NotNull final UUID accountID, @NotNull final String name) {
        this.account(accountID, name);
        return true;
    }

    @Override
    public boolean createAccount(@NotNull final UUID accountID, @NotNull final String name, final boolean player) {
        this.account(accountID, name);
        return true;
    }

    @Override
    public boolean createAccount(@NotNull final UUID accountID, @NotNull final String name,
            @NotNull final String worldName) {
        this.account(accountID, name);
        return true;
    }

    @Override
    public boolean createAccount(@NotNull final UUID accountID, @NotNull final String name,
            @NotNull final String worldName,
            final boolean player) {
        this.account(accountID, name);
        return true;
    }

    @Override
    public @NotNull Map<UUID, String> getUUIDNameMap() {
        final Map<UUID, String> map = new HashMap<>();
        for (final PlayerAccount account : this.module.dataManager().getAccounts().values()) {
            map.put(account.id(), account.name());
        }
        return map;
    }

    @Override
    public Optional<String> getAccountName(@NotNull final UUID accountID) {
        final PlayerAccount account = this.module.dataManager().getAccounts().get(accountID);
        if (account == null) {
            final BankAccount bank = this.shared(accountID);
            if (bank != null)
                return Optional.ofNullable(bank.name());
            return Optional.empty();
        }
        return Optional.ofNullable(account.name());
    }

    @Override
    public boolean hasAccount(@NotNull final UUID accountID) {
        return this.module.dataManager().getAccounts().containsKey(accountID) || this.shared(accountID) != null;
    }

    @Override
    public boolean hasAccount(@NotNull final UUID accountID, @NotNull final String worldName) {
        return this.hasAccount(accountID);
    }

    @Override
    public boolean renameAccount(@NotNull final UUID accountID, @NotNull final String name) {
        return this.renameAccount("SunLight", accountID, name);
    }

    @Override
    public boolean renameAccount(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String name) {
        final PlayerAccount account = this.module.dataManager().getAccounts().get(accountID);
        if (account != null) {
            account.setName(name);
            this.module.dataManager().saveAccount(account);
            return true;
        }
        final BankAccount bank = this.shared(accountID);
        if (bank != null) {
            bank.setName(name);
            this.module.dataManager().saveBank(bank);
            return true;
        }
        return false;
    }

    @Override
    public boolean deleteAccount(@NotNull final String pluginName, @NotNull final UUID accountID) {
        final PlayerAccount account = this.module.dataManager().getAccounts().remove(accountID);
        if (account != null) {
            this.module.dataManager().deleteAccount(account);
            return true;
        }
        final BankAccount bank = this.shared(accountID);
        if (bank != null) {
            this.module.dataManager().getBanks().remove(bank.id());
            this.module.dataManager().deleteBank(bank);
            return true;
        }
        return false;
    }

    /* -------------------- balances -------------------- */

    @Override
    public boolean accountSupportsCurrency(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String currency) {
        return this.currency(currency) != null;
    }

    @Override
    public boolean accountSupportsCurrency(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String currency, @NotNull final String world) {
        return this.accountSupportsCurrency(pluginName, accountID, currency);
    }

    @Override
    public @NotNull BigDecimal getBalance(@NotNull final String pluginName, @NotNull final UUID accountID) {
        final Currency currency = this.primary();
        if (currency == null)
            return BigDecimal.ZERO;
        return this.balance(pluginName, accountID, "global", currency.id());
    }

    @Override
    public @NotNull BigDecimal getBalance(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String world) {
        final Currency currency = this.primary();
        if (currency == null)
            return BigDecimal.ZERO;
        return this.balance(pluginName, accountID, world, currency.id());
    }

    @Override
    public @NotNull BigDecimal getBalance(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String world,
            @NotNull final String currency) {
        return this.balance(pluginName, accountID, world, currency);
    }

    @Override
    public @NotNull BigDecimal balance(@NotNull final String pluginName, @NotNull final UUID accountID) {
        final Currency currency = this.primary();
        if (currency == null)
            return BigDecimal.ZERO;
        return this.balance(pluginName, accountID, "global", currency.id());
    }

    @Override
    public @NotNull BigDecimal balance(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String world) {
        final Currency currency = this.primary();
        if (currency == null)
            return BigDecimal.ZERO;
        return this.balance(pluginName, accountID, world, currency.id());
    }

    @Override
    public @NotNull BigDecimal balance(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String world,
            @NotNull final String currency) {
        final Currency c = this.currency(currency);
        if (c == null)
            return BigDecimal.ZERO;
        final BankAccount bank = this.shared(accountID);
        if (bank != null)
            return bd(bank.getBalance(c));
        final PlayerAccount account = this.account(accountID);
        return bd(account.getBalance(c));
    }

    @Override
    public boolean has(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final BigDecimal amount) {
        final Currency currency = this.primary();
        return currency != null && this.has(pluginName, accountID, "global", currency.id(), amount);
    }

    @Override
    public boolean has(@NotNull final String pluginName, @NotNull final UUID accountID, @NotNull final String worldName,
            @NotNull final BigDecimal amount) {
        final Currency currency = this.primary();
        return currency != null && this.has(pluginName, accountID, worldName, currency.id(), amount);
    }

    @Override
    public boolean has(@NotNull final String pluginName, @NotNull final UUID accountID, @NotNull final String worldName,
            @NotNull final String currency, @NotNull final BigDecimal amount) {
        if (isNegative(amount))
            return false;
        return this.balance(pluginName, accountID, worldName, currency).compareTo(amount) >= 0;
    }

    @Override
    public @NotNull EconomyResponse set(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final BigDecimal amount) {
        final Currency currency = this.primary();
        if (currency == null)
            return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.set(pluginName, accountID, "global", currency.id(), amount);
    }

    @Override
    public @NotNull EconomyResponse set(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String worldName,
            @NotNull final BigDecimal amount) {
        final Currency currency = this.primary();
        if (currency == null)
            return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.set(pluginName, accountID, worldName, currency.id(), amount);
    }

    @Override
    public @NotNull EconomyResponse set(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String worldName,
            @NotNull final String currencyId, @NotNull final BigDecimal amount) {
        final Currency currency = this.currency(currencyId);
        if (currency == null)
            return fail(amount, BigDecimal.ZERO, "Unknown currency.");
        if (isNegative(amount))
            return fail(amount, this.balance(pluginName, accountID, worldName, currencyId), "Negative amount.");
        final double value = dbl(amount);
        if (value < currency.minBalance() || value > currency.maxBalance()) {
            return fail(amount, this.balance(pluginName, accountID, worldName,
                    currencyId),
                    "Amount outside currency limits.");
        }

        final BankAccount bank = this.shared(accountID);
        if (bank != null) {
            final EconomyResultAdminTransfer result = this.module.bankService().adminSet(bank, currency, value,
                    "vault_set:" + pluginName);
            if (!result.success) {
                return fail(amount, bd(bank.getBalance(currency)), messageOf(result));
            }
            return ok(amount, bd(bank.getBalance(currency)));
        }

        final PlayerAccount account = this.account(accountID);
        final EconomyResultAdminTransfer result = this.module.service().adminSet(accountID, account.name(),
                currency, value, "vault_set:" + pluginName);
        if (!result.success) {
            return fail(amount, bd(account.getBalance(currency)), messageOf(result));
        }
        return ok(amount, bd(account.getBalance(currency)));
    }

    /* -------------------- withdraw / deposit -------------------- */

    @Override
    public @NotNull EconomyResponse withdraw(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final BigDecimal amount) {
        final Currency currency = this.primary();
        if (currency == null)
            return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.withdraw(pluginName, accountID, "global", currency.id(), amount);
    }

    @Override
    public @NotNull EconomyResponse withdraw(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String worldName, @NotNull final BigDecimal amount) {
        final Currency currency = this.primary();
        if (currency == null)
            return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.withdraw(pluginName, accountID, worldName, currency.id(), amount);
    }

    @Override
    public @NotNull EconomyResponse withdraw(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String worldName, @NotNull final String currency, @NotNull final BigDecimal amount) {
        final Currency c = this.currency(currency);
        if (c == null)
            return fail(amount, BigDecimal.ZERO, "Unknown currency.");
        if (!c.isUsable())
            return fail(amount, this.balance(pluginName, accountID, worldName, currency), "Currency is disabled.");
        if (isNegative(amount))
            return fail(amount, this.balance(pluginName, accountID, worldName, currency), "Negative amount.");
        final double value = dbl(amount);
        if (value == 0D)
            return ok(BigDecimal.ZERO, this.balance(pluginName, accountID, worldName, currency));

        final BankAccount bank = this.shared(accountID);
        if (bank != null) {
            final EconomyResultAdminTransfer result = this.module.bankService().vaultBankWithdraw(bank, c, value,
                    "vault_withdraw:" + pluginName);
            if (!result.success) {
                return fail(amount, bd(bank.getBalance(c)), messageOf(result));
            }
            return ok(amount, bd(bank.getBalance(c)));
        }

        final PlayerAccount account = this.account(accountID);
        final EconomyResultAdminTransfer result = this.module.service().externalWithdraw(accountID, account.name(),
                c, value, "vault_withdraw:" + pluginName);
        if (!result.success) {
            return fail(amount, bd(account.getBalance(c)), messageOf(result));
        }
        return ok(amount, bd(account.getBalance(c)));
    }

    @Override
    public @NotNull EconomyResponse deposit(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final BigDecimal amount) {
        final Currency currency = this.primary();
        if (currency == null)
            return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.deposit(pluginName, accountID, "global", currency.id(), amount);
    }

    @Override
    public @NotNull EconomyResponse deposit(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String worldName, @NotNull final BigDecimal amount) {
        final Currency currency = this.primary();
        if (currency == null)
            return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.deposit(pluginName, accountID, worldName, currency.id(), amount);
    }

    @Override
    public @NotNull EconomyResponse deposit(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String worldName, @NotNull final String currency, @NotNull final BigDecimal amount) {
        final Currency c = this.currency(currency);
        if (c == null)
            return fail(amount, BigDecimal.ZERO, "Unknown currency.");
        if (!c.isUsable())
            return fail(amount, this.balance(pluginName, accountID, worldName, currency), "Currency is disabled.");
        if (isNegative(amount))
            return fail(amount, this.balance(pluginName, accountID, worldName, currency), "Negative amount.");
        final double value = dbl(amount);
        if (value == 0D)
            return ok(BigDecimal.ZERO, this.balance(pluginName, accountID, worldName, currency));

        final BankAccount bank = this.shared(accountID);
        if (bank != null) {
            final EconomyResultAdminTransfer result = this.module.bankService().vaultBankDeposit(bank, c, value,
                    "vault_deposit:" + pluginName);
            if (!result.success) {
                return fail(amount, bd(bank.getBalance(c)), messageOf(result));
            }
            return ok(amount, bd(bank.getBalance(c)));
        }

        final PlayerAccount account = this.account(accountID);
        final EconomyResultAdminTransfer result = this.module.service().externalDeposit(accountID, account.name(),
                c, value, TransactionType.DEPOSIT, "vault_deposit:" + pluginName);
        if (!result.success) {
            return fail(amount, bd(account.getBalance(c)), messageOf(result));
        }
        return ok(amount, bd(account.getBalance(c)));
    }

    /* -------------------- shared accounts -------------------- */

    @Override
    public boolean createSharedAccount(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final String name,
            @NotNull final UUID owner) {
        if (this.shared(accountID) != null)
            return false;
        final PlayerAccount ownerAccount = this.account(owner);
        final BankAccount bank = this.module.bankService().createBankWithId(this.bankId(accountID),
                name == null || name.isBlank() ? accountID.toString() : name, owner, ownerAccount.name(),
                BankAccount.Type.PERSONAL);
        return bank != null;
    }

    public List<UUID> accountsWithAccessTo(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final AccountPermission... permissions) {
        if (permissions == null || permissions.length == 0)
            return Collections.unmodifiableList(new ArrayList<>());
        final List<UUID> result = new ArrayList<>();
        for (final BankAccount bank : this.module.dataManager().getBanks().values()) {
            if (!this.matchesShared(bank))
                continue;
            boolean hasAll = true;
            for (final AccountPermission permission : permissions) {
                if (!this.hasAccountPermission(pluginName, this.sharedUuid(bank), accountID, permission)) {
                    hasAll = false;
                    break;
                }
            }
            if (hasAll)
                result.add(this.sharedUuid(bank));
        }
        return result;
    }

    @Override
    public boolean isAccountOwner(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final UUID uuid) {
        final BankAccount bank = this.shared(accountID);
        return bank != null && bank.isOwner(uuid);
    }

    @Override
    public boolean setOwner(@NotNull final String pluginName, @NotNull final UUID accountID, @NotNull final UUID uuid) {
        final BankAccount bank = this.shared(accountID);
        if (bank == null)
            return false;
        bank.setOwner(uuid);
        this.module.dataManager().saveBank(bank);
        return true;
    }

    @Override
    public boolean isAccountMember(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final UUID uuid) {
        final BankAccount bank = this.shared(accountID);
        return bank != null && bank.members().containsKey(uuid);
    }

    @Override
    public boolean addAccountMember(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final UUID uuid) {
        final BankAccount bank = this.shared(accountID);
        if (bank == null)
            return false;
        if (bank.members().containsKey(uuid))
            return true;
        bank.setMember(uuid, Role.MEMBER);
        this.module.dataManager().saveBank(bank);
        return true;
    }

    @Override
    public boolean addAccountMember(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final UUID uuid,
            @NotNull final AccountPermission... initialPermissions) {
        final BankAccount bank = this.shared(accountID);
        if (bank == null)
            return false;
        if (!bank.members().containsKey(uuid)) {
            bank.setMember(uuid, Role.MEMBER);
        }
        if (initialPermissions != null) {
            for (final AccountPermission permission : initialPermissions) {
                final BankPerm perm = this.mapPermission(permission);
                if (perm != null)
                    bank.setPerm(uuid, perm, true);
                if (permission == AccountPermission.OWNER)
                    bank.setOwner(uuid);
            }
        }
        this.module.dataManager().saveBank(bank);
        return true;
    }

    @Override
    public boolean removeAccountMember(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final UUID uuid) {
        final BankAccount bank = this.shared(accountID);
        if (bank == null)
            return false;
        if (bank.isOwner(uuid))
            return false;
        bank.removeMember(uuid);
        this.module.dataManager().saveBank(bank);
        return true;
    }

    @Override
    public boolean hasAccountPermission(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final UUID uuid,
            @NotNull final AccountPermission permission) {
        final BankAccount bank = this.shared(accountID);
        if (bank == null)
            return false;
        if (permission == AccountPermission.OWNER)
            return bank.isOwner(uuid);
        if (permission == AccountPermission.DELETE)
            return bank.isOwner(uuid) || bank.hasPerm(uuid, BankPerm.MANAGE_SETTINGS);

        final BankPerm mapped = this.mapPermission(permission);
        if (mapped != null)
            return bank.hasPerm(uuid, mapped);

        // Reasonable fallbacks for permissions without a direct BankPerm equivalent.
        return switch (permission) {
            case BALANCE -> bank.members().containsKey(uuid);
            case TRANSFER_OWNERSHIP -> bank.isOwner(uuid);
            case INVITE_MEMBER -> bank.canInvite(uuid);
            case REMOVE_MEMBER -> bank.hasPerm(uuid, BankPerm.MANAGE_MEMBERS);
            case CHANGE_MEMBER_PERMISSION -> bank.hasPerm(uuid, BankPerm.MANAGE_ROLES);
            default -> false;
        };
    }

    @Override
    public boolean updateAccountPermission(@NotNull final String pluginName, @NotNull final UUID accountID,
            @NotNull final UUID uuid,
            @NotNull final AccountPermission permission, final boolean value) {
        final BankAccount bank = this.shared(accountID);
        if (bank == null)
            return false;

        if (permission == AccountPermission.OWNER) {
            if (value) {
                bank.setOwner(uuid);
                this.module.dataManager().saveBank(bank);
                return true;
            }
            return false;
        }

        BankPerm mapped = this.mapPermission(permission);
        if (mapped == null) {
            mapped = switch (permission) {
                case INVITE_MEMBER -> BankPerm.INVITE;
                case REMOVE_MEMBER -> BankPerm.MANAGE_MEMBERS;
                case CHANGE_MEMBER_PERMISSION -> BankPerm.MANAGE_ROLES;
                case TRANSFER_OWNERSHIP, DELETE -> BankPerm.MANAGE_SETTINGS;
                case BALANCE -> BankPerm.VIEW_BALANCE;
                default -> null;
            };
        }
        if (mapped == null)
            return false;

        if (!bank.members().containsKey(uuid)) {
            bank.setMember(uuid, Role.MEMBER);
        }
        bank.setPerm(uuid, mapped, value);
        this.module.dataManager().saveBank(bank);
        return true;
    }

    private BankPerm mapPermission(final AccountPermission permission) {
        if (permission == null)
            return null;
        return switch (permission) {
            case DEPOSIT -> BankPerm.DEPOSIT;
            case WITHDRAW -> BankPerm.WITHDRAW;
            case BALANCE -> BankPerm.VIEW_BALANCE;
            case INVITE_MEMBER -> BankPerm.INVITE;
            case REMOVE_MEMBER -> BankPerm.MANAGE_MEMBERS;
            case CHANGE_MEMBER_PERMISSION -> BankPerm.MANAGE_ROLES;
            case DELETE -> BankPerm.MANAGE_SETTINGS;
            case TRANSFER_OWNERSHIP -> BankPerm.MANAGE_SETTINGS;
            case OWNER -> null;
        };
    }

    private boolean matchesShared(final BankAccount bank) {
        // Shared Vault accounts are keyed directly by their Vault account id,
        // so the old "vu2-" string namespace no longer applies.
        return bank != null;
    }

    private UUID sharedUuid(final BankAccount bank) {
        return bank.id();
    }
}
