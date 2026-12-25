package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.bukkit.entity.Player;

import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm.Role;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest.BankWithdrawalStatus;
import su.nightexpress.sunlight.utils.Utils;

public class BankAccount extends EconomyAccount {

    public enum Type {
        PERSONAL("Personal"), GUILD("Guild"), COMPANY("Company"), GOVERNMENT("Government");

        private final String displayName;

        private Type(final String displayName) {
            this.displayName = displayName;
        }

        public static List<String> displayNames() {
            if (displayNames == null) {
                final List<String> list = new ArrayList<>();
                for (final Type role : Type.values()) {
                    list.add(role.displayName);
                }
                displayNames = list;
            }
            return displayNames;
        }

        public static List<String> displayNames;

        public static Type from(final String name) {
            if (name == null || name.isEmpty()) {
                return Type.PERSONAL;
            }
            try {
                return valueOf(name.toUpperCase(Locale.ROOT));
            } catch (final Exception e) {
                return null;
            }
        }

        public String displayName() {
            return displayName;
        }
    }

    private UUID ownerId;
    private String ownerName;
    private volatile Type type = Type.PERSONAL;
    private final Map<UUID, BankMember> members = new ConcurrentHashMap<>();

    // limits/controls: -1 disables
    private volatile double dailyWithdrawLimit = -1D;
    private volatile double dailyDepositLimit = -1D;
    private volatile double approvalThreshold = -1D;
    private int memberLimit = -1;

    // per-bank economy overrides: -1 inherits the global value
    private volatile double upkeepPercent = -1D;
    private volatile double upkeepCap = -1D;
    private volatile double interestPercent = -1D;
    private volatile double interestCap = -1D;
    private volatile int auditCap = -1;

    // per-bank salary overrides by role: -1 inherits the global role salary
    private volatile double salaryOwner = -1D;
    private volatile double salaryManager = -1D;
    private volatile double salaryMember = -1D;

    // audit/tracking
    private final List<String> auditLog = Collections.synchronizedList(new ArrayList<>());
    private volatile boolean auditEnabled = true;
    private final AtomicInteger auditSequence = new AtomicInteger(0);

    private final Map<String, Double> dailyWithdrawTotals = new ConcurrentHashMap<>(); // per currency
    private final Map<String, Double> dailyDepositTotals = new ConcurrentHashMap<>(); // per currency

    private final List<BankInvite> invites = Collections.synchronizedList(new ArrayList<>());
    private final List<BankWithdrawalRequest> withdrawalRequests = Collections.synchronizedList(new ArrayList<>());

    // No-arg constructor for Gson deserialization.
    @SuppressWarnings("unused")
    private BankAccount() {
        super();
    }

    public BankAccount(final UUID id, final String name, final UUID ownerId, final String ownerName, final Type type) {
        super(id, normalizeBankName(name));
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.type = type == null ? Type.PERSONAL : type;
        this.members.put(ownerId, new BankMember(ownerId, Role.OWNER));
    }

    public BankAccount(final String name, final UUID ownerId, final String ownerName, final Type type) {
        super(UUID.randomUUID(), normalizeBankName(name));
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.type = type == null ? Type.PERSONAL : type;
        this.members.put(ownerId, new BankMember(ownerId, Role.OWNER));
    }

    public void initDefaults(final EconomyModule module) {
        this.upkeepPercent = module.settings().bankUpkeepPercent();
        this.upkeepCap = module.settings().bankUpkeepCap();
        this.interestPercent = module.settings().bankInterestPercent();
        this.interestCap = module.settings().bankInterestCap();
        this.auditCap = Math.max(20, module.settings().bankAuditCap());
    }

    public static String normalizeBankName(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        name = name.trim().replaceAll(" ", "-");
        if (name.isEmpty()) {
            name = "MyBank";
        }
        return name;
    }

    public boolean hasPerm(final UUID uuid, final BankPerm perm) {
        if (uuid == null || perm == null) {
            return false;
        }
        if (ownerId.equals(uuid)) {
            return true;
        }
        final BankMember member = members.get(uuid);
        if (member == null) {
            return false;
        }
        return member.hasPerm(perm);
    }

