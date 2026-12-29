package su.nightexpress.sunlight.moduleImpl.economy.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomySettings;
import su.nightexpress.sunlight.moduleImpl.economy.data.EconomyDataManager;
import su.nightexpress.sunlight.moduleImpl.economy.event.AbstractEconomyTransactionEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyAdminEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyBankDepositEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyBankWithdrawEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomySalaryEvent;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest.BankWithdrawalStatus;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultAdminTransfer;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultBankPlayerTransfer;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm.Role;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationBankPlayerTransferPending;
import su.nightexpress.sunlight.utils.Utils;

public class BankService {
    private final EconomyModule module;
    private final EconomySettings settings;
    private final EconomyDataManager dataManager;

    public BankService(final EconomyModule module) {
        this.module = module;
        this.settings = module.settings();
        this.dataManager = module.dataManager();
    }

    public void persistBank(final BankAccount bank) {
        if (bank != null) {
            dataManager.saveBank(bank);
        }
    }

    public void processBankInterest() {
        for (final BankAccount bank : dataManager.getBanks().values()) {
            if (bank == null) {
                continue;
            }
            try {
                bank.processInterest(module);
            } catch (final Exception ex) {
                module.plugin().warn("[Economy] Bank interest failed for " + bank.id() + ": " + ex.getMessage());
            }
        }
    }

    public void processBankUpkeep() {
        for (final BankAccount bank : dataManager.getBanks().values()) {
            if (bank == null) {
                continue;
            }
            try {
                bank.processUpkeep(module);
            } catch (final Exception ex) {
                module.plugin().warn("[Economy] Bank upkeep failed for " + bank.id() + ": " + ex.getMessage());
            }
        }
    }

    public boolean applyBankSetting(final BankAccount bank, final String field, final BigDecimal value) {
        if (bank == null || field == null || value == null) {
            return false;
        }
        switch (field.toLowerCase(Locale.ROOT)) {
            case "upkeep_percent" ->
                bank.setUpkeepPercent(value.signum() < 0 ? BigDecimal.valueOf(-1) : value.min(BigDecimal.valueOf(100)));
            case "upkeep_cap" -> bank.setUpkeepCap(value.signum() < 0 ? BigDecimal.valueOf(-1) : value);
            case "interest_percent" -> bank.setInterestPercent(
                    value.signum() < 0 ? BigDecimal.valueOf(-1) : value.min(BigDecimal.valueOf(100)));
            case "interest_cap" -> bank.setInterestCap(value.signum() < 0 ? BigDecimal.valueOf(-1) : value);
            case "audit_cap" -> bank.setAuditCap(value.signum() < 0 ? -1 : Math.max(20, value.intValue()));
            case "salary_owner" -> bank.setSalaryAmount(Role.OWNER, value);
            case "salary_manager" -> bank.setSalaryAmount(Role.MANAGER, value);
            case "salary_member" -> bank.setSalaryAmount(Role.MEMBER, value);
            default -> {
                return false;
            }
        }
        dataManager.saveBank(bank);
        return true;
    }

    public BigDecimal effectiveSalaryAmount(final BankAccount bank, final BankPerm.Role role) {
        if (bank == null || role == null) {
            return BigDecimal.ZERO;
        }
        final BigDecimal override = bank.salaryAmount(role);
        if (override != null && override.signum() >= 0) {
            return override;
        }
        final BigDecimal roleAmount = settings.salaryRoleAmount(role);
        if (roleAmount == null || roleAmount.signum() < 0) {
            return BigDecimal.ZERO;
        }
        return roleAmount;
    }

    public boolean paySalaryFromBank(final BankAccount bank, final PlayerAccount account,
            final Currency currency, final BigDecimal amount, final String reason) {
        if (bank == null || account == null || currency == null || !currency.isUsable()
                || amount == null || amount.signum() <= 0) {
            return false;
        }
        return EconomyLocks.withLocks(account.id(), bank.id(), () -> {
            if (bank.isFrozen() || account.isFrozen()) {
                return false;
            }
            if (bank.getBalance(currency).compareTo(amount) < 0) {
                return false;
            }
            if (account.getBalance(currency).add(amount).compareTo(currency.maxBalance()) > 0) {
                return false;
            }
            if (!callEvent(new EconomySalaryEvent(
                    bank.id(), bank.name(), account.id(), account.name(), currency, amount, reason))) {
                return false;
            }
            bank.setBalance(currency, Utils.round2(bank.getBalance(currency).subtract(amount)));
            if (!account.deposit(currency, amount).success) {
                bank.setBalance(currency, Utils.round2(bank.getBalance(currency).add(amount)));
                return false;
            }
            final String safeReason = reason == null ? "" : reason;
            bank.addAudit("salary -" + currency.format(amount) + " to " + account.name()
                    + (safeReason.isBlank() ? "" : " (" + safeReason + ")"), settings.bankAuditCap());
            bank.markDirty();
            module.transactionLogger().recordSuccess(TransactionType.SALARY, bank, account,
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, amount, "Salary: " + safeReason);
            module.service().persistAccount(account);
            persistBank(bank);
            return true;
        });
    }

