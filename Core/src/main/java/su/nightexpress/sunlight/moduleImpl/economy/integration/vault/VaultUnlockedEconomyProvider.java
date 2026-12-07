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
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;

import java.math.BigDecimal;
import java.util.*;

public class VaultUnlockedEconomyProvider implements Economy {

    private final EconomyModule module;

    public VaultUnlockedEconomyProvider(EconomyModule module) {
        this.module = module;
    }

    /* -------------------- helpers -------------------- */

    private Currency primary() {
        Currency currency = this.module.dataManager().getPrimaryCurrency();
        if (currency == null) {
            currency = this.module.dataManager().getCurrencies().values().stream().findFirst().orElse(null);
        }
        return currency;
    }

    private Currency currency(String currencyId) {
        if (currencyId == null || currencyId.isBlank()) return this.primary();
        Currency currency = this.module.dataManager().getCurrency(currencyId.toLowerCase(Locale.ROOT));
        if (currency != null) return currency;
        // Try by name/symbol as a fallback for compatibility.
        for (Currency other : this.module.dataManager().getCurrencies().values()) {
            if (other.getId().equalsIgnoreCase(currencyId) || other.getName().equalsIgnoreCase(currencyId)) {
                return other;
            }
        }
        return null;
    }

    private EconomyAccount account(UUID accountId) {
        return this.account(accountId, null);
    }

    private EconomyAccount account(UUID accountId, String name) {
        String accountName = (name != null && !name.isBlank()) ? name : accountId.toString();
        EconomyAccount account = this.module.dataManager().getOrCreateAccount(accountId, accountName);
        if (name != null && !name.isBlank() && !name.equals(account.getOwnerName())) {
            account.setOwnerName(name);
            account.markDirty();
        }
        return account;
    }

    private static EconomyResponse ok(BigDecimal amount, BigDecimal balance) {
        return new EconomyResponse(amount, balance, ResponseType.SUCCESS, "");
    }

    private static EconomyResponse fail(BigDecimal amount, BigDecimal balance, String message) {
        return new EconomyResponse(amount, balance, ResponseType.FAILURE, message == null ? "" : message);
    }

    private static EconomyResponse notImplemented() {
        return new EconomyResponse(BigDecimal.ZERO, BigDecimal.ZERO, ResponseType.NOT_IMPLEMENTED, "Not implemented by SunLight Economy.");
    }

    private static BigDecimal bd(double value) {
        return BigDecimal.valueOf(value);
    }

    private static double dbl(BigDecimal value) {
        return value == null ? 0D : value.doubleValue();
    }

    private static boolean isNegative(BigDecimal amount) {
        return amount == null || amount.signum() < 0;
    }

    private String bankId(UUID accountId) {
        return ("vu2-" + accountId).toLowerCase(Locale.ROOT);
    }