    public boolean hasPerm(final UUID uuid, final BankPerm... perm) {
        if (uuid == null || perm == null || perm.length == 0) {
            return false;
        }
        if (ownerId.equals(uuid)) {
            return true;
        }
        final BankMember member = members.get(uuid);
        if (member == null) {
            return false;
        }
        for (final BankPerm currentPerm : perm) {
            if (currentPerm != null && member.hasPerm(currentPerm)) {
                return true;
            }
        }
        return false;
    }

    public EnumSet<BankPerm> getPerms(final UUID uuid) {
        if (uuid == null) {
            return EnumSet.noneOf(BankPerm.class);
        }
        if (ownerId.equals(uuid)) {
            return Role.OWNER.defaults();
        }
        final BankMember member = members.get(uuid);
        if (member == null) {
            return EnumSet.noneOf(BankPerm.class);
        }
        return member.effectivePerms();
    }

    public void setPerms(final UUID uuid, final EnumSet<BankPerm> perms) {
        if (uuid == null) {
            return;
        }
        final BankMember member = members.get(uuid);
        if (member == null) {
            return;
        }
        member.setPerms(perms);
        dirty = true;
    }

    public void setPerm(final UUID uuid, final BankPerm perm, final boolean enabled) {
        if (uuid == null || perm == null) {
            return;
        }
        final BankMember member = members.get(uuid);
        if (member == null) {
            return;
        }
        member.setPerm(perm, enabled);
        dirty = true;
    }

    public void resetPermsToRole(final UUID uuid) {
        if (uuid == null) {
            return;
        }
        final BankMember member = members.get(uuid);
        if (member == null) {
            return;
        }
        member.resetPermsToRole();
        dirty = true;
    }

    public boolean canDeposit(final UUID uuid) {
        return hasPerm(uuid, BankPerm.DEPOSIT);
    }

    public boolean canWithdraw(final UUID uuid) {
        return hasPerm(uuid, BankPerm.WITHDRAW);
    }

    public boolean canManage(final UUID uuid) {
        return hasPerm(uuid, BankPerm.MANAGE_SETTINGS, BankPerm.MANAGE_ROLES, BankPerm.MANAGE_MEMBERS);
    }

    public boolean isOwner(final UUID uuid) {
        return ownerId.equals(uuid);
    }

    public boolean canInvite(final UUID uuid) {
        return hasPerm(uuid, BankPerm.INVITE, BankPerm.MANAGE_MEMBERS);
    }

    public boolean canApprove(final UUID uuid) {
        return hasPerm(uuid, BankPerm.APPROVE_REQUESTS);
    }

    public boolean canViewAudit(final UUID uuid) {
        return hasPerm(uuid, BankPerm.VIEW_AUDIT, BankPerm.MANAGE_SETTINGS);
    }

    public boolean canManageSettings(final UUID uuid) {
        return hasPerm(uuid, BankPerm.MANAGE_SETTINGS);
    }

    public BankMember getMember(final UUID uuid) {
        if (uuid == null) {
            return null;
        }
        return members.get(uuid);
    }

    public Map<UUID, BankMember> members() {
        return members;
    }

    public int memberCount() {
        return members.size();
    }

    public void setMember(final UUID uuid, final Role role) {
        members.compute(uuid, (k, member) -> {
            if (member == null) {
                return new BankMember(uuid, role);
            } else {
                member.setRole(role);
                return member;
            }
        });
        dirty = true;
    }

    public void removeMember(final UUID uuid) {
        if (!ownerId.equals(uuid)) {
            members.remove(uuid);
            dirty = true;
        }
    }

    public boolean canWithdrawAmount(final UUID uuid, final String currencyId, final double amount) {
        if (amount <= 0D) {
            return false;
        }
        final BankMember member = members.get(uuid);
        if (member != null && member.hasDailyWithdrawLimit()) {
            return member.canWithdraw(currencyId, amount);
        }
        if (dailyWithdrawLimit < 0D) {
            return true;
        }
        if (amount > dailyWithdrawLimit) {
            return false;
        }
        final Double total = this.dailyWithdrawTotals.get(currencyId);
        if (total == null) {
            return amount < dailyWithdrawLimit;
        } else {
            return total + amount < dailyWithdrawLimit;
        }
    }

