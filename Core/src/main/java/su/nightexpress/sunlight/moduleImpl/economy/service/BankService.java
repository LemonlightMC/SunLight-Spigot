package su.nightexpress.sunlight.moduleImpl.economy.service;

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

        dataManager.setHistoryRetention(module.settings().historyRetention());
    }

    public void persistBank(final BankAccount bank) {
        if (bank != null) {
            dataManager.saveBank(bank);
        }
    }

    public synchronized void processBankInterest() {
        for (final BankAccount bank : dataManager.getBanks().values()) {
            bank.processInterest(module);
        }
    }

    public synchronized void processBankUpkeep() {
        for (final BankAccount bank : dataManager.getBanks().values()) {
            bank.processUpkeep(module);
        }
    }

    public boolean applyBankSetting(final BankAccount bank, final String field, final double value) {
        if (bank == null || field == null) {
            return false;
        }
        switch (field.toLowerCase(Locale.ROOT)) {
            case "upkeep_percent" -> bank.setUpkeepPercent(value < 0D ? -1D : Math.min(100D, value));
            case "upkeep_cap" -> bank.setUpkeepCap(value < 0D ? -1D : value);
            case "interest_percent" -> bank.setInterestPercent(value < 0D ? -1D : Math.min(100D, value));
            case "interest_cap" -> bank.setInterestCap(value < 0D ? -1D : value);
            case "audit_cap" -> bank.setAuditCap(value < 0D ? -1 : (int) Math.max(20D, Math.round(value)));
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

    public double effectiveSalaryAmount(final BankAccount bank, final BankPerm.Role role) {
        if (bank == null || role == null) {
            return 0D;
        }
        final double override = bank.salaryAmount(role);
        if (override >= 0D) {
            return override;
        }
        return Math.max(0D, settings.salaryRoleAmount(role));
    }

    public synchronized boolean paySalaryFromBank(final BankAccount bank, final PlayerAccount account,
            final Currency currency, final double amount, final String reason) {
        if (bank == null || account == null || currency == null || !currency.isUsable()
                || amount <= 0D || !Double.isFinite(amount)) {
            return false;
        }
        if (bank.isFrozen() || account.isFrozen()) {
            return false;
        }
        if (bank.getBalance(currency) + 1e-9 < amount) {
            return false;
        }
        if (account.getBalance(currency) + amount > currency.maxBalance()) {
            return false;
        }
        if (!callEvent(new EconomySalaryEvent(
                bank.id(), bank.name(), account.id(), account.name(), currency, amount, reason))) {
            return false;
        }
        bank.setBalance(currency, Utils.round2(bank.getBalance(currency) - amount));
        if (!account.deposit(currency, amount).success) {
            bank.setBalance(currency, Utils.round2(bank.getBalance(currency) + amount));
            return false;
        }
        final String safeReason = reason == null ? "" : reason;
        bank.addAudit("salary -" + currency.format(amount) + " to " + account.name()
                + (safeReason.isBlank() ? "" : " (" + safeReason + ")"), settings.bankAuditCap());
        bank.markDirty();
        module.transactionLogger().recordSuccess(TransactionType.SALARY, bank, account,
                currency, amount, 0D, 0D, amount, "Salary: " + safeReason);
        module.service().persistAccount(account);
        persistBank(bank);
        return true;
    }

    private EconomyResultBankPlayerTransfer validateBankWithdraw(final PlayerAccount account, final BankAccount bank,
            final Currency currency,
            final double gross, final boolean ignoreApproval) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_UNKNOWN_CURRENCY, account.id(),
                    account.name(), bank, currency, gross);
        }
        if (!currency.isBankWithdrawAllowed()) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_EXCHANGE_DISABLED, account.id(),
                    account.name(), bank, currency, gross);
        }
        if (bank.isFrozen()) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_BANK_FROZEN, account.id(),
                    account.name(), bank, currency, gross);
        }
        if (gross <= 0D) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INVALID_AMOUNT, account.id(),
                    account.name(), bank, currency, gross);
        }
        final double min = Math.max(settings.withdrawMinAmount(),
                currency.minWithdrawAmount() < 0 ? Double.NEGATIVE_INFINITY : currency.minWithdrawAmount());
        if (gross < min) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INVALID_AMOUNT, account.id(),
                    account.name(), bank, currency, gross);
        }
        double max = settings.withdrawMaxAmount();
        if (currency.maxWithdrawAmount() >= 0D) {
            max = max < 0D ? currency.maxWithdrawAmount() : Math.min(max, currency.maxWithdrawAmount());
        }
        if (max >= 0D && gross > max) {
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
        if (!ignoreApproval && bank.approvalThreshold() >= 0D && gross >= bank.approvalThreshold()
                && !bank.canApprove(account.id())) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_APPROVAL, account.id(),
                    account.name(), bank, currency, gross);
        }
        return null;
    }

    public synchronized EconomyResultBankPlayerTransfer bankDeposit(final UUID actor, final String actorName,
            final BankAccount bank,
            final Currency currency,
            final double gross,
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
        if (gross <= 0D) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                    bank,
                    currency, gross);
        }
        if (gross < currency.minDepositAmount()) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                    bank,
                    currency, gross);
        }
        if (gross > currency.maxDepositAmount()) {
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
        final double feeAmt = bypassFees ? 0D : module.service().fee(gross, currency.depositFeePercent(), 0D);
        final double debit = Utils.round2(gross + feeAmt);
        final double net = Utils.round2(gross);
        if (account.getBalance(currency) + 1e-9 < debit) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName,
                    bank,
                    currency, gross);
        }
        if (bank.getBalance(currency) + net > currency.maxBalance()) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_MAX_BALANCE, actor, actorName, bank,
                    currency, gross);
        }
        if (module.service().needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationBankPlayerTransferPending p = module.confirmationService().createBankDeposit(account,
                    bank,
                    currency,
                    gross,
                    feeAmt, 0, net, () -> executeBankDeposit(actor, actorName, bank, currency, gross, feeAmt, net));
            return EconomyResultBankPlayerTransfer.confirmation(p);
        }
        return executeBankDeposit(actor, actorName, bank, currency, gross, feeAmt, net);
    }

    private synchronized EconomyResultBankPlayerTransfer executeBankDeposit(final UUID actor,
            final String actorName, final BankAccount bank,
            final Currency currency,
            final double gross, final double feeAmt, final double net) {
        final PlayerAccount account = module.service().getAccount(actor);
        final double debit = Utils.round2(gross + feeAmt);

        if (!callEvent(new EconomyBankDepositEvent(
                account.id(), account.name(), bank, currency, gross, feeAmt, net))) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_TRANSACTION_CANCELLED, actor,
                    actorName, bank, currency, gross, feeAmt, 0D, net);
        }
        if (!account.withdraw(currency, debit, true).success) {
            return EconomyResultBankPlayerTransfer.failedDeposit(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName,
                    bank,
                    currency, gross, feeAmt, 0D, net);
        }
        bank.setBalance(currency, Utils.round2(bank.getBalance(currency) + net));
        bank.recordDeposit(actor, currency.id(), gross);
        bank.addAudit(account.name() + " deposited " + currency.format(net), settings.bankAuditCap());
        bank.markDirty();
        module.service().routeToTreasury(currency, feeAmt, "bank_deposit:" + bank.id());
        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.BANK_DEPOSIT, account, bank,
                currency, gross, feeAmt, 0, net, "");
        module.service().persistAccount(account);
        persistBank(bank);
        return EconomyResultBankPlayerTransfer.successDeposit(
                EconomyLang.BANK_WITHDRAW_ALL,
                account,
                bank, currency, gross,
                feeAmt, 0D, net).withTransactionId(txId);
    }

    public synchronized EconomyResultBankPlayerTransfer bankWithdraw(final UUID actor, final String actorName,
            final BankAccount bank,
            final Currency currency,
            final double gross,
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
        final double feeAmt = bypassFees ? 0D
                : module.service().fee(gross, currency.withdrawBankFeePercent(), 0D);
        final double net = Utils.round2(gross - feeAmt);
        if (net < 0D) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                    bank, currency, gross);
        }
        if (bank.getBalance(currency) + 1e-9 < gross) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor,
                    actorName,
                    bank, currency, gross);
        }
        if (account.getBalance(currency) + net > currency.maxBalance()) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_MAX_BALANCE, actor, actorName,
                    bank, currency, gross);
        }

        final boolean needsApproval = bank.approvalThreshold() >= 0D && gross >= bank.approvalThreshold()
                && !bank.canApprove(actor);
        if (needsApproval) {
            final String requestId = UUID.randomUUID().toString().substring(0, 8);
            final long now = System.currentTimeMillis();
            final long expires = now + Math.max(60, settings.confirmTimeoutSeconds()) * 1000L * 30L; // 30x confirm
            // timeout, min 30min
            final BankWithdrawalRequest req = new BankWithdrawalRequest(requestId, bank,
                    account,
                    currency,
                    Utils.round2(gross), Utils.round2(feeAmt), 0D, Utils.round2(net), now, expires);
            bank.addWithdrawalRequest(req);
            bank.addAudit(
                    account.name() + " requested withdrawal " + currency.format(gross) + " [" + requestId + "]",
                    settings.bankAuditCap());
            bank.markDirty();
            dataManager.saveBank(bank);
            return EconomyResultBankPlayerTransfer.pendingApproval(requestId, account, bank, currency,
                    gross, feeAmt, 0D, net);
        }

        if (module.service().needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationBankPlayerTransferPending p = module.confirmationService().createBankWithdraw(account,
                    bank,
                    currency,
                    gross, feeAmt, 0d, net,
                    () -> executeBankWithdraw(account, bank, currency, gross, feeAmt, net, true));
            return EconomyResultBankPlayerTransfer.confirmation(p);
        }
        return executeBankWithdraw(account, bank, currency, gross, feeAmt, net, true);
    }

    private synchronized EconomyResultBankPlayerTransfer executeBankWithdraw(final PlayerAccount account,
            final BankAccount bank,
            final Currency currency,
            final double gross, final double feeAmt, final double net, final boolean ignoreApproval) {
        final EconomyResultBankPlayerTransfer v = validateBankWithdraw(account, bank, currency, gross, ignoreApproval);
        if (v != null) {
            return v;
        }
        if (bank.getBalance(currency) + 1e-9 < gross) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_INSUFFICIENT_FUNDS,
                    account.id(), account.name(),
                    bank, currency, gross);
        }
        if (!callEvent(new EconomyBankWithdrawEvent(
                bank, account.id(), account.name(), currency, gross, feeAmt, net))) {
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                    account.id(), account.name(), bank, currency, gross, feeAmt, 0D, net);
        }
        bank.setBalance(currency, Utils.round2(bank.getBalance(currency) - gross));
        if (!account.deposit(currency, net).success) {
            bank.setBalance(currency, Utils.round2(bank.getBalance(currency) + gross));
            return EconomyResultBankPlayerTransfer.failedWithdraw(EconomyLang.ERROR_MAX_BALANCE, account.id(),
                    account.name(),
                    bank, currency, gross);
        }

        bank.recordWithdraw(account.id(), currency.id(), gross);
        bank.addAudit(account.name() + " withdrew " + currency.format(gross), settings.bankAuditCap());
        bank.markDirty();
        module.service().routeToTreasury(currency, feeAmt, "bank_withdraw:" + bank.id());
        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.BANK_WITHDRAW, account, bank,
                currency, gross, feeAmt, 0, net, "");
        module.service().persistAccount(account);
        persistBank(bank);
        return EconomyResultBankPlayerTransfer.successWithdraw(
                EconomyLang.BANK_WITHDRAW_ALL,
                account,
                bank,
                currency, gross,
                feeAmt, 0D, net).withTransactionId(txId);
    }

    public synchronized EconomyResultBankPlayerTransfer approveBankWithdrawal(final UUID approverId,
            final String approverName,
            final BankAccount bank,
            final String requestId) {
        return this.approveBankWithdrawal(approverId, approverName, bank, requestId, false);
    }

    public synchronized EconomyResultBankPlayerTransfer approveBankWithdrawal(final UUID approverId,
            final String approverName,
            final BankAccount bank,
            final String requestId,
            final boolean bypassPermission) {
        bank.pruneExpired();
        final Optional<BankWithdrawalRequest> opt = bank.getWithdrawalRequest(requestId);
        if (opt.isEmpty()) {
            return EconomyResultBankPlayerTransfer.failedRequest(EconomyLang.ERROR_NOT_FOUND, bank, opt.orElse(null));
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
    }

    public synchronized EconomyResultBankPlayerTransfer denyBankWithdrawal(final UUID approverId,
            final String approverName,
            final BankAccount bank,
            final String requestId, final String note) {
        return this.denyBankWithdrawal(approverId, approverName, bank, requestId, note, false);
    }

    public synchronized EconomyResultBankPlayerTransfer denyBankWithdrawal(final UUID approverId,
            final String approverName,
            final BankAccount bank,
            final String requestId, final String note,
            final boolean bypassPermission) {
        bank.pruneExpired();
        final Optional<BankWithdrawalRequest> opt = bank.getWithdrawalRequest(requestId);
        if (opt.isEmpty()) {
            return EconomyResultBankPlayerTransfer
                    .failedWithdraw(EconomyLang.ERROR_NOT_FOUND, approverId, approverName, bank, null, 0d)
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
    public synchronized BankAccount createBankWithId(final UUID id, final String name, final UUID ownerId,
            final String ownerName, final BankAccount.Type type) {
        if (id == null || ownerId == null || name == null || name.isBlank() || dataManager.getBanks().containsKey(id)) {
            return null;
        }
        final BankAccount bank = new BankAccount(id, name, ownerId, ownerName, type);
        bank.initDefaults(module);
        dataManager.getBanks().put(bank.id(), bank);
        dataManager.saveBank(bank);
        return bank;
    }

    /**
     * External (e.g. Vault shared-account) deposit directly into a bank balance.
     * Fires {@link EconomyBankDepositEvent} and logs a {@code BANK_DEPOSIT}
     * transaction.
     */
    public synchronized EconomyResultAdminTransfer vaultBankDeposit(final BankAccount bank, final Currency currency,
            final double amount, final String reason) {
        if (bank == null) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_BANK_NOT_FOUND, TransactionType.BANK_DEPOSIT,
                    null, "unknown", currency, amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.BANK_DEPOSIT,
                    bank.id(), bank.name(), currency, amount);
        }
        if (amount <= 0D || !Double.isFinite(amount)) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.BANK_DEPOSIT,
                    bank.id(), bank.name(), currency, amount);
        }
        if (bank.isFrozen()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_BANK_FROZEN, TransactionType.BANK_DEPOSIT,
                    bank.id(), bank.name(), currency, amount);
        }
        final double next = Utils.round2(bank.getBalance(currency) + amount);
        if (next > currency.maxBalance()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_MAX_BALANCE, TransactionType.BANK_DEPOSIT,
                    bank.id(), bank.name(), currency, amount);
        }
        if (!callEvent(new EconomyBankDepositEvent(
                EconomyModule.TREASURY_BANK, "SERVER", bank, currency, amount, 0D, amount))) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                    TransactionType.BANK_DEPOSIT, bank.id(), bank.name(), currency, amount);
        }
        bank.setBalance(currency, next);
        bank.addAudit("vault deposit " + currency.format(amount), settings.bankAuditCap());
        bank.markDirty();
        persistBank(bank);
        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.BANK_DEPOSIT,
                EconomyModule.TREASURY_BANK, "SERVER", bank.id(), bank.name(),
                currency, amount, 0D, 0D, amount, reason);
        return EconomyResultAdminTransfer.success(EconomyLang.BANK_DEPOSITED, TransactionType.BANK_DEPOSIT,
                bank.id(), bank.name(), currency, amount).withTransactionId(txId);
    }

    /**
     * External (e.g. Vault shared-account) withdrawal directly from a bank balance.
     * Fires {@link EconomyBankWithdrawEvent} and logs a {@code BANK_WITHDRAW}
     * transaction.
     */
    public synchronized EconomyResultAdminTransfer vaultBankWithdraw(final BankAccount bank, final Currency currency,
            final double amount, final String reason) {
        if (bank == null) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_BANK_NOT_FOUND, TransactionType.BANK_WITHDRAW,
                    null, "unknown", currency, amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.BANK_WITHDRAW,
                    bank.id(), bank.name(), currency, amount);
        }
        if (amount <= 0D || !Double.isFinite(amount)) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.BANK_WITHDRAW,
                    bank.id(), bank.name(), currency, amount);
        }
        if (bank.isFrozen()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_BANK_FROZEN, TransactionType.BANK_WITHDRAW,
                    bank.id(), bank.name(), currency, amount);
        }
        final double balance = bank.getBalance(currency);
        final double next = Utils.round2(balance - amount);
        if (next < currency.minBalance()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_BANK_NO_FUNDS, TransactionType.BANK_WITHDRAW,
                    bank.id(), bank.name(), currency, amount);
        }
        if (!callEvent(new EconomyBankWithdrawEvent(
                bank, EconomyModule.TREASURY_BANK, "SERVER", currency, amount, 0D, amount))) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                    TransactionType.BANK_WITHDRAW, bank.id(), bank.name(), currency, amount);
        }
        bank.setBalance(currency, currency.normalize(next));
        bank.addAudit("vault withdraw " + currency.format(amount), settings.bankAuditCap());
        bank.markDirty();
        persistBank(bank);
        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.BANK_WITHDRAW,
                bank.id(), bank.name(), EconomyModule.TREASURY_BANK, "SERVER",
                currency, amount, 0D, 0D, amount, reason);
        return EconomyResultAdminTransfer.success(EconomyLang.BANK_WITHDRAW_ALL, TransactionType.BANK_WITHDRAW,
                bank.id(), bank.name(), currency, amount).withTransactionId(txId);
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
        final BankAccount bank = dataManager.getBanks().get(Utils.resolveUUID(idOrName));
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
        final BankAccount bank = dataManager.getBanks().get(Utils.resolveUUID(idOrName));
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

    public synchronized EconomyResultAdminTransfer adminGive(
            final BankAccount bank, final Currency currency, final double amount, final String reason) {
        if (bank == null) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_BANK_NOT_FOUND, TransactionType.ADMIN_GIVE, null, "unknown", currency, amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_GIVE, bank.id(), bank.name(), currency,
                    amount);
        }
        if (amount <= 0D) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.ADMIN_GIVE, bank.id(), bank.name(), currency,
                    amount);
        }
        final double next = Utils.round2(bank.getBalance(currency) + amount);
        if (next > currency.maxBalance()) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_MAX_BALANCE, TransactionType.ADMIN_GIVE, bank.id(), bank.name(), currency,
                    amount);
        }
        if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_GIVE,
                EconomyModule.TREASURY_BANK, "SERVER", bank.id(), bank.name(), currency, amount, amount, reason))) {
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
                EconomyModule.TREASURY_BANK, "SERVER",
                bank.id(), bank.name(),
                currency, amount, 0D, 0D, amount, safeReason);
        return EconomyResultAdminTransfer.success(
                EconomyLang.ADMIN_BANK_GIVE, TransactionType.ADMIN_GIVE, bank.id(), bank.name(), currency, amount)
                .withTransactionId(txId);
    }

    public synchronized EconomyResultAdminTransfer adminTake(
            final BankAccount bank, final Currency currency, final double amount, final String reason) {
        if (bank == null) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_BANK_NOT_FOUND, TransactionType.ADMIN_TAKE, null, "unknown", currency, amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_TAKE, bank.id(), bank.name(), currency,
                    amount);
        }
        if (amount <= 0D) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.ADMIN_TAKE, bank.id(), bank.name(), currency,
                    amount);
        }
        final double current = bank.getBalance(currency);
        if (current + 1e-9 < amount) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_BANK_NO_FUNDS, TransactionType.ADMIN_TAKE, bank.id(), bank.name(), currency,
                    amount);
        }
        if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_TAKE,
                EconomyModule.TREASURY_BANK, "SERVER", bank.id(), bank.name(), currency, amount, amount, reason))) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_TRANSACTION_CANCELLED, TransactionType.ADMIN_TAKE, bank.id(), bank.name(),
                    currency, amount);
        }
        final double next = Utils.round2(Math.max(currency.minBalance(), current - amount));
        bank.setBalance(currency, next);
        final String safeReason = reason == null ? "" : reason;
        bank.addAudit("admin take " + currency.format(amount) + (safeReason.isBlank() ? "" : " reason=" + safeReason),
                settings.bankAuditCap());
        bank.markDirty();
        persistBank(bank);
        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_TAKE,
                bank.id(), bank.name(),
                EconomyModule.TREASURY_BANK, "SERVER",
                currency, amount, 0D, 0D, amount, safeReason);
        return EconomyResultAdminTransfer.success(
                EconomyLang.ADMIN_BANK_TAKE, TransactionType.ADMIN_TAKE, bank.id(), bank.name(), currency, amount)
                .withTransactionId(txId);
    }

    public synchronized EconomyResultAdminTransfer adminSet(
            final BankAccount bank, final Currency currency, final double amount, final String reason) {
        if (bank == null) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_BANK_NOT_FOUND, TransactionType.ADMIN_SET, null, "unknown", currency, amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_SET, bank.id(), bank.name(), currency,
                    amount);
        }
        if (amount < currency.minBalance()) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_MIN_BALANCE, TransactionType.ADMIN_SET, bank.id(), bank.name(), currency, amount);
        }
        if (amount > currency.maxBalance()) {
            return EconomyResultAdminTransfer.failed(
                    EconomyLang.ERROR_MAX_BALANCE, TransactionType.ADMIN_SET, bank.id(), bank.name(), currency, amount);
        }
        final double net = Utils.round2(Math.abs(amount - bank.getBalance(currency)));
        if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_SET,
                EconomyModule.TREASURY_BANK, "SERVER", bank.id(), bank.name(), currency, amount, net, reason))) {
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
                EconomyModule.TREASURY_BANK, "SERVER",
                bank.id(), bank.name(),
                currency, amount, 0D, 0D, net, safeReason);
        return EconomyResultAdminTransfer.success(
                EconomyLang.ADMIN_BANK_SET, TransactionType.ADMIN_SET, bank.id(), bank.name(), currency, net)
                .withTransactionId(txId);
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
