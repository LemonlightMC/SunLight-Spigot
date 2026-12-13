package su.nightexpress.sunlight.moduleImpl.economy.service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.entity.Player;

import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomySettings;
import su.nightexpress.sunlight.moduleImpl.economy.data.EconomyDataManager;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest.BankWithdrawalStatus;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationPending;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService.OperationResult;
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

    private double depositFeePercent(final Currency c) {
        return c.depositFeePercent() >= 0D ? c.depositFeePercent() : settings.depositFeePercent();
    }

    private double withdrawBankFeePercent(final Currency c) {
        return c.withdrawBankFeePercent() >= 0D ? c.withdrawBankFeePercent() : settings.withdrawBankFeePercent();
    }

    public void persistBank(final BankAccount bank) {
        if (bank != null) {
            dataManager.saveBank(bank);
        }
    }

    public synchronized void processBankInterest() {
        if (settings.bankInterestPercent() <= 0D) {
            return;
        }
        for (final BankAccount bank : dataManager.getBanks().values()) {
            for (final Currency c : dataManager.getCurrencies().values()) {
                if (!c.isUsable()) {
                    continue;
                }
                final double bal = bank.getBalance(c.id());
                if (bal <= 0D) {
                    continue;
                }
                double interest = Utils.round2(bal * settings.bankInterestPercent() / 100D);
                if (settings.bankInterestCap() >= 0D) {
                    interest = Math.min(interest, settings.bankInterestCap());
                }
                if (interest <= 0D) {
                    continue;
                }
                if (bal + interest > c.maxBalance()) {
                    interest = Math.max(0D, c.maxBalance() - bal);
                }
                if (interest <= 0D) {
                    continue;
                }
                bank.setBalance(c.id(), Utils.round2(bal + interest));
                bank.addAudit("interest +" + c.format(interest), settings.bankAuditCap());
                module.service().record(TransactionType.INTEREST, "SYSTEM", "SYSTEM", "SYSTEM", "bank:" + bank.id(), c,
                        interest, 0,
                        0, interest, "OK", "bank interest");
            }
            bank.markDirty();
        }
    }

    public synchronized void processBankUpkeep() {
        if (settings.bankUpkeepPercent() <= 0D) {
            return;
        }
        for (final BankAccount bank : dataManager.getBanks().values()) {
            for (final Currency c : dataManager.getCurrencies().values()) {
                if (!c.isUsable()) {
                    continue;
                }
                final double bal = bank.getBalance(c.id());
                if (bal <= 0D) {
                    continue;
                }
                double tax = Utils.round2(bal * settings.bankUpkeepPercent() / 100D);
                if (tax <= 0D) {
                    continue;
                }
                final double next = Math.max(c.minBalance(), bal - tax);
                tax = Utils.round2(bal - next);
                if (tax <= 0D) {
                    continue;
                }
                bank.setBalance(c.id(), next);
                bank.addAudit("upkeep -" + c.format(tax), settings.bankAuditCap());
                module.service().routeToTreasury(c, tax, "bank_upkeep:" + bank.id());
                module.service().record(TransactionType.TAX, "SYSTEM", "SYSTEM", "bank:" + bank.id(), "TREASURY", c,
                        tax, 0, 0, tax,
                        "OK", "bank upkeep");
            }
            bank.markDirty();
        }
    }

    private OperationResult validateBankWithdraw(final UUID actor, final BankAccount bank, final Currency currency,
            final double gross, final boolean ignoreApproval) {
        if (currency == null || !currency.isUsable()) {
            return OperationResult.fail("UNKNOWN_CURRENCY");
        }
        if (!currency.isBankWithdrawAllowed()) {
            return OperationResult.fail("EXCHANGE_DISABLED");
        }
        if (bank.isFrozen()) {
            return OperationResult.fail("BANK_FROZEN");
        }
        if (gross <= 0D) {
            return OperationResult.fail("AMOUNT");
        }
        final double min = Math.max(settings.withdrawMinAmount(),
                currency.minWithdrawAmount() < 0 ? Double.NEGATIVE_INFINITY : currency.minWithdrawAmount());
        if (gross < min) {
            return OperationResult.fail("AMOUNT");
        }
        double max = settings.withdrawMaxAmount();
        if (currency.maxWithdrawAmount() >= 0D) {
            max = max < 0D ? currency.maxWithdrawAmount() : Math.min(max, currency.maxWithdrawAmount());
        }
        if (max >= 0D && gross > max) {
            return OperationResult.fail("LIMIT");
        }
        if (!bank.canWithdraw(actor)) {
            return OperationResult.fail("NO_PERMISSION");
        }
        if (!bank.canWithdrawAmount(actor, currency.id(), gross)) {
            return OperationResult.fail("DAILY_LIMIT");
        }
        if (!ignoreApproval && bank.approvalThreshold() >= 0D && gross >= bank.approvalThreshold()
                && !bank.canApprove(actor)) {
            return OperationResult.fail("APPROVAL_REQUIRED");
        }
        return null;
    }

    public synchronized OperationResult bankDeposit(final UUID actor, final BankAccount bank, final Currency currency,
            final double gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (currency == null || !currency.isUsable()) {
            return OperationResult.fail("UNKNOWN_CURRENCY");
        }
        if (!currency.isBankDepositAllowed()) {
            return OperationResult.fail("EXCHANGE_DISABLED");
        }
        if (bank.isFrozen()) {
            return OperationResult.fail("BANK_FROZEN");
        }
        if (gross <= 0D) {
            return OperationResult.fail("AMOUNT");
        }
        final double min = currency.minDepositAmount() < 0D ? 0.01D : currency.minDepositAmount();
        if (gross < min) {
            return OperationResult.fail("AMOUNT");
        }
        if (currency.maxDepositAmount() >= 0D && gross > currency.maxDepositAmount()) {
            return OperationResult.fail("LIMIT");
        }
        if (!bank.canDeposit(actor)) {
            return OperationResult.fail("NO_PERMISSION");
        }
        if (!bank.canDepositAmount(currency.id(), gross)) {
            return OperationResult.fail("DAILY_LIMIT");
        }
        final EconomyAccount acc = module.service().getAccount(actor);
        if (acc.isFrozen()) {
            return OperationResult.fail("FROZEN");
        }
        final double feeAmt = bypassFees ? 0D : module.service().fee(gross, depositFeePercent(currency), 0D);
        final double debit = Utils.round2(gross + feeAmt);
        final double net = Utils.round2(gross);
        if (acc.getBalance(currency.id()) + 1e-9 < debit) {
            return OperationResult.fail("FUNDS");
        }
        if (bank.getBalance(currency.id()) + net > currency.maxBalance()) {
            return OperationResult.fail("LIMIT");
        }
        if (module.service().needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationPending p = module.confirmationService().createBankDeposit(actor,
                    bank.name(),
                    currency,
                    gross,
                    feeAmt, 0, net, () -> executeBankDeposit(actor, bank, currency, gross, feeAmt, net));
            return OperationResult.confirm(p);
        }
        return executeBankDeposit(actor, bank, currency, gross, feeAmt, net);
    }

    private synchronized OperationResult executeBankDeposit(final UUID actor, final BankAccount bank,
            final Currency currency,
            final double gross, final double feeAmt, final double net) {
        final EconomyAccount acc = module.service().getAccount(actor);
        final double debit = Utils.round2(gross + feeAmt);
        if (!acc.withdraw(currency.id(), debit, currency).success) {
            return OperationResult.fail("FUNDS");
        }
        bank.setBalance(currency.id(), Utils.round2(bank.getBalance(currency.id()) + net));
        bank.recordDeposit(actor, currency.id(), gross);
        bank.addAudit(acc.ownerName() + " deposited " + currency.format(net), settings.bankAuditCap());
        bank.markDirty();
        module.service().routeToTreasury(currency, feeAmt, "bank_deposit:" + bank.id());
        final String txId = module.service()
                .record(TransactionType.BANK_DEPOSIT, actor.toString(), acc.ownerName(), actor.toString(),
                        "bank:" + bank.id(), currency, gross, feeAmt, 0, net, "OK", bank.id());
        module.service().persistAccount(acc);
        persistBank(bank);
        return OperationResult.ok(gross, feeAmt, 0, net, txId);
    }

    public synchronized OperationResult bankWithdraw(final UUID actor, final BankAccount bank, final Currency currency,
            final double gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        final OperationResult v = validateBankWithdraw(actor, bank, currency, gross, true);
        if (v != null) {
            return v;
        }
        final EconomyAccount acc = module.service().getAccount(actor);
        if (acc.isFrozen()) {
            return OperationResult.fail("FROZEN");
        }
        final double feeAmt = bypassFees ? 0D
                : module.service().fee(gross, withdrawBankFeePercent(currency), 0D);
        final double net = Utils.round2(gross - feeAmt);
        if (net < 0D) {
            return OperationResult.fail("AMOUNT");
        }
        if (bank.getBalance(currency.id()) + 1e-9 < gross) {
            return OperationResult.fail("FUNDS");
        }
        if (acc.getBalance(currency.id()) + net > currency.maxBalance()) {
            return OperationResult.fail("LIMIT");
        }

        final boolean needsApproval = bank.approvalThreshold() >= 0D && gross >= bank.approvalThreshold()
                && !bank.canApprove(actor);
        if (needsApproval) {
            final String requestId = UUID.randomUUID().toString().substring(0, 8);
            final long now = System.currentTimeMillis();
            final long expires = now + Math.max(60, settings.confirmTimeoutSeconds()) * 1000L * 30L; // 30x confirm
            // timeout, min 30min
            final BankWithdrawalRequest req = new BankWithdrawalRequest(requestId, bank.id(), actor,
                    currency.id(),
                    Utils.round2(gross), Utils.round2(feeAmt), 0D, Utils.round2(net), now, expires);
            bank.addWithdrawalRequest(req);
            bank.addAudit(acc.ownerName() + " requested withdrawal " + currency.format(gross) + " [" + requestId + "]",
                    settings.bankAuditCap());
            bank.markDirty();
            dataManager.saveBank(bank);
            return OperationResult.pendingApproval(requestId, gross, feeAmt, 0D, net);
        }

        if (module.service().needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationPending p = module.confirmationService().createBankWithDraw(actor, bank.name(),
                    currency,
                    gross, feeAmt, 0, net, () -> executeBankWithdraw(actor, bank, currency, gross, feeAmt, net, true));
            return OperationResult.confirm(p);
        }
        return executeBankWithdraw(actor, bank, currency, gross, feeAmt, net, true);
    }

    private synchronized OperationResult executeBankWithdraw(final UUID actor, final BankAccount bank,
            final Currency currency,
            final double gross, final double feeAmt, final double net, final boolean ignoreApproval) {
        final EconomyAccount acc = module.service().getAccount(actor);
        final OperationResult v = validateBankWithdraw(actor, bank, currency, gross, ignoreApproval);
        if (v != null) {
            return v;
        }
        if (bank.getBalance(currency.id()) + 1e-9 < gross) {
            return OperationResult.fail("FUNDS");
        }
        bank.setBalance(currency.id(), Utils.round2(bank.getBalance(currency.id()) - gross));
        if (!acc.deposit(currency.id(), net, currency).success) {
            bank.setBalance(currency.id(), Utils.round2(bank.getBalance(currency.id()) + gross));
            return OperationResult.fail("LIMIT");
        }
        bank.recordWithdraw(actor, currency.id(), gross);
        bank.addAudit(acc.ownerName() + " withdrew " + currency.format(gross), settings.bankAuditCap());
        bank.markDirty();
        module.service().routeToTreasury(currency, feeAmt, "bank_withdraw:" + bank.id());
        final String txId = module.service().record(TransactionType.BANK_WITHDRAW, actor.toString(), acc.ownerName(),
                "bank:" + bank.id(), actor.toString(), currency, gross, feeAmt, 0, net, "OK", bank.id());
        module.service().persistAccount(acc);
        persistBank(bank);
        return OperationResult.ok(gross, feeAmt, 0, net, txId);
    }

    public synchronized OperationResult approveBankWithdrawal(final UUID approverId, final BankAccount bank,
            final String requestId) {
        bank.pruneExpired();
        final Optional<BankWithdrawalRequest> opt = bank.getWithdrawalRequest(requestId);
        if (opt.isEmpty()) {
            return OperationResult.fail("NOT_FOUND");
        }
        final BankWithdrawalRequest req = opt.get();
        if (!req.isPending()) {
            return OperationResult.fail("NOT_PENDING");
        }
        if (!bank.canApprove(approverId)) {
            return OperationResult.fail("NO_PERMISSION");
        }
        final Currency currency = dataManager.getCurrency(req.currencyId());
        if (currency == null || !currency.isUsable()) {
            return OperationResult.fail("UNKNOWN_CURRENCY");
        }

        final OperationResult res = executeBankWithdraw(req.actorId(), bank, currency, req.gross(), req.fee(),
                req.net(),
                true);
        if (!res.success) {
            final BankWithdrawalRequest failed = req.withStatus(BankWithdrawalStatus.FAILED, approverId,
                    res.messageKey == null ? "failed" : res.messageKey);
            bank.updateWithdrawalRequest(failed);
            bank.addAudit("withdraw request " + req.id() + " failed: " + failed.note(), settings.bankAuditCap());
            dataManager.saveBank(bank);
            return res;
        }
        final BankWithdrawalRequest done = req.withStatus(BankWithdrawalStatus.EXECUTED, approverId, "approved");
        bank.updateWithdrawalRequest(done);
        bank.addAudit(Utils.nameOf(approverId) + " approved withdrawal request " + req.id(),
                settings.bankAuditCap());
        dataManager.saveBank(bank);
        return OperationResult.ok(req.gross(), req.fee(), req.tax(), req.net(), res.txId);
    }

    public synchronized OperationResult denyBankWithdrawal(final UUID approverId, final BankAccount bank,
            final String requestId, final String note) {
        bank.pruneExpired();
        final Optional<BankWithdrawalRequest> opt = bank.getWithdrawalRequest(requestId);
        if (opt.isEmpty()) {
            return OperationResult.fail("NOT_FOUND");
        }
        final BankWithdrawalRequest req = opt.get();
        if (!req.isPending()) {
            return OperationResult.fail("NOT_PENDING");
        }
        if (!bank.canApprove(approverId)) {
            return OperationResult.fail("NO_PERMISSION");
        }
        final BankWithdrawalRequest denied = req.withStatus(BankWithdrawalStatus.DENIED, approverId,
                note == null ? "" : note);
        bank.updateWithdrawalRequest(denied);
        bank.addAudit(Utils.nameOf(approverId) + " denied withdrawal request " + req.id(), settings.bankAuditCap());
        dataManager.saveBank(bank);
        return OperationResult.ok(req.gross(), req.fee(), req.tax(), req.net(), null);
    }

    public BankAccount primaryBank(final UUID uuid) {
        if (uuid == null) {
            return null;
        }
        final EconomyAccount acc = module.service().getAccount(uuid);
        final String selected = acc == null ? null : acc.selectedBankId();
        if (selected != null) {
            final BankAccount bank = dataManager.getBanks().get(selected);
            if (bank != null && bank.members().containsKey(uuid)) {
                return bank;
            }
            if (acc != null) {
                acc.setSelectedBankId(null);
                acc.markDirty();
            }
        }
        for (final BankAccount bank : dataManager.getBanks().values()) {
            if (bank.members().containsKey(uuid)) {
                return bank;
            }
        }
        return null;
    }

    public boolean canUseBank(final BankAccount bank, Player player) {
        if (bank.members().containsKey(player.getUniqueId())) {

        }
        return player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN);
    }

    public boolean selectBank(final Player player, final BankAccount bank) {
        if (player == null || bank == null) {
            return false;
        }
        if (canUseBank(bank, player)) {
            return false;
        }
        final EconomyAccount acc = module.service().getAccount(player.getUniqueId());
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
        final EconomyAccount acc = module.service().getAccount(uuid);
        acc.setSelectedBankId(bank.id());
        acc.markDirty();
        return true;
    }

    public List<BankAccount> banksOf(final UUID playerId) {
        return dataManager.getBanks().values().stream()
                .filter(b -> b.members().containsKey(playerId))
                .sorted(java.util.Comparator.comparing(BankAccount::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public BankAccount createBank(final UUID ownerId, String name, final BankAccount.Type type) {
        name = Utils.prepareLowercase(name);
        if (ownerId == null || name == null) {
            return null;
        }
        if (ownedBankCount(ownerId) >= settings.maxBanksPerPlayer()) {
            return null;
        }
        name = name.replaceAll("[^a-z0-9_-]", "-").replaceAll("-+", "-")
                .replaceAll("^-|-$", "").trim();
        if (name.isEmpty()) {
            name = "bank";
        }
        String id = name;
        int i = 2;
        while (dataManager.getBanks().containsKey(id)) {
            id = name + "-" + i++;
        }

        final BankAccount bank = new BankAccount(id, name, ownerId, type);
        dataManager.getBanks().put(bank.id(), bank);
        dataManager.saveBank(bank);

        final EconomyAccount acc = module.service().getAccount(ownerId);
        acc.setSelectedBankId(bank.id());
        acc.markDirty();
        return bank;
    }

    public boolean disbandBank(final BankAccount bank) {
        if (bank == null) {
            return false;
        }
        dataManager.getBanks().remove(bank.id());
        dataManager.deleteBank(bank);
        for (final EconomyAccount acc : dataManager.getAccounts().values()) {
            if (bank.id().equalsIgnoreCase(acc.selectedBankId())) {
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

    public BankAccount resolveBank(final UUID uuid, final String idOrName, final boolean allowOther) {
        if (idOrName == null || idOrName.isBlank()) {
            return primaryBank(uuid);
        }
        final BankAccount bank = dataManager.getBanks().get(idOrName.toLowerCase(Locale.ROOT));
        if (bank != null) {
            return bank;
        }
        for (final BankAccount b : dataManager.getBanks().values()) {
            if (b.name().equalsIgnoreCase(idOrName) && (b.members().containsKey(uuid) || allowOther)) {
                return bank;
            }
        }
        return null;
    }
}
