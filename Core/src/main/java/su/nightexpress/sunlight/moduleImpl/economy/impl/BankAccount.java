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

import org.bukkit.entity.Player;

import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm.Role;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest.BankWithdrawalStatus;

public class BankAccount {

    public enum Type {
        PERSONAL, GUILD, COMPANY, GOVERNMENT
    }

    private String id;
    private volatile String name;
    private volatile UUID ownerId;
    private volatile Type type = Type.PERSONAL;
    private volatile boolean frozen = false;
    private final Map<UUID, BankMember> members = new ConcurrentHashMap<>();
    private final Map<String, Double> balances = new ConcurrentHashMap<>();

    // limits/controls: -1 disables
    private volatile double dailyWithdrawLimit = -1D;
    private volatile double dailyDepositLimit = -1D;
    private volatile double approvalThreshold = -1D;
    private int memberLimit = -1;

    // audit/tracking
    private final List<String> auditLog = Collections.synchronizedList(new ArrayList<>());

    private final Map<String, Double> dailyWithdrawTotals = new ConcurrentHashMap<>(); // per currency
    private final Map<String, Double> dailyDepositTotals = new ConcurrentHashMap<>(); // per currency

    private final List<BankInvite> invites = Collections.synchronizedList(new ArrayList<>());
    private final List<BankWithdrawalRequest> withdrawalRequests = Collections.synchronizedList(new ArrayList<>());

    private transient volatile boolean dirty;

    // No-arg constructor for Gson deserialization.
    @SuppressWarnings("unused")
    private BankAccount() {
    }

    public BankAccount(final String id, final String name, final UUID ownerId) {
        this.id = id.toLowerCase(Locale.ROOT);
        this.name = name;
        this.ownerId = ownerId;
        this.members.put(ownerId, new BankMember(ownerId, Role.OWNER));
    }

    public BankAccount(final String id, final String name, final UUID ownerId, final Type type) {
        this.id = id.toLowerCase(Locale.ROOT);
        this.name = name;
        this.ownerId = ownerId;
        this.type = type == null ? Type.PERSONAL : type;
        this.members.put(ownerId, new BankMember(ownerId, Role.OWNER));
    }

    public BankAccount(final String id, final String name, final Player owner) {
        this.id = id.toLowerCase(Locale.ROOT);
        this.name = name;
        this.ownerId = owner.getUniqueId();
        this.members.put(ownerId, new BankMember(ownerId, owner.getName(), Role.OWNER));
    }

    public BankAccount(final String id, final String name, final Player owner, final Type type) {
        this.id = id.toLowerCase(Locale.ROOT);
        this.name = name;
        this.ownerId = owner.getUniqueId();
        this.type = type == null ? Type.PERSONAL : type;
        this.members.put(ownerId, new BankMember(ownerId, owner.getName(), Role.OWNER));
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

    public Map<String, Double> balances() {
        return balances;
    }

    public double getBalance(final String currencyId) {
        return balances.getOrDefault(Currency.prepare(currencyId), 0D);
    }

    public void setBalance(final String currencyId, final double amount) {
        balances.put(Currency.prepare(currencyId), amount);
        dirty = true;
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

    public void addAudit(final String entry) {
        addAudit(entry, 200);
    }

    public void addAudit(final String entry, final int cap) {
        final String safe = entry == null ? "" : entry.replace('\n', ' ').replace('\r', ' ');
        synchronized (this.auditLog) {
            this.auditLog.add(System.currentTimeMillis() + "|" + safe);
            final int limit = Math.max(20, cap);
            while (this.auditLog.size() > limit) {
                this.auditLog.remove(0);
            }
        }
        this.dirty = true;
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

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public void setName(final String name) {
        if (name == null || name.isBlank())
            return;
        this.name = name;
        this.dirty = true;
    }

    public UUID ownerId() {
        return ownerId;
    }

    public String ownerName() {
        final BankMember owner = this.ownerId == null ? null : this.members.get(this.ownerId);
        if (owner != null && owner.name() != null && !owner.name().isBlank()) {
            return owner.name();
        }
        if (this.ownerId == null) {
            return "Unknown";
        }
        final org.bukkit.OfflinePlayer off = org.bukkit.Bukkit.getOfflinePlayer(this.ownerId);
        return off.getName() != null ? off.getName() : this.ownerId.toString();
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
        if (newOwner == null)
            return;
        final UUID newOwnerId = newOwner.getUniqueId();
        if (newOwnerId.equals(this.ownerId))
            return;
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

    public String typeName() {
        return type.name().toLowerCase();
    }

    public void setType(final Type type) {
        this.type = type == null ? Type.PERSONAL : type;
        this.dirty = true;
    }

    public boolean isFrozen() {
        return frozen;
    }

    public void setFrozen(final boolean frozen) {
        this.frozen = frozen;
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

    public boolean isDirty() {
        return dirty;
    }

    public void markDirty() {
        dirty = true;
    }

    public void markClean() {
        dirty = false;
    }

}
