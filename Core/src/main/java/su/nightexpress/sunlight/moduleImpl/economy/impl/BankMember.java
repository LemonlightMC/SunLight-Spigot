package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm.Role;

public class BankMember {

    private String name;
    private UUID uuid;
    private Role role;
    private EnumSet<BankPerm> perms;

    private double dailyWithdrawLimit = -1D;
    private double dailyDepositLimit = -1D;
    private double approvalThreshold = -1D;

    private Map<String, Double> dailyWithdrawTotals = null; // per currency
    private Map<String, Double> dailyDepositTotals = null; // per currency

    // No-arg constructor for Gson deserialization.
    @SuppressWarnings("unused")
    private BankMember() {
    }

    public BankMember(final UUID uuid, final String name, final Role role, final EnumSet<BankPerm> perms) {
        if (uuid == null) {
            throw new IllegalArgumentException("Bank Member UUID cannot be null or blank");
        }
        this.name = name;
        this.uuid = uuid;
        this.role = role == null ? Role.MEMBER : role;
        this.perms = perms;
    }

    public BankMember(final UUID uuid, final String name, final Role role) {
        this(uuid, name, role, null);
    }

    public BankMember(final UUID uuid, final Role role) {
        this(uuid, null, role, null);
    }

    public boolean hasPerm(final BankPerm perm) {
        if (perms != null) {
            return perms.contains(perm);
        }
        return Role.hasPerm(role, perm);
    }

    public boolean hasPerm(final BankPerm perm, final Role role) {
        if (perms != null) {
            return perms.contains(perm);
        }
        return Role.hasPerm(role, perm);
    }

    public EnumSet<BankPerm> effectivePerms() {
        if (perms != null) {
            return perms;
        }
        return Role.defaults(role);
    }

    public void setPerms(final EnumSet<BankPerm> perms) {
        if (perms == null || perms.isEmpty()) {
            this.perms = null;
        } else {
            this.perms = perms;
        }
    }

    public void setPerm(final BankPerm perm, final boolean value) {
        if (perms == null) {
            perms = role.defaults();
        }
        if (value) {
            perms.add(perm);
        } else {
            perms.remove(perm);
        }
    }

    public void resetPermsToRole() {
        perms = null;
    }

    public boolean isOwner() {
        return Role.OWNER.equals(role);
    }

    public String name() {
        return this.name;
    }

    public UUID uuid() {
        return this.uuid;
    }

    public Role role() {
        return this.role;
    }

    public String roleName() {
        return this.role.name().toLowerCase();
    }

    public void setRole(final Role role) {
        this.role = role;
    }

    public EnumSet<BankPerm> perms() {
        return this.perms;
    }

    public double dailyWithdrawLimit() {
        return this.dailyWithdrawLimit;
    }

    public void setDailyWithdrawLimit(final double dailyWithdrawLimit) {
        this.dailyWithdrawLimit = dailyWithdrawLimit;
    }

    public double dailyDepositLimit() {
        return this.dailyDepositLimit;
    }

    public void setDailyDepositLimit(final double dailyDepositLimit) {
        this.dailyDepositLimit = dailyDepositLimit;
    }

    public double approvalThreshold() {
        return this.approvalThreshold;
    }

    public void setApprovalThreshold(final double approvalThreshold) {
        this.approvalThreshold = approvalThreshold;
    }

    public boolean hasDailyWithdrawLimit() {
        return this.dailyWithdrawLimit >= 0D;
    }

    public boolean hasDailyDepositLimit() {
        return this.dailyDepositLimit >= 0D;
    }

    public Map<String, Double> dailyWithdrawTotals() {
        return this.dailyWithdrawTotals;
    }

    public Map<String, Double> dailyDepositTotals() {
        return this.dailyDepositTotals;
    }

    public void resetDailyTotals() {
        if (this.dailyWithdrawTotals != null) {
            this.dailyWithdrawTotals.clear();
        }
        if (this.dailyDepositTotals != null) {
            this.dailyDepositTotals.clear();
        }
    }

    public boolean canWithdraw(final String currencyId, final double amount) {
        if (this.dailyWithdrawLimit < 0D || dailyWithdrawTotals == null) {
            return true;
        }
        final Double total = this.dailyWithdrawTotals.get(currencyId);
        if (total == null) {
            return amount <= this.dailyWithdrawLimit;
        } else {
            return total + amount <= this.dailyWithdrawLimit;
        }
    }

    public boolean canDeposit(final String currencyId, final double amount) {
        if (this.dailyDepositLimit < 0D || dailyDepositTotals == null) {
            return true;
        }
        final Double total = this.dailyDepositTotals.get(currencyId);
        if (total == null) {
            return amount <= this.dailyDepositLimit;
        } else {
            return total + amount <= this.dailyDepositLimit;
        }
    }

    public void recordWithdraw(final String currencyId, final double amount) {
        if (dailyWithdrawTotals == null) {
            dailyWithdrawTotals = new ConcurrentHashMap<>();
        }
        final Double total = this.dailyWithdrawTotals.get(currencyId);
        if (total == null) {
            this.dailyWithdrawTotals.put(currencyId, amount);
        } else {
            this.dailyWithdrawTotals.put(currencyId, total + amount);
        }
    }

    public void recordDeposit(final String currencyId, final double amount) {
        if (dailyDepositTotals == null) {
            dailyDepositTotals = new ConcurrentHashMap<>();
        }
        final Double total = this.dailyDepositTotals.get(currencyId);
        if (total == null) {
            this.dailyDepositTotals.put(currencyId, amount);
        } else {
            this.dailyDepositTotals.put(currencyId, total + amount);
        }
    }

    public double dailyWithdrawTotal(final String currencyId) {
        if (dailyWithdrawTotals == null) {
            return 0;
        }
        final Double total = this.dailyWithdrawTotals.get(currencyId);
        if (total == null) {
            return 0D;
        } else {
            return total;
        }
    }

    public double dailyDepositTotal(final String currencyId) {
        if (dailyDepositTotals == null) {
            return 0;
        }
        final Double total = this.dailyDepositTotals.get(currencyId);
        if (total == null) {
            return 0D;
        } else {
            return total;
        }
    }

    @Override
    public int hashCode() {
        return 31 + uuid.hashCode();
    }

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        final BankMember other = (BankMember) obj;
        if (uuid == null) {
            if (other.uuid != null) {
                return false;
            }
        } else if (!uuid.equals(other.uuid)) {
            return false;
        }
        return true;
    }

}