    public boolean canWithdrawAmount(final String currencyId, final double amount) {
        if (amount <= 0D) {
            return false;
        }
        if (dailyWithdrawLimit < 0D) {
            return true;
        }
        if (amount > dailyWithdrawLimit) {
            return false;
        }
        final Double total = this.dailyWithdrawTotals.get(currencyId);
        if (total == null) {
            return amount < dailyWithdrawLimit;
        } else {
            return total + amount < dailyWithdrawLimit;
        }
    }

    public boolean canDepositAmount(final UUID uuid, final String currencyId, final double amount) {
        if (amount <= 0D) {
            return false;
        }
        final BankMember member = members.get(uuid);
        if (member != null && member.hasDailyDepositLimit()) {
            return member.canDeposit(currencyId, amount);
        }
        if (dailyDepositLimit < 0D) {
            return true;
        }
        if (amount > dailyDepositLimit) {
            return false;
        }
        final Double total = this.dailyDepositTotals.get(currencyId);
        if (total == null) {
            return amount < dailyDepositLimit;
        } else {
            return total + amount < dailyDepositLimit;
        }
    }

    public boolean canDepositAmount(final String currencyId, final double amount) {
        if (amount <= 0D) {
            return false;
        }
        if (dailyDepositLimit < 0D) {
            return true;
        }
        if (amount > dailyDepositLimit) {
            return false;
        }
        final Double total = this.dailyDepositTotals.get(currencyId);
        if (total == null) {
            return amount < dailyDepositLimit;
        } else {
            return total + amount < dailyDepositLimit;
        }
    }

    public synchronized void processInterest(final EconomyModule module) {
        if (interestPercent <= 0D) {
            return;
        }
        // Interest is paid out of the treasury bank, never minted: the payout is
        // capped at the treasury's available balance for the currency.
        if (id.equals(EconomyModule.TREASURY_BANK)) {
            return;
        }
        final BankAccount treasury = module.service().getOrCreateTreasury();
        for (final Map.Entry<Currency, Double> entry : balances.entrySet()) {
            final Currency currency = entry.getKey();
            if (!currency.isUsable()) {
                continue;
            }
            final double bal = entry.getValue();
            if (bal <= 0D) {
                continue;
            }
            double interest = Utils.round2(bal * interestPercent / 100D);
            if (interestCap >= 0D) {
                interest = Math.min(interest, interestCap);
            }
            if (interest <= 0D) {
                continue;
            }
            if (bal + interest > currency.maxBalance()) {
                interest = Math.max(0D, currency.maxBalance() - bal);
            }
            final double treasuryBalance = treasury.getBalance(currency);
            interest = Math.min(interest, treasuryBalance);
            if (interest <= 0D) {
                continue;
            }
            treasury.setBalance(currency, Utils.round2(treasuryBalance - interest));
            treasury.addAudit("interest -" + currency.format(interest) + " to " + name);
            treasury.markDirty();
            module.bankService().persistBank(treasury);
            this.balances.put(currency, Utils.round2(bal + interest));
            addAudit("interest +" + currency.format(interest));
            module.transactionLogger().recordSuccess(TransactionType.INTEREST,
                    treasury, this, currency,
                    interest, 0, 0, interest, "bank interest");
        }
        markDirty();
    }

    public synchronized void processUpkeep(final EconomyModule module) {
        if (upkeepPercent <= 0D) {
            return;
        }
        for (final Map.Entry<Currency, Double> entry : balances.entrySet()) {
            final Currency currency = entry.getKey();
            if (!currency.isUsable()) {
                continue;
            }
            final double bal = entry.getValue();
            if (bal <= 0D) {
                continue;
            }
            double tax = Utils.round2(bal * upkeepPercent / 100D);
            if (upkeepCap >= 0D) {
                tax = Math.min(tax, upkeepCap);
            }
            if (tax <= 0D) {
                continue;
            }
            final double next = Math.max(currency.minBalance(), bal - tax);
            tax = Utils.round2(bal - next);
            if (tax <= 0D) {
                continue;
            }
            this.balances.put(currency, next);
            addAudit("upkeep -" + currency.format(tax));
            module.service().routeToTreasury(currency, tax, "bank_upkeep:" + id);
            module.transactionLogger().recordSuccess(TransactionType.TAX, module.service().getOrCreateTreasury(),
                    this, currency,
                    tax, 0d, 0d, tax, "bank upkeep");
        }
        markDirty();
    }