    private BankAccount shared(UUID accountId) {
        BankAccount bank = this.module.dataManager().getBanks().get(this.bankId(accountId));
        if (bank != null) return bank;
        // Also allow lookup by raw uuid string for compatibility.
        return this.module.dataManager().getBanks().get(accountId.toString().toLowerCase(Locale.ROOT));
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
    public int fractionalDigits(@NotNull String pluginName) {
        Currency currency = this.primary();
        return currency != null && currency.isDecimals() ? 2 : 0;
    }

    @Override
    public int fractionalDigits(@NotNull String pluginName, @NotNull String currency) {
        Currency c = this.currency(currency);
        return c != null && c.isDecimals() ? 2 : 0;
    }

    @Override
    public @NotNull String format(@NotNull BigDecimal amount) {
        return this.format("SunLight", amount);
    }

    @Override
    public @NotNull String format(@NotNull String pluginName, @NotNull BigDecimal amount) {
        Currency currency = this.primary();
        return currency == null ? amount.toPlainString() : currency.format(dbl(amount));
    }

    @Override
    public @NotNull String format(@NotNull BigDecimal amount, @NotNull String currency) {
        return this.format("SunLight", amount, currency);
    }

    @Override
    public @NotNull String format(@NotNull String pluginName, @NotNull BigDecimal amount, @NotNull String currency) {
        Currency c = this.currency(currency);
        return c == null ? amount.toPlainString() : c.format(dbl(amount));
    }

    @Override
    public boolean hasCurrency(@NotNull String currency) {
        return this.currency(currency) != null;
    }

    @Override
    public @NotNull String getDefaultCurrency(@NotNull String pluginName) {
        Currency currency = this.primary();
        return currency == null ? "" : currency.getId();
    }

    @Override
    public @NotNull String defaultCurrencyNamePlural(@NotNull String pluginName) {
        Currency currency = this.primary();
        return currency == null ? "" : currency.getNamePlural();
    }

    @Override
    public @NotNull String defaultCurrencyNameSingular(@NotNull String pluginName) {
        Currency currency = this.primary();
        return currency == null ? "" : currency.getName();
    }

    @Override
    public @NotNull Collection<String> currencies() {
        List<String> ids = new ArrayList<>();
        for (Currency currency : this.module.dataManager().getCurrencies().values()) {
            ids.add(currency.getId());
        }
        return ids;
    }

    /* -------------------- accounts -------------------- */

    @Override
    public boolean createAccount(@NotNull UUID accountID, @NotNull String name) {
        this.account(accountID, name);
        return true;
    }

    @Override
    public boolean createAccount(@NotNull UUID accountID, @NotNull String name, boolean player) {
        this.account(accountID, name);
        return true;
    }

    @Override
    public boolean createAccount(@NotNull UUID accountID, @NotNull String name, @NotNull String worldName) {
        this.account(accountID, name);
        return true;
    }

    @Override
    public boolean createAccount(@NotNull UUID accountID, @NotNull String name, @NotNull String worldName, boolean player) {
        this.account(accountID, name);
        return true;
    }

    @Override
    public @NotNull Map<UUID, String> getUUIDNameMap() {
        Map<UUID, String> map = new HashMap<>();
        for (EconomyAccount account : this.module.dataManager().getAccounts().values()) {
            map.put(account.getOwnerId(), account.getOwnerName());
        }
        return map;
    }

    @Override
    public Optional<String> getAccountName(@NotNull UUID accountID) {
        EconomyAccount account = this.module.dataManager().getAccounts().get(accountID);
        if (account == null) {
            BankAccount bank = this.shared(accountID);
            if (bank != null) return Optional.ofNullable(bank.getName());
            return Optional.empty();
        }
        return Optional.ofNullable(account.getOwnerName());
    }

    @Override
    public boolean hasAccount(@NotNull UUID accountID) {
        return this.module.dataManager().getAccounts().containsKey(accountID) || this.shared(accountID) != null;
    }

    @Override
    public boolean hasAccount(@NotNull UUID accountID, @NotNull String worldName) {
        return this.hasAccount(accountID);
    }

    @Override
    public boolean renameAccount(@NotNull UUID accountID, @NotNull String name) {
        return this.renameAccount("SunLight", accountID, name);
    }

    @Override
    public boolean renameAccount(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String name) {
        EconomyAccount account = this.module.dataManager().getAccounts().get(accountID);
        if (account != null) {
            account.setOwnerName(name);
            this.module.dataManager().saveAccount(account);
            return true;
        }
        BankAccount bank = this.shared(accountID);
        if (bank != null) {
            bank.setName(name);
            this.module.dataManager().saveBank(bank);
            return true;
        }
        return false;
    }

    @Override
    public boolean deleteAccount(@NotNull String pluginName, @NotNull UUID accountID) {
        EconomyAccount account = this.module.dataManager().getAccounts().remove(accountID);
        if (account != null) {
            this.module.dataManager().deleteAccount(account);
            return true;
        }
        BankAccount bank = this.shared(accountID);
        if (bank != null) {
            this.module.dataManager().getBanks().remove(bank.getId());
            this.module.dataManager().deleteBank(bank);
            return true;
        }
        return false;
    }

    /* -------------------- balances -------------------- */

    @Override
    public boolean accountSupportsCurrency(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String currency) {
        return this.currency(currency) != null;
    }

    @Override
    public boolean accountSupportsCurrency(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String currency, @NotNull String world) {
        return this.accountSupportsCurrency(pluginName, accountID, currency);
    }

    @Override
    public @NotNull BigDecimal getBalance(@NotNull String pluginName, @NotNull UUID accountID) {
        Currency currency = this.primary();
        if (currency == null) return BigDecimal.ZERO;
        return this.balance(pluginName, accountID, "global", currency.getId());
    }

    @Override
    public @NotNull BigDecimal getBalance(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String world) {
        Currency currency = this.primary();
        if (currency == null) return BigDecimal.ZERO;
        return this.balance(pluginName, accountID, world, currency.getId());
    }

    @Override
    public @NotNull BigDecimal getBalance(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String world, @NotNull String currency) {
        return this.balance(pluginName, accountID, world, currency);
    }

    @Override
    public @NotNull BigDecimal balance(@NotNull String pluginName, @NotNull UUID accountID) {
        Currency currency = this.primary();
        if (currency == null) return BigDecimal.ZERO;
        return this.balance(pluginName, accountID, "global", currency.getId());
    }

    @Override
    public @NotNull BigDecimal balance(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String world) {
        Currency currency = this.primary();
        if (currency == null) return BigDecimal.ZERO;
        return this.balance(pluginName, accountID, world, currency.getId());
    }

    @Override
    public @NotNull BigDecimal balance(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String world, @NotNull String currency) {
        Currency c = this.currency(currency);
        if (c == null) return BigDecimal.ZERO;
        BankAccount bank = this.shared(accountID);
        if (bank != null) return bd(bank.getBalance(c.getId()));
        EconomyAccount account = this.account(accountID);
        return bd(account.getBalance(c.getId()));
    }

    @Override
    public boolean has(@NotNull String pluginName, @NotNull UUID accountID, @NotNull BigDecimal amount) {
        Currency currency = this.primary();
        return currency != null && this.has(pluginName, accountID, "global", currency.getId(), amount);
    }

    @Override
    public boolean has(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String worldName, @NotNull BigDecimal amount) {
        Currency currency = this.primary();
        return currency != null && this.has(pluginName, accountID, worldName, currency.getId(), amount);
    }

    @Override
    public boolean has(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String worldName, @NotNull String currency, @NotNull BigDecimal amount) {
        if (isNegative(amount)) return false;
        return this.balance(pluginName, accountID, worldName, currency).compareTo(amount) >= 0;
    }

    @Override
    public @NotNull EconomyResponse set(@NotNull String pluginName, @NotNull UUID accountID, @NotNull BigDecimal amount) {
        Currency currency = this.primary();
        if (currency == null) return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.set(pluginName, accountID, "global", currency.getId(), amount);
    }

    @Override
    public @NotNull EconomyResponse set(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String worldName, @NotNull BigDecimal amount) {
        Currency currency = this.primary();
        if (currency == null) return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.set(pluginName, accountID, worldName, currency.getId(), amount);
    }

    @Override
    public @NotNull EconomyResponse set(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String worldName, @NotNull String currency, @NotNull BigDecimal amount) {
        Currency c = this.currency(currency);
        if (c == null) return fail(amount, BigDecimal.ZERO, "Unknown currency.");
        if (isNegative(amount)) return fail(amount, this.balance(pluginName, accountID, worldName, currency), "Negative amount.");
        double value = dbl(amount);
        if (value < c.getMinBalance() || value > c.getMaxBalance()) {
            return fail(amount, this.balance(pluginName, accountID, worldName, currency), "Amount outside currency limits.");
        }

        BankAccount bank = this.shared(accountID);
        if (bank != null) {
            bank.setBalance(c.getId(), c.normalize(value));
            this.module.dataManager().saveBank(bank);
            return ok(amount, bd(bank.getBalance(c.getId())));
        }

        EconomyAccount account = this.account(accountID);
        account.setBalance(c.getId(), c.normalize(value));
        this.module.dataManager().saveAccount(account);
        return ok(amount, bd(account.getBalance(c.getId())));
    }

    /* -------------------- withdraw / deposit -------------------- */

    @Override
    public @NotNull EconomyResponse withdraw(@NotNull String pluginName, @NotNull UUID accountID, @NotNull BigDecimal amount) {
        Currency currency = this.primary();
        if (currency == null) return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.withdraw(pluginName, accountID, "global", currency.getId(), amount);
    }

    @Override
    public @NotNull EconomyResponse withdraw(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String worldName, @NotNull BigDecimal amount) {
        Currency currency = this.primary();
        if (currency == null) return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.withdraw(pluginName, accountID, worldName, currency.getId(), amount);
    }

    @Override
    public @NotNull EconomyResponse withdraw(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String worldName, @NotNull String currency, @NotNull BigDecimal amount) {
        Currency c = this.currency(currency);
        if (c == null) return fail(amount, BigDecimal.ZERO, "Unknown currency.");
        if (isNegative(amount)) return fail(amount, this.balance(pluginName, accountID, worldName, currency), "Negative amount.");
        double value = dbl(amount);
        if (value == 0D) return ok(BigDecimal.ZERO, this.balance(pluginName, accountID, worldName, currency));

        BankAccount bank = this.shared(accountID);
        if (bank != null) {
            double balance = bank.getBalance(c.getId());
            if (balance < value) return fail(amount, bd(balance), "Insufficient funds.");
            double next = balance - value;
            if (next < c.getMinBalance()) return fail(amount, bd(balance), "Below minimum balance.");
            bank.setBalance(c.getId(), c.normalize(next));
            this.module.dataManager().saveBank(bank);
            return ok(amount, bd(bank.getBalance(c.getId())));
        }

        EconomyAccount account = this.account(accountID);
        double balance = account.getBalance(c.getId());
        if (balance < value) return fail(amount, bd(balance), "Insufficient funds.");
        if (!account.withdraw(c.getId(), value, c)) {
            return fail(amount, bd(account.getBalance(c.getId())), "Withdrawal failed.");
        }
        this.module.dataManager().saveAccount(account);
        return ok(amount, bd(account.getBalance(c.getId())));
    }

    @Override
    public @NotNull EconomyResponse deposit(@NotNull String pluginName, @NotNull UUID accountID, @NotNull BigDecimal amount) {
        Currency currency = this.primary();
        if (currency == null) return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.deposit(pluginName, accountID, "global", currency.getId(), amount);
    }

    @Override
    public @NotNull EconomyResponse deposit(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String worldName, @NotNull BigDecimal amount) {
        Currency currency = this.primary();
        if (currency == null) return fail(amount, BigDecimal.ZERO, "No currency configured.");
        return this.deposit(pluginName, accountID, worldName, currency.getId(), amount);
    }

    @Override
    public @NotNull EconomyResponse deposit(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String worldName, @NotNull String currency, @NotNull BigDecimal amount) {
        Currency c = this.currency(currency);
        if (c == null) return fail(amount, BigDecimal.ZERO, "Unknown currency.");
        if (isNegative(amount)) return fail(amount, this.balance(pluginName, accountID, worldName, currency), "Negative amount.");
        double value = dbl(amount);
        if (value == 0D) return ok(BigDecimal.ZERO, this.balance(pluginName, accountID, worldName, currency));

        BankAccount bank = this.shared(accountID);
        if (bank != null) {
            double balance = bank.getBalance(c.getId());
            double next = balance + value;
            if (next > c.getMaxBalance()) return fail(amount, bd(balance), "Exceeds maximum balance.");
            bank.setBalance(c.getId(), c.normalize(next));
            this.module.dataManager().saveBank(bank);
            return ok(amount, bd(bank.getBalance(c.getId())));
        }

        EconomyAccount account = this.account(accountID);
        if (!account.deposit(c.getId(), value, c)) {
            return fail(amount, bd(account.getBalance(c.getId())), "Deposit failed.");
        }
        this.module.dataManager().saveAccount(account);
        return ok(amount, bd(account.getBalance(c.getId())));
    }

    /* -------------------- shared accounts -------------------- */

    @Override
    public boolean createSharedAccount(@NotNull String pluginName, @NotNull UUID accountID, @NotNull String name, @NotNull UUID owner) {
        if (this.shared(accountID) != null) return false;
        BankAccount bank = new BankAccount(this.bankId(accountID), name == null || name.isBlank() ? accountID.toString() : name, owner);
        this.module.dataManager().getBanks().put(bank.getId(), bank);
        this.module.dataManager().saveBank(bank);
        // Ensure owner account exists for name resolution.
        this.account(owner);
        return true;
    }

    public List<UUID> accountsWithAccessTo(@NotNull String pluginName, @NotNull UUID accountID, @NotNull AccountPermission... permissions) {
        if (permissions == null || permissions.length == 0) return Collections.unmodifiableList(new ArrayList<>());
        List<UUID> result = new ArrayList<>();
        for (BankAccount bank : this.module.dataManager().getBanks().values()) {
            if (!this.matchesShared(bank)) continue;
            boolean hasAll = true;
            for (AccountPermission permission : permissions) {
                if (!this.hasAccountPermission(pluginName, this.sharedUuid(bank), accountID, permission)) {
                    hasAll = false;
                    break;
                }
            }
            if (hasAll) result.add(this.sharedUuid(bank));
        }
        return result;
    }

    @Override
    public boolean isAccountOwner(@NotNull String pluginName, @NotNull UUID accountID, @NotNull UUID uuid) {
        BankAccount bank = this.shared(accountID);
        return bank != null && bank.isOwner(uuid);
    }

    @Override
    public boolean setOwner(@NotNull String pluginName, @NotNull UUID accountID, @NotNull UUID uuid) {
        BankAccount bank = this.shared(accountID);
        if (bank == null) return false;
        bank.setOwnerId(uuid);
        this.module.dataManager().saveBank(bank);
        return true;
    }

    @Override
    public boolean isAccountMember(@NotNull String pluginName, @NotNull UUID accountID, @NotNull UUID uuid) {
        BankAccount bank = this.shared(accountID);
        return bank != null && bank.getMembers().containsKey(uuid);
    }

    @Override
    public boolean addAccountMember(@NotNull String pluginName, @NotNull UUID accountID, @NotNull UUID uuid) {
        BankAccount bank = this.shared(accountID);
        if (bank == null) return false;
        if (bank.getMembers().containsKey(uuid)) return true;
        bank.setMember(uuid, BankAccount.Role.MEMBER);
        this.module.dataManager().saveBank(bank);
        return true;
    }

    @Override
    public boolean addAccountMember(@NotNull String pluginName, @NotNull UUID accountID, @NotNull UUID uuid, @NotNull AccountPermission... initialPermissions) {
        BankAccount bank = this.shared(accountID);
        if (bank == null) return false;
        if (!bank.getMembers().containsKey(uuid)) {
            bank.setMember(uuid, BankAccount.Role.MEMBER);
        }
        if (initialPermissions != null) {
            for (AccountPermission permission : initialPermissions) {
                BankPerm perm = this.mapPermission(permission);
                if (perm != null) bank.setPerm(uuid, perm, true);
                if (permission == AccountPermission.OWNER) bank.setOwnerId(uuid);
            }
        }
        this.module.dataManager().saveBank(bank);
        return true;
    }

    @Override
    public boolean removeAccountMember(@NotNull String pluginName, @NotNull UUID accountID, @NotNull UUID uuid) {
        BankAccount bank = this.shared(accountID);
        if (bank == null) return false;
        if (bank.isOwner(uuid)) return false;
        bank.removeMember(uuid);
        this.module.dataManager().saveBank(bank);
        return true;
    }

    @Override
    public boolean hasAccountPermission(@NotNull String pluginName, @NotNull UUID accountID, @NotNull UUID uuid, @NotNull AccountPermission permission) {
        BankAccount bank = this.shared(accountID);
        if (bank == null) return false;
        if (permission == AccountPermission.OWNER) return bank.isOwner(uuid);
        if (permission == AccountPermission.DELETE) return bank.isOwner(uuid) || bank.hasPerm(uuid, BankPerm.MANAGE_SETTINGS);

        BankPerm mapped = this.mapPermission(permission);
        if (mapped != null) return bank.hasPerm(uuid, mapped);

        // Reasonable fallbacks for permissions without a direct BankPerm equivalent.
        return switch (permission) {
            case BALANCE -> bank.getMembers().containsKey(uuid);
            case TRANSFER_OWNERSHIP -> bank.isOwner(uuid);
            case INVITE_MEMBER -> bank.canInvite(uuid);
            case REMOVE_MEMBER -> bank.hasPerm(uuid, BankPerm.MANAGE_MEMBERS);
            case CHANGE_MEMBER_PERMISSION -> bank.hasPerm(uuid, BankPerm.MANAGE_ROLES);
            default -> false;
        };
    }

    @Override
    public boolean updateAccountPermission(@NotNull String pluginName, @NotNull UUID accountID, @NotNull UUID uuid, @NotNull AccountPermission permission, boolean value) {
        BankAccount bank = this.shared(accountID);
        if (bank == null) return false;

        if (permission == AccountPermission.OWNER) {
            if (value) {
                bank.setOwnerId(uuid);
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
        if (mapped == null) return false;

        if (!bank.getMembers().containsKey(uuid)) {
            bank.setMember(uuid, BankAccount.Role.MEMBER);
        }
        bank.setPerm(uuid, mapped, value);
        this.module.dataManager().saveBank(bank);
        return true;
    }

    private BankPerm mapPermission(AccountPermission permission) {
        if (permission == null) return null;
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

    private boolean matchesShared(BankAccount bank) {
        return bank.getId().startsWith("vu2-");
    }

    private UUID sharedUuid(BankAccount bank) {
        String id = bank.getId();
        if (id.startsWith("vu2-")) {
            id = id.substring(4);
        }
        try {
            return UUID.fromString(id);
        }
        catch (IllegalArgumentException exception) {
            return UUID.nameUUIDFromBytes(bank.getId().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }
}
