package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class BankAccount {

    public enum Role { OWNER, MANAGER, MEMBER }
    public enum Type { PERSONAL, GUILD, COMPANY, GOVERNMENT }

    private final String id;
    private String name;
    private UUID ownerId;
    private Type type = Type.PERSONAL;
    private final Map<UUID, Role> members = new ConcurrentHashMap<>();
    private final Map<String, Double> balances = new ConcurrentHashMap<>();

    // limits/controls: -1 disables
    private double dailyWithdrawLimit = -1D;
    private final Map<UUID, Double> memberDailyWithdrawLimit = new ConcurrentHashMap<>();
    private double approvalThreshold = -1D; // withdrawals >= threshold require owner approval flag (stored externally in simple form)

    // audit/tracking
    private final List<String> auditLog = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, Double> dailyWithdrawTotals = new ConcurrentHashMap<>(); // yyyy-MM-dd|currency
    private final Map<String, Double> memberDailyWithdrawTotals = new ConcurrentHashMap<>(); // yyyy-MM-dd|currency|uuid

    private boolean dirty;

    public BankAccount(String id, String name, UUID ownerId) {
        this.id = id.toLowerCase(Locale.ROOT);
        this.name = name;
        this.ownerId = ownerId;
        this.members.put(ownerId, Role.OWNER);
    }

    public boolean canDeposit(UUID uuid) {
        Role role = members.get(uuid);
        return role != null;
    }

    public boolean canWithdraw(UUID uuid) {
        Role role = members.get(uuid);
        return role == Role.OWNER || role == Role.MANAGER;
    }

    public boolean canManage(UUID uuid) {
        return members.get(uuid) == Role.OWNER;
    }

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

    public synchronized void recordWithdraw(UUID actor, String currencyId, double amount) {
        String dk = dayCur(currencyId);
        dailyWithdrawTotals.merge(dk, amount, Double::sum);
        String mk = dayCurUser(currencyId, actor);
        memberDailyWithdrawTotals.merge(mk, amount, Double::sum);
        dirty = true;
    }

    public synchronized void pruneOldDaily() {
        String today = LocalDate.now().toString();
        dailyWithdrawTotals.keySet().removeIf(k -> !k.startsWith(today + "|"));
        memberDailyWithdrawTotals.keySet().removeIf(k -> !k.startsWith(today + "|"));
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; this.dirty = true; }
    public UUID getOwnerId() { return ownerId; }
    public void setOwnerId(UUID ownerId) { this.ownerId = ownerId; this.members.put(ownerId, Role.OWNER); this.dirty = true; }
    public Type getType() { return type; }
    public void setType(Type type) { this.type = type == null ? Type.PERSONAL : type; this.dirty = true; }
    public Map<UUID, Role> getMembers() { return new HashMap<>(members); }
    public void setMember(UUID uuid, Role role) { members.put(uuid, role); dirty = true; }
    public void removeMember(UUID uuid) { if (!ownerId.equals(uuid)) { members.remove(uuid); dirty = true; } }
    public Map<String, Double> getBalances() { return new HashMap<>(balances); }

    public double getDailyWithdrawLimit() { return dailyWithdrawLimit; }
    public void setDailyWithdrawLimit(double dailyWithdrawLimit) { this.dailyWithdrawLimit = dailyWithdrawLimit; dirty = true; }
    public Map<UUID, Double> getMemberDailyWithdrawLimit() { return new HashMap<>(memberDailyWithdrawLimit); }
    public void setMemberDailyWithdrawLimit(UUID member, double limit) { if (limit < 0) memberDailyWithdrawLimit.remove(member); else memberDailyWithdrawLimit.put(member, limit); dirty = true; }
    public double getApprovalThreshold() { return approvalThreshold; }
    public void setApprovalThreshold(double approvalThreshold) { this.approvalThreshold = approvalThreshold; dirty = true; }

    public Map<String, Double> getDailyWithdrawTotals() { return new HashMap<>(dailyWithdrawTotals); }
    public Map<String, Double> getMemberDailyWithdrawTotals() { return new HashMap<>(memberDailyWithdrawTotals); }
    public void setDailyWithdrawTotals(Map<String, Double> map) { dailyWithdrawTotals.clear(); if (map!=null) dailyWithdrawTotals.putAll(map); }
    public void setMemberDailyWithdrawTotals(Map<String, Double> map) { memberDailyWithdrawTotals.clear(); if (map!=null) memberDailyWithdrawTotals.putAll(map); }

    public boolean isDirty() { return dirty; }
    public void markDirty() { dirty = true; }
    public void markClean() { dirty = false; }
}