    public synchronized void recordWithdraw(final UUID uuid, final String currencyId, final double amount) {
        final BankMember member = members.get(uuid);
        if (member != null) {
            member.recordWithdraw(currencyId, amount);
        }
        final Double total = this.dailyWithdrawTotals.get(currencyId);
        if (total == null) {
            dailyWithdrawTotals.put(currencyId, amount);
        } else {
            dailyWithdrawTotals.put(currencyId, amount + total);
        }
        dirty = true;
    }

    public synchronized void recordDeposit(final UUID uuid, final String currencyId, final double amount) {
        final BankMember member = members.get(uuid);
        if (member != null) {
            member.recordDeposit(currencyId, amount);
        }
        final Double total = this.dailyDepositTotals.get(currencyId);
        if (total == null) {
            dailyDepositTotals.put(currencyId, amount);
        } else {
            dailyDepositTotals.put(currencyId, amount + total);
        }
        dirty = true;
    }

    public void pruneExpired() {
        synchronized (invites) {
            final int before = invites.size();
            invites.removeIf(BankInvite::isExpired);
            if (invites.size() != before)
                dirty = true;
        }
        synchronized (withdrawalRequests) {
            for (int i = 0; i < withdrawalRequests.size(); i++) {
                final BankWithdrawalRequest request = withdrawalRequests.get(i);
                if (request.isExpired()) {
                    withdrawalRequests.set(i, request.withStatus(BankWithdrawalStatus.EXPIRED, null, "expired"));
                    dirty = true;
                }
            }
        }
    }

    public List<BankInvite> invites() {
        pruneExpired();
        synchronized (invites) {
            return new ArrayList<>(invites);
        }
    }

    public void setInvites(final List<BankInvite> list) {
        synchronized (invites) {
            invites.clear();
            if (list != null) {
                invites.addAll(list);
            }
        }
        dirty = true;
    }

    public void addInvite(final BankInvite invite) {
        synchronized (invites) {
            invites.removeIf(i -> i.targetId().equals(invite.targetId()));
            invites.add(invite);
        }
        dirty = true;
    }

    public void removeInvite(final BankInvite invite) {
        synchronized (invites) {
            invites.remove(invite);
        }
        dirty = true;
    }

    public void removeInvite(final UUID targetId) {
        synchronized (invites) {
            invites.removeIf(i -> i.targetId().equals(targetId));
        }
        dirty = true;
    }

    public Optional<BankInvite> getInvite(final UUID targetId) {
        synchronized (invites) {
            for (final BankInvite invite : invites) {
                if (invite.targetId().equals(targetId) && !invite.isExpired()) {
                    return Optional.of(invite);
                }
            }
            return Optional.empty();
        }
    }

    public List<BankWithdrawalRequest> withdrawalRequests() {
        synchronized (withdrawalRequests) {
            return withdrawalRequests;
        }
    }

    public void setWithdrawalRequests(final List<BankWithdrawalRequest> list) {
        synchronized (withdrawalRequests) {
            withdrawalRequests.clear();
            if (list != null) {
                withdrawalRequests.addAll(list);
            }
        }
        dirty = true;
    }

    public void addWithdrawalRequest(final BankWithdrawalRequest request) {
        synchronized (withdrawalRequests) {
            withdrawalRequests.add(request);
        }
        dirty = true;
    }

    public Optional<BankWithdrawalRequest> getWithdrawalRequest(final String requestId) {
        synchronized (withdrawalRequests) {
            for (final BankWithdrawalRequest request : withdrawalRequests) {
                if (request.id().equalsIgnoreCase(requestId) && !request.isExpired()) {
                    return Optional.of(request);
                }
            }
            return Optional.empty();
        }
    }

    public void updateWithdrawalRequest(final BankWithdrawalRequest request) {
        synchronized (withdrawalRequests) {
            for (int i = 0; i < withdrawalRequests.size(); i++) {
                if (withdrawalRequests.get(i).id().equalsIgnoreCase(request.id())) {
                    withdrawalRequests.set(i, request);
                    dirty = true;
                    return;
                }
            }
        }
    }

    public List<BankWithdrawalRequest> pendingWithdrawalRequests() {
        pruneExpired();
        synchronized (withdrawalRequests) {
            final List<BankWithdrawalRequest> requests = new ArrayList<>();
            for (final BankWithdrawalRequest request : withdrawalRequests) {
                if (request.isPending()) {
                    requests.add(request);
                }
            }
            return requests;
        }
    }

