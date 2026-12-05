package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class BankAccount {

    public enum Role { OWNER, MANAGER, MEMBER }
    public enum Type { PERSONAL, GUILD, COMPANY, GOVERNMENT }

    private final String id;
    private String name;
    private UUID ownerId;
    private Type type = Type.PERSONAL;
    private boolean frozen = false;
    private final Map<UUID, Role> members = new ConcurrentHashMap<>();
    private final Map<UUID, EnumSet<BankPerm>> memberPerms = new ConcurrentHashMap<>();
    private final Map<String, Double> balances = new ConcurrentHashMap<>();

    // limits/controls: -1 disables
    private double dailyWithdrawLimit = -1D;
    private double dailyDepositLimit = -1D;
    private final Map<UUID, Double> memberDailyWithdrawLimit = new ConcurrentHashMap<>();
    private double approvalThreshold = -1D;

    // audit/tracking
    private final List<String> auditLog = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, Double> dailyWithdrawTotals = new ConcurrentHashMap<>(); // yyyy-MM-dd|currency
    private final Map<String, Double> dailyDepositTotals = new ConcurrentHashMap<>(); // yyyy-MM-dd|currency
    private final Map<String, Double> memberDailyWithdrawTotals = new ConcurrentHashMap<>(); // yyyy-MM-dd|currency|uuid

    private final List<BankInvite> invites = Collections.synchronizedList(new ArrayList<>());
    private final List<BankWithdrawalRequest> withdrawalRequests = Collections.synchronizedList(new ArrayList<>());

    private boolean dirty;

    public BankAccount(String id, String name, UUID ownerId) {
        this.id = id.toLowerCase(Locale.ROOT);
        this.name = name;
        this.ownerId = ownerId;
        this.members.put(ownerId, Role.OWNER);
        this.memberPerms.put(ownerId, BankPerm.defaults(Role.OWNER));
    }

    public boolean hasPerm(UUID uuid, BankPerm perm) {
        if (uuid == null || perm == null) return false;
        if (ownerId.equals(uuid)) return true;
        EnumSet<BankPerm> perms = memberPerms.get(uuid);
        if (perms != null) return perms.contains(perm);
        Role role = members.get(uuid);
        return role != null && BankPerm.defaults(role).contains(perm);
    }

    public EnumSet<BankPerm> getPerms(UUID uuid) {
        if (uuid == null) return EnumSet.noneOf(BankPerm.class);
        if (ownerId.equals(uuid)) return EnumSet.allOf(BankPerm.class);
        EnumSet<BankPerm> perms = memberPerms.get(uuid);
        if (perms != null) return EnumSet.copyOf(perms);
        Role role = members.get(uuid);
        return role == null ? EnumSet.noneOf(BankPerm.class) : BankPerm.defaults(role);
    }

    public void setPerms(UUID uuid, EnumSet<BankPerm> perms) {
        if (uuid == null) return;
        if (perms == null || perms.isEmpty()) memberPerms.remove(uuid);
        else memberPerms.put(uuid, EnumSet.copyOf(perms));
        dirty = true;
    }

    public void setPerm(UUID uuid, BankPerm perm, boolean enabled) {
        if (uuid == null || perm == null) return;
        EnumSet<BankPerm> perms = EnumSet.copyOf(getPerms(uuid));
        if (enabled) perms.add(perm); else perms.remove(perm);
        memberPerms.put(uuid, perms);
        dirty = true;
    }

    public void resetPermsToRole(UUID uuid) {
        Role role = members.get(uuid);
        if (role == null) memberPerms.remove(uuid);
        else memberPerms.put(uuid, BankPerm.defaults(role));
        dirty = true;
    }

    public boolean canDeposit(UUID uuid) {
        return hasPerm(uuid, BankPerm.DEPOSIT);
    }

    public boolean canWithdraw(UUID uuid) {
        return hasPerm(uuid, BankPerm.WITHDRAW);
    }

    public boolean canManage(UUID uuid) {
        return ownerId.equals(uuid) || hasPerm(uuid, BankPerm.MANAGE_SETTINGS) || hasPerm(uuid, BankPerm.MANAGE_ROLES) || hasPerm(uuid, BankPerm.MANAGE_MEMBERS);
    }

    public boolean isOwner(UUID uuid) { return ownerId.equals(uuid); }

    public boolean canInvite(UUID uuid) { return hasPerm(uuid, BankPerm.INVITE) || hasPerm(uuid, BankPerm.MANAGE_MEMBERS); }
    public boolean canApprove(UUID uuid) { return ownerId.equals(uuid) || hasPerm(uuid, BankPerm.APPROVE_REQUESTS); }
    public boolean canViewAudit(UUID uuid) { return ownerId.equals(uuid) || hasPerm(uuid, BankPerm.VIEW_AUDIT) || hasPerm(uuid, BankPerm.MANAGE_SETTINGS); }
    public boolean canManageSettings(UUID uuid) { return ownerId.equals(uuid) || hasPerm(uuid, BankPerm.MANAGE_SETTINGS); }

    public double getBalance(String currencyId) {
        return balances.getOrDefault(currencyId.toLowerCase(Locale.ROOT), 0D);
    }

    public void setBalance(String currencyId, double amount) {
        balances.put(currencyId.toLowerCase(Locale.ROOT), amount);
        dirty = true;
    }

    public void addAudit(String entry) {
        auditLog.add(System.currentTimeMillis() + "|" + entry);
        while (auditLog.size() > 200) auditLog.remove(0);
        dirty = true;
    }

    public List<String> getAuditLog() { synchronized (auditLog) { return new ArrayList<>(auditLog); } }
    public void setAuditLog(List<String> entries) { synchronized (auditLog) { auditLog.clear(); if (entries!=null) auditLog.addAll(entries); } }

    private String dayCur(String currencyId) { return LocalDate.now() + "|" + currencyId.toLowerCase(Locale.ROOT); }
    private String dayCurUser(String currencyId, UUID uuid) { return LocalDate.now() + "|" + currencyId.toLowerCase(Locale.ROOT) + "|" + uuid; }

    public synchronized boolean canWithdrawAmount(UUID actor, String currencyId, double amount) {
        if (amount <= 0D) return false;
        String dk = dayCur(currencyId);
        double used = dailyWithdrawTotals.getOrDefault(dk, 0D);
        if (dailyWithdrawLimit >= 0D && used + amount > dailyWithdrawLimit) return false;
        double per = memberDailyWithdrawLimit.getOrDefault(actor, -1D);
        if (per >= 0D) {
            String mk = dayCurUser(currencyId, actor);
            double mused = memberDailyWithdrawTotals.getOrDefault(mk, 0D);
            if (mused + amount > per) return false;
        }
        return true;
    }

    public synchronized boolean canDepositAmount(String currencyId, double amount) {
        if (amount <= 0D) return false;
        if (dailyDepositLimit < 0D) return true;
        String dk = dayCur(currencyId);
        double used = dailyDepositTotals.getOrDefault(dk, 0D);
        return used + amount <= dailyDepositLimit;
    }

    public synchronized void recordWithdraw(UUID actor, String currencyId, double amount) {
        String dk = dayCur(currencyId);
        dailyWithdrawTotals.merge(dk, amount, Double::sum);
        String mk = dayCurUser(currencyId, actor);
        memberDailyWithdrawTotals.merge(mk, amount, Double::sum);
        dirty = true;
    }

    public synchronized void recordDeposit(String currencyId, double amount) {
        String dk = dayCur(currencyId);
        dailyDepositTotals.merge(dk, amount, Double::sum);
        dirty = true;
    }

    public synchronized void pruneOldDaily() {
        String today = LocalDate.now().toString();
        dailyWithdrawTotals.keySet().removeIf(k -> !k.startsWith(today + "|"));
        dailyDepositTotals.keySet().removeIf(k -> !k.startsWith(today + "|"));
        memberDailyWithdrawTotals.keySet().removeIf(k -> !k.startsWith(today + "|"));
    }

    public void pruneExpired() {
        synchronized (invites) { invites.removeIf(BankInvite::isExpired); }
        synchronized (withdrawalRequests) {
            for (int i = 0; i < withdrawalRequests.size(); i++) {
                BankWithdrawalRequest r = withdrawalRequests.get(i);
                if ("PENDING".equalsIgnoreCase(r.status()) && r.expiresAt() > 0L && System.currentTimeMillis() > r.expiresAt()) {
                    withdrawalRequests.set(i, r.withStatus("EXPIRED", null, "expired"));
                    dirty = true;
                }
            }
        }
    }

    public List<BankInvite> getInvites() { synchronized (invites) { return new ArrayList<>(invites); } }
    public void setInvites(List<BankInvite> list) { synchronized (invites) { invites.clear(); if (list != null) invites.addAll(list); } dirty = true; }
    public void addInvite(BankInvite invite) { synchronized (invites) { invites.removeIf(i -> i.targetId().equals(invite.targetId())); invites.add(invite); } dirty = true; }
    public void removeInvite(UUID targetId) { synchronized (invites) { invites.removeIf(i -> i.targetId().equals(targetId)); } dirty = true; }
    public Optional<BankInvite> getInvite(UUID targetId) { synchronized (invites) { return invites.stream().filter(i -> i.targetId().equals(targetId) && !i.isExpired()).findFirst(); } }

    public List<BankWithdrawalRequest> getWithdrawalRequests() { synchronized (withdrawalRequests) { return new ArrayList<>(withdrawalRequests); } }
    public void setWithdrawalRequests(List<BankWithdrawalRequest> list) { synchronized (withdrawalRequests) { withdrawalRequests.clear(); if (list != null) withdrawalRequests.addAll(list); } dirty = true; }
    public void addWithdrawalRequest(BankWithdrawalRequest request) { synchronized (withdrawalRequests) { withdrawalRequests.add(request); } dirty = true; }
    public Optional<BankWithdrawalRequest> getWithdrawalRequest(String requestId) {
        synchronized (withdrawalRequests) { return withdrawalRequests.stream().filter(r -> r.id().equalsIgnoreCase(requestId)).findFirst(); }
    }
    public void updateWithdrawalRequest(BankWithdrawalRequest request) {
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
    public List<BankWithdrawalRequest> getPendingWithdrawalRequests() {
        pruneExpired();
        synchronized (withdrawalRequests) {
            return withdrawalRequests.stream().filter(BankWithdrawalRequest::isPending).collect(Collectors.toList());
        }
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; this.dirty = true; }
    public UUID getOwnerId() { return ownerId; }
    public void setOwnerId(UUID ownerId) {
        UUID old = this.ownerId;
        this.ownerId = ownerId;
        this.members.put(ownerId, Role.OWNER);
        this.memberPerms.put(ownerId, BankPerm.defaults(Role.OWNER));
        if (old != null && !old.equals(ownerId) && members.get(old) == Role.OWNER) {
            members.put(old, Role.MANAGER);
            memberPerms.put(old, BankPerm.defaults(Role.MANAGER));
        }
        this.dirty = true;
    }
    public Type getType() { return type; }
    public void setType(Type type) { this.type = type == null ? Type.PERSONAL : type; this.dirty = true; }
    public boolean isFrozen() { return frozen; }
    public void setFrozen(boolean frozen) { this.frozen = frozen; this.dirty = true; }
    public Map<UUID, Role> getMembers() { return new HashMap<>(members); }
    public void setMember(UUID uuid, Role role) {
        members.put(uuid, role);
        memberPerms.put(uuid, BankPerm.defaults(role));
        dirty = true;
    }
    public void removeMember(UUID uuid) {
        if (!ownerId.equals(uuid)) {
            members.remove(uuid);
            memberPerms.remove(uuid);
            memberDailyWithdrawLimit.remove(uuid);
            dirty = true;
        }
    }
    public Map<String, Double> getBalances() { return new HashMap<>(balances); }

    public double getDailyWithdrawLimit() { return dailyWithdrawLimit; }
    public void setDailyWithdrawLimit(double dailyWithdrawLimit) { this.dailyWithdrawLimit = dailyWithdrawLimit; dirty = true; }
    public double getDailyDepositLimit() { return dailyDepositLimit; }
    public void setDailyDepositLimit(double dailyDepositLimit) { this.dailyDepositLimit = dailyDepositLimit; dirty = true; }
    public Map<UUID, Double> getMemberDailyWithdrawLimit() { return new HashMap<>(memberDailyWithdrawLimit); }
    public void setMemberDailyWithdrawLimit(UUID member, double limit) { if (limit < 0) memberDailyWithdrawLimit.remove(member); else memberDailyWithdrawLimit.put(member, limit); dirty = true; }
    public double getApprovalThreshold() { return approvalThreshold; }
    public void setApprovalThreshold(double approvalThreshold) { this.approvalThreshold = approvalThreshold; dirty = true; }

    public Map<String, Double> getDailyWithdrawTotals() { return new HashMap<>(dailyWithdrawTotals); }
    public Map<String, Double> getDailyDepositTotals() { return new HashMap<>(dailyDepositTotals); }
    public Map<String, Double> getMemberDailyWithdrawTotals() { return new HashMap<>(memberDailyWithdrawTotals); }
    public void setDailyWithdrawTotals(Map<String, Double> map) { dailyWithdrawTotals.clear(); if (map!=null) dailyWithdrawTotals.putAll(map); }
    public void setDailyDepositTotals(Map<String, Double> map) { dailyDepositTotals.clear(); if (map!=null) dailyDepositTotals.putAll(map); }
    public void setMemberDailyWithdrawTotals(Map<String, Double> map) { memberDailyWithdrawTotals.clear(); if (map!=null) memberDailyWithdrawTotals.putAll(map); }

    public boolean isDirty() { return dirty; }
    public void markDirty() { dirty = true; }
    public void markClean() { dirty = false; }
}
