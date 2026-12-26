package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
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
    private volatile BigDecimal dailyWithdrawLimit = BigDecimal.valueOf(-1);
    private volatile BigDecimal dailyDepositLimit = BigDecimal.valueOf(-1);
    private volatile BigDecimal approvalThreshold = BigDecimal.valueOf(-1);
    private int memberLimit = -1;

    // daily tracking (runtime reset by day; totals persisted in balances snapshot maps)
    private volatile long dailyDay = java.time.LocalDate.now().toEpochDay();

    private synchronized void ensureDailyDay() {
        final long today = java.time.LocalDate.now().toEpochDay();
        if (this.dailyDay != today) {
            this.dailyDay = today;
            this.dailyWithdrawTotals.clear();
            this.dailyDepositTotals.clear();
            this.markDirty();
        }
    }

    // per-bank economy overrides: -1 inherits the global value
    private volatile BigDecimal upkeepPercent = BigDecimal.valueOf(-1);
    private volatile BigDecimal upkeepCap = BigDecimal.valueOf(-1);
    private volatile BigDecimal interestPercent = BigDecimal.valueOf(-1);
    private volatile BigDecimal interestCap = BigDecimal.valueOf(-1);
    private volatile int auditCap = -1;

    // per-bank salary overrides by role: -1 inherits the global role salary
    private volatile BigDecimal salaryOwner = BigDecimal.valueOf(-1);
    private volatile BigDecimal salaryManager = BigDecimal.valueOf(-1);
    private volatile BigDecimal salaryMember = BigDecimal.valueOf(-1);

    // audit/tracking
    private final List<String> auditLog = Collections.synchronizedList(new ArrayList<>());
    private volatile boolean auditEnabled = true;
    private final AtomicInteger auditSequence = new AtomicInteger(0);

    private final Map<String, BigDecimal> dailyWithdrawTotals = new ConcurrentHashMap<>(); // per currency
    private final Map<String, BigDecimal> dailyDepositTotals = new ConcurrentHashMap<>(); // per currency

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
        this.markDirty();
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
        this.markDirty();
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
        this.markDirty();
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
        this.markDirty();
    }

    public void removeMember(final UUID uuid) {
        if (!ownerId.equals(uuid)) {
            members.remove(uuid);
            this.markDirty();
        }
    }

    public boolean canWithdrawAmount(final UUID uuid, final String currencyId, final BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            return false;
        }
        final BankMember member = members.get(uuid);
        if (member != null && member.hasDailyWithdrawLimit()) {
            return member.canWithdraw(currencyId, amount);
        }
        if (dailyWithdrawLimit == null || dailyWithdrawLimit.signum() < 0) {
            return true;
        }
        if (amount.compareTo(dailyWithdrawLimit) > 0) {
            return false;
        }
        final BigDecimal total = this.dailyWithdrawTotals.get(currencyId);
        if (total == null) {
            return amount.compareTo(dailyWithdrawLimit) <= 0;
        }
        return total.add(amount).compareTo(dailyWithdrawLimit) <= 0;
    }

    public boolean canWithdrawAmount(final String currencyId, final BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            return false;
        }
        if (dailyWithdrawLimit == null || dailyWithdrawLimit.signum() < 0) {
            return true;
        }
        if (amount.compareTo(dailyWithdrawLimit) > 0) {
            return false;
        }
        final BigDecimal total = this.dailyWithdrawTotals.get(currencyId);
        if (total == null) {
            return amount.compareTo(dailyWithdrawLimit) <= 0;
        }
        return total.add(amount).compareTo(dailyWithdrawLimit) <= 0;
    }

    public boolean canDepositAmount(final UUID uuid, final String currencyId, final BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            return false;
        }
        final BankMember member = members.get(uuid);
        if (member != null && member.hasDailyDepositLimit()) {
            return member.canDeposit(currencyId, amount);
        }
        if (dailyDepositLimit == null || dailyDepositLimit.signum() < 0) {
            return true;
        }
        if (amount.compareTo(dailyDepositLimit) > 0) {
            return false;
        }
        final BigDecimal total = this.dailyDepositTotals.get(currencyId);
        if (total == null) {
            return amount.compareTo(dailyDepositLimit) <= 0;
        }
        return total.add(amount).compareTo(dailyDepositLimit) <= 0;
    }

    public boolean canDepositAmount(final String currencyId, final BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            return false;
        }
        if (dailyDepositLimit == null || dailyDepositLimit.signum() < 0) {
            return true;
        }
        if (amount.compareTo(dailyDepositLimit) > 0) {
            return false;
        }
        final BigDecimal total = this.dailyDepositTotals.get(currencyId);
        if (total == null) {
            return amount.compareTo(dailyDepositLimit) <= 0;
        }
        return total.add(amount).compareTo(dailyDepositLimit) <= 0;
    }

    public synchronized void processInterest(final EconomyModule module) {
        if (interestPercent == null || interestPercent.signum() <= 0) {
            return;
        }
        // Interest is paid out of the treasury bank, never minted: the payout is
        // capped at the treasury's available balance for the currency.
        if (id.equals(EconomyService.TREASURY_BANK_ID)) {
            return;
        }
        final BankAccount treasury = module.service().getOrCreateTreasury();
        for (final Map.Entry<Currency, BigDecimal> entry : balances.entrySet()) {
            final Currency currency = entry.getKey();
            if (!currency.isUsable()) {
                continue;
            }
            final BigDecimal bal = entry.getValue() == null ? BigDecimal.ZERO : entry.getValue();
            if (bal.signum() <= 0) {
                continue;
            }
            BigDecimal interest = Utils.round2(bal.multiply(interestPercent).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
            if (interestCap != null && interestCap.signum() >= 0) {
                interest = interest.min(interestCap);
            }
            if (interest.signum() <= 0) {
                continue;
            }
            final BigDecimal maxInterest = currency.maxBalance().subtract(bal);
            if (interest.compareTo(maxInterest) > 0) {
                interest = maxInterest.max(BigDecimal.ZERO);
            }
            final BigDecimal treasuryBalance = treasury.getBalance(currency);
            interest = interest.min(treasuryBalance);
            if (interest.signum() <= 0) {
                continue;
            }
            treasury.setBalance(currency, Utils.round2(treasuryBalance.subtract(interest)));
            treasury.addAudit("interest -" + currency.format(interest) + " to " + name);
            treasury.markDirty();
            module.bankService().persistBank(treasury);
            this.balances.put(currency, Utils.round2(bal.add(interest)));
            addAudit("interest +" + currency.format(interest));
            module.transactionLogger().recordSuccess(TransactionType.INTEREST,
                    treasury, this, currency,
                    interest, BigDecimal.ZERO, BigDecimal.ZERO, interest, "bank interest");
        }
        markDirty();
    }

    public synchronized void processUpkeep(final EconomyModule module) {
        if (upkeepPercent == null || upkeepPercent.signum() <= 0) {
            return;
        }
        for (final Map.Entry<Currency, BigDecimal> entry : balances.entrySet()) {
            final Currency currency = entry.getKey();
            if (!currency.isUsable()) {
                continue;
            }
            final BigDecimal bal = entry.getValue() == null ? BigDecimal.ZERO : entry.getValue();
            if (bal.signum() <= 0) {
                continue;
            }
            BigDecimal tax = Utils.round2(bal.multiply(upkeepPercent).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
            if (upkeepCap != null && upkeepCap.signum() >= 0) {
                tax = tax.min(upkeepCap);
            }
            if (tax.signum() <= 0) {
                continue;
            }
            final BigDecimal next = bal.subtract(tax).max(currency.minBalance());
            tax = Utils.round2(bal.subtract(next));
            if (tax.signum() <= 0) {
                continue;
            }
            this.balances.put(currency, next);
            addAudit("upkeep -" + currency.format(tax));
            module.service().routeToTreasury(currency, tax, "bank_upkeep:" + id);
            module.transactionLogger().recordSuccess(TransactionType.TAX, module.service().getOrCreateTreasury(),
                    this, currency,
                    tax, BigDecimal.ZERO, BigDecimal.ZERO, tax, "bank upkeep");
        }
        markDirty();
    }

    public synchronized void recordWithdraw(final UUID uuid, final String currencyId, final BigDecimal amount) {
        if (amount == null) {
            return;
        }
        this.ensureDailyDay();
        final BankMember member = members.get(uuid);
        if (member != null) {
            member.recordWithdraw(currencyId, amount);
        }
        final BigDecimal total = this.dailyWithdrawTotals.get(currencyId);
        this.dailyWithdrawTotals.put(currencyId, total == null ? amount : total.add(amount));
        this.markDirty();
    }

    public synchronized void recordDeposit(final UUID uuid, final String currencyId, final BigDecimal amount) {
        if (amount == null) {
            return;
        }
        this.ensureDailyDay();
        final BankMember member = members.get(uuid);
        if (member != null) {
            member.recordDeposit(currencyId, amount);
        }
        final BigDecimal total = this.dailyDepositTotals.get(currencyId);
        this.dailyDepositTotals.put(currencyId, total == null ? amount : total.add(amount));
        this.markDirty();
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
                    this.markDirty();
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
        this.markDirty();
    }

    public void addInvite(final BankInvite invite) {
        synchronized (invites) {
            invites.removeIf(i -> i.targetId().equals(invite.targetId()));
            invites.add(invite);
        }
        this.markDirty();
    }

    public void removeInvite(final BankInvite invite) {
        synchronized (invites) {
            invites.remove(invite);
        }
        this.markDirty();
    }

    public void removeInvite(final UUID targetId) {
        synchronized (invites) {
            invites.removeIf(i -> i.targetId().equals(targetId));
        }
        this.markDirty();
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
        this.markDirty();
    }

    public void addWithdrawalRequest(final BankWithdrawalRequest request) {
        synchronized (withdrawalRequests) {
            withdrawalRequests.add(request);
        }
        this.markDirty();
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
                    this.markDirty();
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
        this.markDirty();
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
        this.markDirty();
    }

    public boolean isAuditEnabled() {
        return this.auditEnabled;
    }

    public void setAuditEnabled(final boolean auditEnabled) {
        this.auditEnabled = auditEnabled;
        this.markDirty();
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
        this.markDirty();
    }

    public BigDecimal upkeepPercent() {
        return this.upkeepPercent;
    }

    public void setUpkeepPercent(final BigDecimal upkeepPercent) {
        this.upkeepPercent = upkeepPercent;
        this.markDirty();
    }

    public BigDecimal upkeepCap() {
        return this.upkeepCap;
    }

    public void setUpkeepCap(final BigDecimal upkeepCap) {
        this.upkeepCap = upkeepCap;
        this.markDirty();
    }

    public BigDecimal interestPercent() {
        return this.interestPercent;
    }

    public void setInterestPercent(final BigDecimal interestPercent) {
        this.interestPercent = interestPercent;
        this.markDirty();
    }

    public BigDecimal interestCap() {
        return this.interestCap;
    }

    public void setInterestCap(final BigDecimal interestCap) {
        this.interestCap = interestCap;
        this.markDirty();
    }

    public int auditCap() {
        return this.auditCap;
    }

    public void setAuditCap(final int auditCap) {
        this.auditCap = Math.max(20, auditCap);
        this.markDirty();
    }

    public BigDecimal salaryAmount(final Role role) {
        if (role == null) {
            return BigDecimal.valueOf(-1);
        }
        return switch (role) {
            case OWNER -> this.salaryOwner == null ? BigDecimal.valueOf(-1) : this.salaryOwner;
            case MANAGER -> this.salaryManager == null ? BigDecimal.valueOf(-1) : this.salaryManager;
            case MEMBER -> this.salaryMember == null ? BigDecimal.valueOf(-1) : this.salaryMember;
        };
    }

    public void setSalaryAmount(final Role role, final BigDecimal amount) {
        if (role == null) {
            return;
        }
        final BigDecimal value = amount == null || amount.signum() < 0 ? BigDecimal.valueOf(-1) : amount;
        switch (role) {
            case OWNER -> this.salaryOwner = value;
            case MANAGER -> this.salaryManager = value;
            case MEMBER -> this.salaryMember = value;
        }
        this.markDirty();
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
        this.markDirty();
    }

    public void setOwner(final Player newOwner) {
        if (newOwner == null) {
            return;
        }
        final UUID newOwnerId = newOwner.getUniqueId();
        if (newOwnerId.equals(this.ownerId)) {
            return;
        }
        this.ownerName = newOwner.getName() == null ? this.ownerName : newOwner.getName();
        setOwner(newOwnerId);
    }

    public Type type() {
        return type;
    }

    public void setType(final Type type) {
        this.type = type == null ? Type.PERSONAL : type;
        this.markDirty();
    }

    @Override
    public void setName(String name) {
        name = normalizeBankName(name);
        if (name == null || name.isEmpty()) {
            return;
        }
        this.name = name;
        this.markDirty();
    }

    public BigDecimal approvalThreshold() {
        return approvalThreshold;
    }

    public void setApprovalThreshold(final BigDecimal approvalThreshold) {
        this.approvalThreshold = approvalThreshold;
        this.markDirty();
    }

    public BigDecimal dailyWithdrawLimit() {
        return dailyWithdrawLimit;
    }

    public BigDecimal dailyWithdrawLimit(final UUID uuid) {
        final BankMember member = members.get(uuid);
        return member != null ? member.dailyWithdrawLimit() : dailyWithdrawLimit;
    }

    public void setDailyWithdrawLimit(final BigDecimal dailyWithdrawLimit) {
        this.dailyWithdrawLimit = dailyWithdrawLimit;
        this.markDirty();
    }

    public void setDailyWithdrawLimit(final UUID uuid, final BigDecimal dailyWithdrawLimit) {
        final BankMember member = members.get(uuid);
        if (member != null) {
            member.setDailyWithdrawLimit(dailyWithdrawLimit);
        }
        this.markDirty();
    }

    public BigDecimal dailyDepositLimit() {
        return dailyDepositLimit;
    }

    public BigDecimal dailyDepositLimit(final UUID uuid) {
        final BankMember member = members.get(uuid);
        return member != null ? member.dailyDepositLimit() : dailyDepositLimit;
    }

    public void setDailyDepositLimit(final BigDecimal dailyDepositLimit) {
        this.dailyDepositLimit = dailyDepositLimit;
        this.markDirty();
    }

    public void setDailyDepositLimit(final UUID uuid, final BigDecimal dailyDepositLimit) {
        final BankMember member = members.get(uuid);
        if (member != null) {
            member.setDailyDepositLimit(dailyDepositLimit);
        }
        this.markDirty();
    }

    public Map<String, BigDecimal> dailyWithdrawTotals() {
        return dailyWithdrawTotals;
    }

    public BigDecimal dailyWithdrawTotal(final UUID uuid, final String currencyId) {
        final BankMember member = members.get(uuid);
        if (member != null) {
            return member.dailyWithdrawTotal(currencyId);
        }
        return BigDecimal.ZERO;
    }

    public Map<String, BigDecimal> dailyDepositTotals() {
        return dailyDepositTotals;
    }

    public BigDecimal dailyDepositTotal(final UUID uuid, final String currencyId) {
        final BankMember member = members.get(uuid);
        if (member != null) {
            return member.dailyDepositTotal(currencyId);
        }
        return BigDecimal.ZERO;
    }

    public void resetDailyTotals() {
        dailyWithdrawTotals.clear();
        dailyDepositTotals.clear();
        for (final BankMember member : members.values()) {
            member.resetDailyTotals();
        }
        this.markDirty();
    }
}