    public void addAudit(final String entry, final int cap) {
        if (!this.auditEnabled) {
            return;
        }
        final String safe = entry == null ? "" : entry.replace('\n', ' ').replace('\r', ' ');
        synchronized (this.auditLog) {
            this.auditLog.add(this.auditSequence.getAndIncrement() + "|" + System.currentTimeMillis() + "|" + safe);
            while (this.auditLog.size() > auditCap) {
                this.auditLog.remove(0);
            }
        }
        this.dirty = true;
    }

    public void addAudit(final String entry) {
        if (!this.auditEnabled) {
            return;
        }
        final String safe = entry == null ? "" : entry.replace('\n', ' ').replace('\r', ' ');
        synchronized (this.auditLog) {
            this.auditLog.add(this.auditSequence.getAndIncrement() + "|" + System.currentTimeMillis() + "|" + safe);
            while (this.auditLog.size() > auditCap) {
                this.auditLog.remove(0);
            }
        }
        this.dirty = true;
    }

    public boolean isAuditEnabled() {
        return this.auditEnabled;
    }

    public void setAuditEnabled(final boolean auditEnabled) {
        this.auditEnabled = auditEnabled;
        this.dirty = true;
    }

    public AtomicInteger auditSequence() {
        return this.auditSequence;
    }

    public String findAudit(final String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        synchronized (this.auditLog) {
            for (int i = this.auditLog.size() - 1; i >= 0; i--) {
                final String entry = this.auditLog.get(i);
                if (entry.startsWith(id + "|")) {
                    return entry;
                }
            }
            try {
                final int index = Integer.parseInt(id);
                if (index >= 1 && index <= this.auditLog.size()) {
                    return this.auditLog.get(index - 1);
                }
            } catch (final NumberFormatException ignored) {
            }
        }
        return null;
    }

    public static String formatAudit(final String entry) {
        if (entry == null) {
            return "";
        }
        final String[] parts = entry.split("\\|", 3);
        if (parts.length == 3 && isDigits(parts[0]) && isDigits(parts[1])) {
            return "#" + parts[0] + " " + parts[2];
        }
        return entry;
    }