    private EconomyResultBankPlayerTransfer validateBankWithdraw(final PlayerAccount account, final BankAccount bank,
            final Currency currency,
            final BigDecimal gross, final boolean ignoreApproval) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_UNKNOWN_CURRENCY, account.id(),
                    account.name(), bank, currency, gross);
        }
        if (!currency.isBankWithdrawAllowed()) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_EXCHANGE_DISABLED, account.id(),
                    account.name(), bank, currency, gross);
        }
        if (account != null && account.isFrozen()) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_FROZEN, account.id(),
                    account.name(), bank, currency, gross);
        }
        if (bank.isFrozen()) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_BANK_FROZEN, account.id(),
                    account.name(), bank, currency, gross);
        }
        if (gross == null || gross.signum() <= 0) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INVALID_AMOUNT, account.id(),
                    account.name(), bank, currency, gross);
        }
        final BigDecimal settingsMin = settings.withdrawMinAmount();
        final BigDecimal currencyMin = currency.minWithdrawAmount();
        BigDecimal min = settingsMin == null ? BigDecimal.ZERO : settingsMin;
        if (currencyMin != null && currencyMin.signum() >= 0 && currencyMin.compareTo(min) > 0) {
            min = currencyMin;
        }
        if (gross.compareTo(min) < 0) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INVALID_AMOUNT, account.id(),
                    account.name(), bank, currency, gross);
        }
        BigDecimal max = settings.withdrawMaxAmount();
        final BigDecimal currencyMax = currency.maxWithdrawAmount();
        if (currencyMax != null && currencyMax.signum() >= 0) {
            max = (max == null || max.signum() < 0) ? currencyMax : max.min(currencyMax);
        }
        if (max != null && max.signum() >= 0 && gross.compareTo(max) > 0) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_LIMIT_EXCEEDED, account.id(),
                    account.name(), bank, currency, gross);
        }
        if (!bank.canWithdraw(account.id())) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_NO_PERMISSION, account.id(),
                    account.name(), bank, currency, gross);
        }
        if (!bank.canWithdrawAmount(account.id(), currency.id(), gross)) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_DAILY_LIMIT, account.id(),
                    account.name(), bank, currency, gross);
        }
        if (!ignoreApproval && bank.approvalThreshold() != null && bank.approvalThreshold().signum() >= 0
                && gross.compareTo(bank.approvalThreshold()) >= 0
                && !bank.canApprove(account.id())) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_APPROVAL, account.id(),
                    account.name(), bank, currency, gross);
        }
        return null;
    }

    public EconomyResultBankPlayerTransfer bankDeposit(final UUID actor, final String actorName,
            final BankAccount bank,
            final Currency currency,
            final BigDecimal gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_UNKNOWN_CURRENCY, actor, actorName,
                    bank, currency, gross);
        }
        if (!currency.isBankDepositAllowed()) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_EXCHANGE_DISABLED, actor, actorName,
                    bank, currency, gross);
        }
        if (bank.isFrozen()) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_BANK_FROZEN, actor, actorName, bank,
                    currency, gross);
        }
        if (gross.signum() <= 0) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                    bank,
                    currency, gross);
        }
        final BigDecimal minDeposit = currency.minDepositAmount();
        if (minDeposit != null && minDeposit.signum() >= 0 && gross.compareTo(minDeposit) < 0) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                    bank,
                    currency, gross);
        }
        final BigDecimal maxDeposit = currency.maxDepositAmount();
        if (maxDeposit != null && maxDeposit.signum() >= 0 && gross.compareTo(maxDeposit) > 0) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_LIMIT_EXCEEDED, actor, actorName,
                    bank,
                    currency, gross);
        }
        if (!bank.canDeposit(actor)) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_NO_PERMISSION, actor, actorName,
                    bank,
                    currency, gross);
        }
        if (!bank.canDepositAmount(currency.id(), gross)) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_DAILY_LIMIT, actor, actorName, bank,
                    currency, gross);
        }
        final PlayerAccount account = module.service().getAccount(actor);
        if (account.isFrozen()) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_FROZEN, actor, actorName, bank,
                    currency, gross);
        }
        final BigDecimal feeAmt = bypassFees ? BigDecimal.ZERO
                : module.service().fee(gross, currency.depositFeePercent(), BigDecimal.ZERO);
        final BigDecimal debit = Utils.round2(gross.add(feeAmt));
        final BigDecimal net = Utils.round2(gross);
        if (account.getBalance(currency).compareTo(debit) < 0) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName,
                    bank,
                    currency, gross);
        }
        if (bank.getBalance(currency).add(net).compareTo(currency.maxBalance()) > 0) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_MAX_BALANCE, actor, actorName, bank,
                    currency, gross);
        }
        if (module.service().needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationBankPlayerTransferPending p = module.confirmationService().createBankDeposit(account,
                    bank,
                    currency,
                    gross,
                    feeAmt, BigDecimal.ZERO, net,
                    () -> executeBankDeposit(actor, actorName, bank, currency, gross, feeAmt, net));
            return EconomyResultBankPlayerTransfer.confirmation(p);
        }
        return executeBankDeposit(actor, actorName, bank, currency, gross, feeAmt, net);
    }

    private EconomyResultBankPlayerTransfer executeBankDeposit(final UUID actor,
            final String actorName, final BankAccount bank,
            final Currency currency,
            final BigDecimal gross, final BigDecimal feeAmt, final BigDecimal net) {
        final PlayerAccount account = module.service().getAccount(actor);
        final EconomyResultBankPlayerTransfer result = EconomyLocks.withLocks(actor, bank.id(), () -> {
            if (currency == null || !currency.isUsable()) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_UNKNOWN_CURRENCY, actor, actorName,
                        bank, currency, gross, feeAmt, BigDecimal.ZERO, net);
            }
            if (!currency.isBankDepositAllowed()) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_EXCHANGE_DISABLED, actor, actorName,
                        bank, currency, gross, feeAmt, BigDecimal.ZERO, net);
            }
            if (account.isFrozen()) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_FROZEN, actor, actorName, bank,
                        currency, gross, feeAmt, BigDecimal.ZERO, net);
            }
            if (bank.isFrozen()) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_BANK_FROZEN, actor, actorName, bank,
                        currency, gross, feeAmt, BigDecimal.ZERO, net);
            }
            if (gross == null || gross.signum() <= 0) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                        bank, currency, gross, feeAmt, BigDecimal.ZERO, net);
            }
            if (!bank.canDeposit(actor)) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_NO_PERMISSION, actor, actorName,
                        bank, currency, gross, feeAmt, BigDecimal.ZERO, net);
            }
            if (!bank.canDepositAmount(currency.id(), gross)) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_DAILY_LIMIT, actor, actorName, bank,
                        currency, gross, feeAmt, BigDecimal.ZERO, net);
            }
            final BigDecimal minDeposit = currency.minDepositAmount();
            if (minDeposit != null && minDeposit.signum() >= 0 && gross.compareTo(minDeposit) < 0) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                        bank, currency, gross, feeAmt, BigDecimal.ZERO, net);
            }
            final BigDecimal maxDeposit = currency.maxDepositAmount();
            if (maxDeposit != null && maxDeposit.signum() >= 0 && gross.compareTo(maxDeposit) > 0) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_LIMIT_EXCEEDED, actor, actorName,
                        bank, currency, gross, feeAmt, BigDecimal.ZERO, net);
            }
            final BigDecimal safeFee = feeAmt == null ? BigDecimal.ZERO : feeAmt;
            final BigDecimal safeNet = net == null ? gross : net;
            final BigDecimal debit = Utils.round2(gross.add(safeFee));
            if (account.getBalance(currency).compareTo(debit) < 0) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName,
                        bank, currency, gross, safeFee, BigDecimal.ZERO, safeNet);
            }
            if (bank.getBalance(currency).add(safeNet).compareTo(currency.maxBalance()) > 0) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_MAX_BALANCE, actor, actorName, bank,
                        currency, gross, safeFee, BigDecimal.ZERO, safeNet);
            }

            if (!callEvent(new EconomyBankDepositEvent(
                    account.id(), account.name(), bank, currency, gross, safeFee, safeNet))) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_TRANSACTION_CANCELLED, actor,
                        actorName, bank, currency, gross, safeFee, BigDecimal.ZERO, safeNet);
            }
            if (!account.withdraw(currency, debit, true).success) {
                return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName,
                        bank,
                        currency, gross, safeFee, BigDecimal.ZERO, safeNet);
            }
            bank.setBalance(currency, Utils.round2(bank.getBalance(currency).add(safeNet)));
            bank.recordDeposit(actor, currency.id(), gross);
            bank.addAudit(account.name() + " deposited " + currency.format(safeNet), settings.bankAuditCap());
            bank.markDirty();
            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.BANK_DEPOSIT, account, bank,
                    currency, gross, safeFee, BigDecimal.ZERO, safeNet, "");
            module.service().persistAccount(account);
            persistBank(bank);
            return EconomyResultBankPlayerTransfer.successDeposit(
                    EconomyLang.BANK_DEPOSITED,
                    account,
                    bank, currency, gross,
                    safeFee, BigDecimal.ZERO, safeNet).withTransactionId(txId);
        });
        if (result.success && feeAmt != null && feeAmt.signum() > 0) {
            module.service().routeToTreasury(currency, feeAmt, "bank_deposit:" + bank.id());
        }
        return result;
    }

    public EconomyResultBankPlayerTransfer bankWithdraw(final UUID actor, final String actorName,
            final BankAccount bank,
            final Currency currency,
            final BigDecimal gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        final PlayerAccount account = module.service().getAccount(actor);
        final EconomyResultBankPlayerTransfer v = validateBankWithdraw(account, bank, currency, gross, true);
        if (v != null) {
            return v;
        }
        if (account.isFrozen()) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_FROZEN, actor, actorName,
                    bank, currency, gross);
        }
        final BigDecimal feeAmt = bypassFees ? BigDecimal.ZERO
                : module.service().fee(gross, currency.withdrawBankFeePercent(), BigDecimal.ZERO);
        final BigDecimal net = Utils.round2(gross.subtract(feeAmt));
        if (net.signum() < 0) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                    bank, currency, gross);
        }
        if (bank.getBalance(currency).compareTo(gross) < 0) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor,
                    actorName,
                    bank, currency, gross);
        }
        if (account.getBalance(currency).add(net).compareTo(currency.maxBalance()) > 0) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_MAX_BALANCE, actor, actorName,
                    bank, currency, gross);
        }

        final boolean needsApproval = bank.approvalThreshold() != null && bank.approvalThreshold().signum() >= 0
                && gross.compareTo(bank.approvalThreshold()) >= 0
                && !bank.canApprove(actor);
        if (needsApproval) {
            final BankWithdrawalRequest req = EconomyLocks.withLocks(account.id(), bank.id(), () -> {
                final EconomyResultBankPlayerTransfer v2 = validateBankWithdraw(account, bank, currency, gross, true);
                if (v2 != null) {
                    return null;
                }
                if (account.isFrozen()) {
                    return null;
                }
                if (bank.getBalance(currency).compareTo(gross) < 0) {
                    return null;
                }
                final String requestId = UUID.randomUUID().toString().substring(0, 8);
                final long now = System.currentTimeMillis();
                final long expires = now + Math.max(60, settings.confirmTimeoutSeconds()) * 1000L * 30L; // 30x confirm
                // timeout, min 30min
                final BankWithdrawalRequest created = new BankWithdrawalRequest(requestId, bank,
                        account,
                        currency,
                        Utils.round2(gross), Utils.round2(feeAmt), BigDecimal.ZERO, Utils.round2(net), now, expires);
                bank.addWithdrawalRequest(created);
                bank.addAudit(
                        account.name() + " requested withdrawal " + currency.format(gross) + " [" + requestId + "]",
                        settings.bankAuditCap());
                bank.markDirty();
                dataManager.saveBank(bank);
                return created;
            });
            if (req == null) {
                final EconomyResultBankPlayerTransfer v2 = validateBankWithdraw(account, bank, currency, gross, true);
                if (v2 != null) {
                    return v2;
                }
                if (account.isFrozen()) {
                    return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_FROZEN, actor, actorName,
                            bank, currency, gross);
                }
                return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor,
                        actorName, bank, currency, gross);
            }
            final String reqId = req.id();
            for (final Player p : Bukkit.getOnlinePlayers()) {
                if (bank.canApprove(p.getUniqueId()) || p.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
                    module.sendPrefixed(EconomyLang.BANK_APPROVAL_REQUESTED_NOTIFY, p, b -> b
                            .with("%bank%", bank::name)
                            .with("%player%", account::name)
                            .with("%request_id%", () -> reqId)
                            .with("%amount%", () -> currency.format(gross))
                            .with("%currency_name%", currency::name));
                }
            }
            return EconomyResultBankPlayerTransfer.pendingApproval(req.id(), account, bank, currency,
                    gross, feeAmt, BigDecimal.ZERO, net);
        }

        if (module.service().needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationBankPlayerTransferPending p = module.confirmationService().createBankWithdraw(account,
                    bank,
                    currency,
                    gross, feeAmt, BigDecimal.ZERO, net,
                    () -> executeBankWithdraw(account, bank, currency, gross, feeAmt, net, true));
            return EconomyResultBankPlayerTransfer.confirmation(p);
        }
        return executeBankWithdraw(account, bank, currency, gross, feeAmt, net, true);
    }

    private EconomyResultBankPlayerTransfer executeBankWithdraw(final PlayerAccount account,
            final BankAccount bank,
            final Currency currency,
            final BigDecimal gross, final BigDecimal feeAmt, final BigDecimal net, final boolean ignoreApproval) {
        final EconomyResultBankPlayerTransfer result = EconomyLocks.withLocks(account.id(), bank.id(), () -> {
            if (account.isFrozen()) {
                return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_FROZEN, account.id(), account.name(),
                        bank, currency, gross);
            }
            final EconomyResultBankPlayerTransfer v = validateBankWithdraw(account, bank, currency, gross, ignoreApproval);
            if (v != null) {
                return v;
            }
            if (bank.getBalance(currency).compareTo(gross) < 0) {
                return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INSUFFICIENT_FUNDS,
                        account.id(), account.name(),
                        bank, currency, gross);
            }
            if (!callEvent(new EconomyBankWithdrawEvent(
                    bank, account.id(), account.name(), currency, gross, feeAmt, net))) {
                return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                        account.id(), account.name(), bank, currency, gross, feeAmt, BigDecimal.ZERO, net);
            }
            bank.setBalance(currency, Utils.round2(bank.getBalance(currency).subtract(gross)));
            if (!account.deposit(currency, net).success) {
                bank.setBalance(currency, Utils.round2(bank.getBalance(currency).add(gross)));
                return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_MAX_BALANCE, account.id(),
                        account.name(),
                        bank, currency, gross);
            }

            bank.recordWithdraw(account.id(), currency.id(), gross);
            bank.addAudit(account.name() + " withdrew " + currency.format(gross), settings.bankAuditCap());
            bank.markDirty();
            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.BANK_WITHDRAW, account, bank,
                    currency, gross, feeAmt, BigDecimal.ZERO, net, "");
            module.service().persistAccount(account);
            persistBank(bank);
            return EconomyResultBankPlayerTransfer.successWithdraw(
                    EconomyLang.BANK_WITHDRAW_ALL,
                    account,
                    bank,
                    currency, gross,
                    feeAmt, BigDecimal.ZERO, net).withTransactionId(txId);
        });
        if (result.success && feeAmt != null && feeAmt.signum() > 0) {
            module.service().routeToTreasury(currency, feeAmt, "bank_withdraw:" + bank.id());
        }
        return result;
    }

    public EconomyResultBankPlayerTransfer approveBankWithdrawal(final UUID approverId,
            final String approverName,
            final BankAccount bank,
            final String requestId) {
        return this.approveBankWithdrawal(approverId, approverName, bank, requestId, false);
    }

    public EconomyResultBankPlayerTransfer approveBankWithdrawal(final UUID approverId,
            final String approverName,
            final BankAccount bank,
            final String requestId,
            final boolean bypassPermission) {
        final UUID actorId = EconomyLocks.withLock(bank.id(), () -> {
            bank.pruneExpired();
            return bank.getWithdrawalRequest(requestId).map(req -> req.account().id()).orElse(null);
        });
        if (actorId == null) {
            return EconomyLocks.withLock(bank.id(), () -> {
                bank.pruneExpired();
                final Optional<BankWithdrawalRequest> missing = bank.getWithdrawalRequest(requestId);
                return EconomyResultBankPlayerTransfer.failedRequest(EconomyLang.ERROR_NOT_FOUND, bank, missing.orElse(null));
            });
        }

        return EconomyLocks.withLocks(actorId, bank.id(), () -> {
            bank.pruneExpired();
            final Optional<BankWithdrawalRequest> opt = bank.getWithdrawalRequest(requestId);
            if (opt.isEmpty()) {
                return EconomyResultBankPlayerTransfer.failedRequest(EconomyLang.ERROR_NOT_FOUND, bank, null);
            }
            final BankWithdrawalRequest req = opt.get();
            if (!req.isPending()) {
                return EconomyResultBankPlayerTransfer.failedRequest(EconomyLang.ERROR_NOT_PENDING, bank, req);
            }
            if (!bypassPermission && !bank.canApprove(approverId)) {
                return EconomyResultBankPlayerTransfer.failedRequest(EconomyLang.ERROR_NO_PERMISSION, bank, req);
            }
            if (!req.currency().isUsable()) {
                return EconomyResultBankPlayerTransfer.failedRequest(EconomyLang.ERROR_UNKNOWN_CURRENCY, bank, req);
            }

            final EconomyResultBankPlayerTransfer res = executeBankWithdraw(req.account(), bank,
                    req.currency(), req.gross(),
                    req.fee(),
                    req.net(),
                    true);
            if (!res.success) {
                final BankWithdrawalRequest failed = req.withStatus(BankWithdrawalStatus.FAILED, approverId,
                        res.messageKey == null ? "failed" : res.messageKey.getPath());
                bank.updateWithdrawalRequest(failed);
                bank.addAudit("withdraw request " + req.id() + " failed: " + failed.note(), settings.bankAuditCap());
                dataManager.saveBank(bank);
                return res;
            }
            final BankWithdrawalRequest done = req.withStatus(BankWithdrawalStatus.EXECUTED, approverId, "approved");
            bank.updateWithdrawalRequest(done);
            bank.addAudit(approverName + " approved withdrawal request " + req.id(),
                    settings.bankAuditCap());
            dataManager.saveBank(bank);
            return EconomyResultBankPlayerTransfer
                    .successRequest(EconomyLang.BANK_APPROVAL_APPROVED, bank, req).withTransactionId(res.txId)
                    .withRequestId(req.id());
        });
    }

    public EconomyResultBankPlayerTransfer denyBankWithdrawal(final UUID approverId,
            final String approverName,
            final BankAccount bank,
            final String requestId, final String note) {
        return this.denyBankWithdrawal(approverId, approverName, bank, requestId, note, false);
    }

    public EconomyResultBankPlayerTransfer denyBankWithdrawal(final UUID approverId,
            final String approverName,
            final BankAccount bank,
            final String requestId, final String note,
            final boolean bypassPermission) {
        return EconomyLocks.withLock(bank.id(), () -> {
            bank.pruneExpired();
            final Optional<BankWithdrawalRequest> opt = bank.getWithdrawalRequest(requestId);
            if (opt.isEmpty()) {
                return EconomyResultBankPlayerTransfer
                        .failedWithdraw(EconomyLang.ERROR_NOT_FOUND, approverId, approverName, bank, null, BigDecimal.ZERO)
                        .withRequestId(requestId);
            }
            final BankWithdrawalRequest req = opt.get();
            if (!req.isPending()) {
                return EconomyResultBankPlayerTransfer.failedRequest(EconomyLang.ERROR_NOT_PENDING, bank, req);
            }
            if (!bypassPermission && !bank.canApprove(approverId)) {
                return EconomyResultBankPlayerTransfer.failedRequest(EconomyLang.ERROR_NO_PERMISSION, bank, req);
            }
            final BankWithdrawalRequest denied = req.withStatus(BankWithdrawalStatus.DENIED, approverId,
                    note == null ? "" : note);
            bank.updateWithdrawalRequest(denied);
            bank.addAudit(approverName + " denied withdrawal request " + req.id(), settings.bankAuditCap());
            dataManager.saveBank(bank);
            return EconomyResultBankPlayerTransfer.failedRequest(
                    EconomyLang.BANK_APPROVAL_DENIED, bank, req).withRequestId(req.id());
        });
    }

    public BankAccount primaryBank(final UUID uuid) {
        if (uuid == null) {
            return null;
        }
        final PlayerAccount account = module.service().getAccount(uuid);
        if (account != null && account.selectedBankId() != null) {
            final BankAccount bank = dataManager.getBanks().get(account.selectedBankId());
            if (bank != null && bank.members().containsKey(uuid)) {
                return bank;
            }
            account.setSelectedBankId(null);
            account.markDirty();
        }
        for (final BankAccount bank : dataManager.getBanks().values()) {
            if (bank.members().containsKey(uuid)) {
                return bank;
            }
        }
        return null;
    }

    public BankAccount primaryBank(final PlayerAccount account) {
        if (account == null) {
            return null;
        }
        if (account.selectedBankId() != null) {
            final BankAccount bank = dataManager.getBanks().get(account.selectedBankId());
            if (bank != null && bank.members().containsKey(account.id())) {
                return bank;
            }
            account.setSelectedBankId(null);
            account.markDirty();
        }
        for (final BankAccount bank : dataManager.getBanks().values()) {
            if (bank.members().containsKey(account.id())) {
                return bank;
            }
        }
        return null;
    }

    public boolean canUseBank(final BankAccount bank, final Player player) {
        if (bank.members().containsKey(player.getUniqueId())) {
            return true;
        }
        return player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN);
    }

    public boolean selectBank(final Player player, final BankAccount bank) {
        if (player == null || bank == null) {
            return false;
        }
        if (!canUseBank(bank, player)) {
            return false;
        }
        final PlayerAccount acc = module.service().getAccount(player.getUniqueId());
        acc.setSelectedBankId(bank.id());
        acc.markDirty();
        return true;
    }

    public boolean selectBank(final UUID uuid, final BankAccount bank, final boolean allowOther) {
        if (uuid == null || bank == null) {
            return false;
        }
        if (!bank.members().containsKey(uuid) && !allowOther) {
            return false;
        }
        final PlayerAccount acc = module.service().getAccount(uuid);
        acc.setSelectedBankId(bank.id());
        return true;
    }

    public List<BankAccount> banksOf(final UUID playerId) {
        return dataManager.getBanks().values().stream()
                .filter(b -> b.members().containsKey(playerId))
                .sorted(java.util.Comparator.comparing(BankAccount::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<String> bankNamesOf(final UUID playerId) {
        return dataManager.getBanks().values().stream()
                .filter(b -> b.members().containsKey(playerId))
                .map(bank -> bank.name())
                .sorted()
                .toList();
    }

    public BankAccount createBank(final String name, final UUID ownerId,
            final String ownerName, final BankAccount.Type type) {
        if (ownerId == null || name == null || name.isBlank()) {
            return null;
        }
        if (ownedBankCount(ownerId) >= settings.maxBanksPerPlayer()) {
            return null;
        }

        final BankAccount bank = new BankAccount(name, ownerId, ownerName, type);
        bank.initDefaults(module);
        dataManager.getBanks().put(bank.id(), bank);
        dataManager.saveBank(bank);

        final PlayerAccount acc = module.service().getAccount(ownerId);
        acc.setSelectedBankId(bank.id());
        acc.markDirty();
        return bank;
    }

    /**
     * Creates a bank under a caller-chosen id (Vault compatibility) without
     * touching the
     * owner's selected bank or per-player bank limit. Returns {@code null} if the
     * id is taken.
     */
    public BankAccount createBankWithId(final UUID id, final String name, final UUID ownerId,
            final String ownerName, final BankAccount.Type type) {
        if (id == null || ownerId == null || name == null || name.isBlank()) {
            return null;
        }
        return EconomyLocks.withLock(id, () -> {
            if (dataManager.getBanks().containsKey(id)) {
                return null;
            }
            final BankAccount bank = new BankAccount(id, name, ownerId, ownerName, type);
            bank.initDefaults(module);
            dataManager.getBanks().put(bank.id(), bank);
            dataManager.saveBank(bank);
            return bank;
        });
    }

    /**
     * External (e.g. Vault shared-account) deposit directly into a bank balance.
     * Fires {@link EconomyBankDepositEvent} and logs a {@code BANK_DEPOSIT}
     * transaction.
     */
    public EconomyResultAdminTransfer vaultBankDeposit(final BankAccount bank, final Currency currency,
            final BigDecimal amount, final String reason) {
        if (bank == null) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_BANK_NOT_FOUND, TransactionType.BANK_DEPOSIT,
                    null, "unknown", currency, amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.BANK_DEPOSIT,
                    bank.id(), bank.name(), currency, amount);
        }
        if (amount == null || amount.signum() <= 0) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.BANK_DEPOSIT,
                    bank.id(), bank.name(), currency, amount);
        }
        return EconomyLocks.withLock(bank.id(), () -> {
            if (bank.isFrozen()) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_BANK_FROZEN, TransactionType.BANK_DEPOSIT,
                        bank.id(), bank.name(), currency, amount);
            }
            final BigDecimal next = Utils.round2(bank.getBalance(currency).add(amount));
            if (next.compareTo(currency.maxBalance()) > 0) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_MAX_BALANCE, TransactionType.BANK_DEPOSIT,
                        bank.id(), bank.name(), currency, amount);
            }
            if (!callEvent(new EconomyBankDepositEvent(
                    EconomyService.TREASURY_BANK_ID, "SERVER", bank, currency, amount, BigDecimal.ZERO, amount))) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                        TransactionType.BANK_DEPOSIT, bank.id(), bank.name(), currency, amount);
            }
            bank.setBalance(currency, next);
            bank.addAudit("vault deposit " + currency.format(amount), settings.bankAuditCap());
            bank.markDirty();
            persistBank(bank);
            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.BANK_DEPOSIT,
                    EconomyService.TREASURY_BANK_ID, "SERVER", bank.id(), bank.name(),
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, amount, reason);
            return EconomyResultAdminTransfer.success(EconomyLang.BANK_DEPOSITED, TransactionType.BANK_DEPOSIT,
                    bank.id(), bank.name(), currency, amount).withTransactionId(txId);
        });
    }

    /**
     * External (e.g. Vault shared-account) withdrawal directly from a bank balance.
     * Fires {@link EconomyBankWithdrawEvent} and logs a {@code BANK_WITHDRAW}
     * transaction.
     */
    public EconomyResultAdminTransfer vaultBankWithdraw(final BankAccount bank, final Currency currency,
            final BigDecimal amount, final String reason) {
        if (bank == null) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_BANK_NOT_FOUND, TransactionType.BANK_WITHDRAW,
                    null, "unknown", currency, amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.BANK_WITHDRAW,
                    bank.id(), bank.name(), currency, amount);
        }
        if (amount == null || amount.signum() <= 0) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.BANK_WITHDRAW,
                    bank.id(), bank.name(), currency, amount);
        }
        return EconomyLocks.withLock(bank.id(), () -> {
            if (bank.isFrozen()) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_BANK_FROZEN, TransactionType.BANK_WITHDRAW,
                        bank.id(), bank.name(), currency, amount);
            }
            final BigDecimal balance = bank.getBalance(currency);
            final BigDecimal next = Utils.round2(balance.subtract(amount));
            if (next.compareTo(currency.minBalance()) < 0) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_BANK_NO_FUNDS, TransactionType.BANK_WITHDRAW,
                        bank.id(), bank.name(), currency, amount);
            }
            if (!callEvent(new EconomyBankWithdrawEvent(
                    bank, EconomyService.TREASURY_BANK_ID, "SERVER", currency, amount, BigDecimal.ZERO, amount))) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                        TransactionType.BANK_WITHDRAW, bank.id(), bank.name(), currency, amount);
            }
            bank.setBalance(currency, currency.normalize(next));
            bank.addAudit("vault withdraw " + currency.format(amount), settings.bankAuditCap());
            bank.markDirty();
            persistBank(bank);
            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.BANK_WITHDRAW,
                    bank.id(), bank.name(), EconomyService.TREASURY_BANK_ID, "SERVER",
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, amount, reason);
            return EconomyResultAdminTransfer.success(EconomyLang.BANK_WITHDRAW_ALL, TransactionType.BANK_WITHDRAW,
                    bank.id(), bank.name(), currency, amount).withTransactionId(txId);
        });
    }

    public EconomyResult<?> transferToBank(final UUID actorId, final String actorName,
            final BankAccount from, final BankAccount to, final Currency currency, final BigDecimal rawAmount) {
        if (from == null || to == null) {
            return EconomyResult.fail(EconomyLang.ERROR_BANK_NOT_FOUND);
        }
        if (from.id().equals(to.id())) {
            return EconomyResult.fail(EconomyLang.ERROR_SAME_BANK);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResult.fail(EconomyLang.ERROR_CURRENCY_DISABLED);
        }
        if (!currency.isBankWithdrawAllowed() || !currency.isBankDepositAllowed()) {
            return EconomyResult.fail(EconomyLang.ERROR_EXCHANGE_DISABLED);
        }
        if (rawAmount == null || rawAmount.signum() <= 0) {
            return EconomyResult.fail(EconomyLang.ERROR_INVALID_AMOUNT);
        }
        final BigDecimal[] routedFee = {BigDecimal.ZERO};
        final EconomyResult<?> result = EconomyLocks.withLocks(from.id(), to.id(), () -> {
            final PlayerAccount actorAccount = module.service().getAccount(actorId);
            if (actorAccount != null && actorAccount.isFrozen()) {
                return EconomyResult.fail(EconomyLang.ERROR_FROZEN);
            }
            if (from.isFrozen() || to.isFrozen()) {
                return EconomyResult.fail(EconomyLang.ERROR_FROZEN);
            }
            if (!from.canWithdraw(actorId)) {
                return EconomyResult.fail(EconomyLang.ERROR_NO_PERMISSION);
            }
            if (!to.canDeposit(actorId)) {
                return EconomyResult.fail(EconomyLang.ERROR_NO_PERMISSION);
            }
            final BigDecimal amount = currency.normalize(rawAmount);
            if (amount.signum() <= 0) {
                return EconomyResult.fail(EconomyLang.ERROR_AMOUNT_TOO_SMALL);
            }
            final BigDecimal minWithdraw = currency.minWithdrawAmount();
            if (minWithdraw != null && minWithdraw.signum() >= 0 && amount.compareTo(minWithdraw) < 0) {
                return EconomyResult.fail(EconomyLang.ERROR_INVALID_AMOUNT);
            }
            final BigDecimal maxWithdraw = currency.maxWithdrawAmount();
            if (maxWithdraw != null && maxWithdraw.signum() >= 0 && amount.compareTo(maxWithdraw) > 0) {
                return EconomyResult.fail(EconomyLang.ERROR_LIMIT_EXCEEDED);
            }
            final BigDecimal minDeposit = currency.minDepositAmount();
            if (minDeposit != null && minDeposit.signum() >= 0 && amount.compareTo(minDeposit) < 0) {
                return EconomyResult.fail(EconomyLang.ERROR_INVALID_AMOUNT);
            }
            final BigDecimal maxDeposit = currency.maxDepositAmount();
            if (maxDeposit != null && maxDeposit.signum() >= 0 && amount.compareTo(maxDeposit) > 0) {
                return EconomyResult.fail(EconomyLang.ERROR_LIMIT_EXCEEDED);
            }
            if (!from.canWithdrawAmount(actorId, currency.id(), amount)) {
                return EconomyResult.fail(EconomyLang.ERROR_DAILY_LIMIT);
            }
            if (!to.canDepositAmount(actorId, currency.id(), amount)) {
                return EconomyResult.fail(EconomyLang.ERROR_DAILY_LIMIT);
            }

            final BigDecimal fee = module.service().fee(amount, currency.withdrawBankFeePercent(), BigDecimal.ZERO);
            final BigDecimal net = amount.subtract(fee);
            if (net.signum() <= 0) {
                return EconomyResult.fail(EconomyLang.ERROR_AMOUNT_TOO_SMALL);
            }
            if (from.getBalance(currency).compareTo(amount) < 0) {
                return EconomyResult.fail(EconomyLang.ERROR_INSUFFICIENT_BANK_FUNDS);
            }
            final BigDecimal toNext = to.getBalance(currency).add(net);
            if (toNext.compareTo(currency.maxBalance()) > 0) {
                return EconomyResult.fail(EconomyLang.ERROR_MAX_BALANCE);
            }

            // Execute atomically in-memory: debit source, credit target.
            final BigDecimal fromBefore = from.getBalance(currency);
            from.setBalance(currency, currency.normalize(fromBefore.subtract(amount)));
            to.setBalance(currency, currency.normalize(toNext));
            from.recordWithdraw(actorId, currency.id(), amount);
            to.recordDeposit(actorId, currency.id(), net);
            from.addAudit(actorName + " transferred " + currency.format(amount) + " to bank " + to.name()
                    + " (fee " + currency.format(fee) + ", net " + currency.format(net) + ")", settings.bankAuditCap());
            to.addAudit(actorName + " received transfer " + currency.format(net) + " from bank " + from.name()
                    + " (gross " + currency.format(amount) + ")", settings.bankAuditCap());
            from.markDirty();
            to.markDirty();
            persistBank(from);
            persistBank(to);
            routedFee[0] = fee;
            module.transactionLogger().recordSuccess(TransactionType.BANK_TRANSFER,
                    from.id(), from.name(), to.id(), to.name(),
                    currency, amount, fee, BigDecimal.ZERO, net,
                    "Bank transfer by " + actorName);
            return EconomyResult.ok(TransactionType.BANK_TRANSFER, to.id(), to.name(), currency, amount, fee,
                    BigDecimal.ZERO, net);
        });
        if (result.success && routedFee[0] != null && routedFee[0].signum() > 0) {
            module.service().routeToTreasury(currency, routedFee[0], "Bank transfer fee: " + from.name() + " -> " + to.name());
        }
        return result;
    }

    public boolean disbandBank(final BankAccount bank) {
        if (bank == null) {
            return false;
        }
        dataManager.deleteBank(bank);
        for (final PlayerAccount acc : dataManager.getAccounts().values()) {
            if (bank.id().equals(acc.selectedBankId())) {
                acc.setSelectedBankId(null);
                acc.markDirty();
            }
        }
        return true;
    }

    public long ownedBankCount(final UUID ownerId) {
        int i = 0;
        for (final BankAccount bank : dataManager.getBanks().values()) {
            if (bank.ownerId().equals(ownerId)) {
                i++;
            }
        }
        return i;
    }

    public BankAccount resolveBank(final Player player, final String idOrName) {
        return resolveBank(player, player.getUniqueId(), idOrName);
    }

    public BankAccount resolveBank(final CommandSender sender, final UUID target, final String idOrName) {
        if (idOrName == null || idOrName.isBlank()) {
            return primaryBank(target);
        }
        final UUID parsed = Utils.resolveUUID(idOrName);
        final BankAccount bank = parsed == null ? null : dataManager.getBanks().get(parsed);
        if (bank != null) {
            return bank;
        }
        final boolean isAdmin = sender.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN);
        for (final BankAccount b : dataManager.getBanks().values()) {
            if (b.name().equalsIgnoreCase(idOrName) && (b.members().containsKey(target) || isAdmin)) {
                return b;
            }
        }
        return null;
    }

    public BankAccount findBank(final String idOrName) {
        if (idOrName == null || idOrName.isBlank()) {
            return null;
        }
        final UUID parsed = Utils.resolveUUID(idOrName);
        final BankAccount bank = parsed == null ? null : dataManager.getBanks().get(parsed);
        if (bank != null) {
            return bank;
        }
        for (final BankAccount b : dataManager.getBanks().values()) {
            if (b.name().equalsIgnoreCase(idOrName)) {
                return b;
            }
        }
        return null;
    }

    public EconomyResultAdminTransfer adminGive(
            final BankAccount bank, final Currency currency, final BigDecimal amount, final String reason) {
        if (bank == null) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_BANK_NOT_FOUND, TransactionType.ADMIN_GIVE, null, "unknown", currency, amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_GIVE, bank.id(), bank.name(), currency,
                    amount);
        }
        if (amount.signum() <= 0) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.ADMIN_GIVE, bank.id(), bank.name(), currency,
                    amount);
        }
        return EconomyLocks.withLock(bank.id(), () -> {
            final BigDecimal next = Utils.round2(bank.getBalance(currency).add(amount));
            if (next.compareTo(currency.maxBalance()) > 0) {
                return EconomyResultAdminTransfer.failed(
                        EconomyLang.ERROR_MAX_BALANCE, TransactionType.ADMIN_GIVE, bank.id(), bank.name(), currency,
                        amount);
            }
            if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_GIVE,
                    EconomyService.TREASURY_BANK_ID, "SERVER", bank.id(), bank.name(), currency, amount, amount, reason))) {
                return EconomyResultAdminTransfer.failed(
                        EconomyLang.ERROR_TRANSACTION_CANCELLED, TransactionType.ADMIN_GIVE, bank.id(), bank.name(),
                        currency, amount);
            }
            bank.setBalance(currency, next);
            final String safeReason = reason == null ? "" : reason;
            bank.addAudit("admin give " + currency.format(amount) + (safeReason.isBlank() ? "" : " reason=" + safeReason),
                    settings.bankAuditCap());
            bank.markDirty();
            persistBank(bank);
            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_GIVE,
                    EconomyService.TREASURY_BANK_ID, "SERVER",
                    bank.id(), bank.name(),
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, amount, safeReason);
            return EconomyResultAdminTransfer.success(
                    EconomyLang.ADMIN_BANK_GIVE, TransactionType.ADMIN_GIVE, bank.id(), bank.name(), currency, amount)
                    .withTransactionId(txId);
        });
    }

    public EconomyResultAdminTransfer adminTake(
            final BankAccount bank, final Currency currency, final BigDecimal amount, final String reason) {
        if (bank == null) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_BANK_NOT_FOUND, TransactionType.ADMIN_TAKE, null, "unknown", currency, amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_TAKE, bank.id(), bank.name(), currency,
                    amount);
        }
        if (amount == null || amount.signum() <= 0) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.ADMIN_TAKE, bank.id(), bank.name(), currency,
                    amount);
        }
        return EconomyLocks.withLock(bank.id(), () -> {
            final BigDecimal current = bank.getBalance(currency);
            if (current.compareTo(amount) < 0) {
                return EconomyResultAdminTransfer.failed(
                        EconomyLang.ERROR_BANK_NO_FUNDS, TransactionType.ADMIN_TAKE, bank.id(), bank.name(), currency,
                        amount);
            }
            if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_TAKE,
                    EconomyService.TREASURY_BANK_ID, "SERVER", bank.id(), bank.name(), currency, amount, amount, reason))) {
                return EconomyResultAdminTransfer.failed(
                        EconomyLang.ERROR_TRANSACTION_CANCELLED, TransactionType.ADMIN_TAKE, bank.id(), bank.name(),
                        currency, amount);
            }
            final BigDecimal next = Utils.round2(current.subtract(amount).max(currency.minBalance()));
            bank.setBalance(currency, next);
            final String safeReason = reason == null ? "" : reason;
            bank.addAudit("admin take " + currency.format(amount) + (safeReason.isBlank() ? "" : " reason=" + safeReason),
                    settings.bankAuditCap());
            bank.markDirty();
            persistBank(bank);
            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_TAKE,
                    bank.id(), bank.name(),
                    EconomyService.TREASURY_BANK_ID, "SERVER",
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, amount, safeReason);
            return EconomyResultAdminTransfer.success(
                    EconomyLang.ADMIN_BANK_TAKE, TransactionType.ADMIN_TAKE, bank.id(), bank.name(), currency, amount)
                    .withTransactionId(txId);
        });
    }

    public EconomyResultAdminTransfer adminSet(
            final BankAccount bank, final Currency currency, final BigDecimal amount, final String reason) {
        if (bank == null) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_BANK_NOT_FOUND, TransactionType.ADMIN_SET, null, "unknown", currency, amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_SET, bank.id(), bank.name(), currency,
                    amount);
        }
        if (amount == null || amount.compareTo(currency.minBalance()) < 0) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_MIN_BALANCE, TransactionType.ADMIN_SET, bank.id(), bank.name(), currency, amount);
        }
        if (amount.compareTo(currency.maxBalance()) > 0) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_MAX_BALANCE, TransactionType.ADMIN_SET, bank.id(), bank.name(), currency, amount);
        }
        return EconomyLocks.withLock(bank.id(), () -> {
            final BigDecimal net = Utils.round2(amount.subtract(bank.getBalance(currency)).abs());
            if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_SET,
                    EconomyService.TREASURY_BANK_ID, "SERVER", bank.id(), bank.name(), currency, amount, net, reason))) {
                return EconomyResultAdminTransfer.failed(
                        EconomyLang.ERROR_TRANSACTION_CANCELLED, TransactionType.ADMIN_SET, bank.id(), bank.name(),
                        currency, amount);
            }
            bank.setBalance(currency, currency.normalize(amount));
            final String safeReason = reason == null ? "" : reason;
            bank.addAudit("admin set " + currency.name() + " to " + currency.format(amount)
                    + (safeReason.isBlank() ? "" : " reason=" + safeReason), settings.bankAuditCap());
            bank.markDirty();
            persistBank(bank);
            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_SET,
                    EconomyService.TREASURY_BANK_ID, "SERVER",
                    bank.id(), bank.name(),
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, net, safeReason);
            return EconomyResultAdminTransfer.success(
                    EconomyLang.ADMIN_BANK_SET, TransactionType.ADMIN_SET, bank.id(), bank.name(), currency, net)
                    .withTransactionId(txId);
        });
    }

    /**
     * Fires a pre-transaction event.
     *
     * @return {@code true} if the transaction may proceed, {@code false} if a
     *         listener cancelled it
     */
    public static boolean callEvent(final AbstractEconomyTransactionEvent event) {
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }
}