    private static boolean isDigits(final String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    public boolean canAddMember() {
        return this.memberLimit < 0 || this.members.size() < this.memberLimit;
    }

    public int memberLimit() {
        return this.memberLimit;
    }

    public void setMemberLimit(final int memberLimit) {
        this.memberLimit = memberLimit;
        this.dirty = true;
    }

    public double upkeepPercent() {
        return this.upkeepPercent;
    }

    public void setUpkeepPercent(final double upkeepPercent) {
        this.upkeepPercent = upkeepPercent;
        this.dirty = true;
    }

    public double upkeepCap() {
        return this.upkeepCap;
    }

    public void setUpkeepCap(final double upkeepCap) {
        this.upkeepCap = upkeepCap;
        this.dirty = true;
    }

    public double interestPercent() {
        return this.interestPercent;
    }

    public void setInterestPercent(final double interestPercent) {
        this.interestPercent = interestPercent;
        this.dirty = true;
    }

    public double interestCap() {
        return this.interestCap;
    }

    public void setInterestCap(final double interestCap) {
        this.interestCap = interestCap;
        this.dirty = true;
    }

    public int auditCap() {
        return this.auditCap;
    }

    public void setAuditCap(final int auditCap) {
        this.auditCap = Math.max(20, auditCap);
        this.dirty = true;
    }

    public double salaryAmount(final Role role) {
        if (role == null) {
            return -1D;
        }
        return switch (role) {
            case OWNER -> this.salaryOwner;
            case MANAGER -> this.salaryManager;
            case MEMBER -> this.salaryMember;
        };
    }

    public void setSalaryAmount(final Role role, final double amount) {
        if (role == null) {
            return;
        }
        final double value = amount < 0D ? -1D : amount;
        switch (role) {
            case OWNER -> this.salaryOwner = value;
            case MANAGER -> this.salaryManager = value;
            case MEMBER -> this.salaryMember = value;
        }
        this.dirty = true;
    }

    public List<String> auditLog() {
        return auditLog;
    }

    public void setAuditLog(final List<String> entries) {
        synchronized (auditLog) {
            auditLog.clear();
            if (entries != null) {
                auditLog.addAll(entries);
            }
        }
    }

    public UUID ownerId() {
        return ownerId;
    }

    public String ownerName() {
        return ownerName;
    }

    public void setOwner(final UUID newOwnerId) {
        if (newOwnerId == null || newOwnerId.equals(this.ownerId)) {
            return;
        }
        final UUID oldOwnerId = this.ownerId;
        if (oldOwnerId != null) {
            this.members.compute(oldOwnerId, (k, member) -> {
                if (member == null)
                    return new BankMember(oldOwnerId, Role.MANAGER);
                member.setRole(Role.MANAGER);
                return member;
            });
        }
        this.ownerId = newOwnerId;
        this.members.compute(newOwnerId, (k, member) -> {
            if (member == null) {
                return new BankMember(newOwnerId, Role.OWNER);
            }
            member.setRole(Role.OWNER);
            return member;
        });
        this.dirty = true;
    }

    public void setOwner(final Player newOwner) {
        if (newOwner == null) {
            return;
        }
        final UUID newOwnerId = newOwner.getUniqueId();
        if (newOwnerId.equals(this.ownerId)) {
            return;
        }
        setOwner(newOwnerId);
        final BankMember member = this.members.get(newOwnerId);
        if (member != null && (member.name() == null || member.name().isBlank())) {
            this.members.put(newOwnerId, new BankMember(newOwnerId, newOwner.getName(), Role.OWNER));
        }
        this.dirty = true;
    }

    public Type type() {
        return type;
    }

    public void setType(final Type type) {
        this.type = type == null ? Type.PERSONAL : type;
        this.dirty = true;
    }

    @Override
    public void setName(String name) {
        name = normalizeBankName(name);
        if (name == null || name.isEmpty()) {
            return;
        }
        this.name = name;
        this.dirty = true;
    }

    public double approvalThreshold() {
        return approvalThreshold;
    }

    public void setApprovalThreshold(final double approvalThreshold) {
        this.approvalThreshold = approvalThreshold;
        dirty = true;
    }

    public double dailyWithdrawLimit() {
        return dailyWithdrawLimit;
    }

    public double dailyWithdrawLimit(final UUID uuid) {
        final BankMember member = members.get(uuid);
        return member != null ? member.dailyWithdrawLimit() : dailyWithdrawLimit;
    }

    public void setDailyWithdrawLimit(final double dailyWithdrawLimit) {
        this.dailyWithdrawLimit = dailyWithdrawLimit;
        dirty = true;
    }

    public void setDailyWithdrawLimit(final UUID uuid, final double dailyWithdrawLimit) {
        final BankMember member = members.get(uuid);
        if (member != null) {
            member.setDailyWithdrawLimit(dailyWithdrawLimit);
        }
        dirty = true;
    }

    public double dailyDepositLimit() {
        return dailyDepositLimit;
    }

    public double dailyDepositLimit(final UUID uuid) {
        final BankMember member = members.get(uuid);
        return member != null ? member.dailyDepositLimit() : dailyDepositLimit;
    }

    public void setDailyDepositLimit(final double dailyDepositLimit) {
        this.dailyDepositLimit = dailyDepositLimit;
        dirty = true;
    }

    public void setDailyDepositLimit(final UUID uuid, final double dailyDepositLimit) {
        final BankMember member = members.get(uuid);
        if (member != null) {
            member.setDailyDepositLimit(dailyDepositLimit);
        }
        dirty = true;
    }

    public Map<String, Double> dailyWithdrawTotals() {
        return dailyWithdrawTotals;
    }

    public double dailyWithdrawTotal(final UUID uuid, final String currencyId) {
        final BankMember member = members.get(uuid);
        if (member != null) {
            return member.dailyWithdrawTotal(currencyId);
        }
        return 0D;
    }

    public Map<String, Double> dailyDepositTotals() {
        return dailyDepositTotals;
    }

    public double dailyDepositTotal(final UUID uuid, final String currencyId) {
        final BankMember member = members.get(uuid);
        if (member != null) {
            return member.dailyDepositTotal(currencyId);
        }
        return 0D;
    }

    public void resetDailyTotals() {
        dailyWithdrawTotals.clear();
        dailyDepositTotals.clear();
        for (final BankMember member : members.values()) {
            member.resetDailyTotals();
        }
        dirty = true;
    }
}
