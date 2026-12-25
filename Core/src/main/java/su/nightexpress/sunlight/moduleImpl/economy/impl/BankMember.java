package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.math.BigDecimal;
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

    private BigDecimal dailyWithdrawLimit = BigDecimal.valueOf(-1);
    private BigDecimal dailyDepositLimit = BigDecimal.valueOf(-1);
    private BigDecimal approvalThreshold = BigDecimal.valueOf(-1);

    private Map<String, BigDecimal> dailyWithdrawTotals = null; // per currency
    private Map<String, BigDecimal> dailyDepositTotals = null; // per currency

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

    public BigDecimal dailyWithdrawLimit() {
        return this.dailyWithdrawLimit == null ? BigDecimal.valueOf(-1) : this.dailyWithdrawLimit;
    }

    public void setDailyWithdrawLimit(final BigDecimal dailyWithdrawLimit) {
        this.dailyWithdrawLimit = dailyWithdrawLimit;
    }

    public BigDecimal dailyDepositLimit() {
        return this.dailyDepositLimit == null ? BigDecimal.valueOf(-1) : this.dailyDepositLimit;
    }

    public void setDailyDepositLimit(final BigDecimal dailyDepositLimit) {
        this.dailyDepositLimit = dailyDepositLimit;
    }

    public BigDecimal approvalThreshold() {
        return this.approvalThreshold == null ? BigDecimal.valueOf(-1) : this.approvalThreshold;
    }

    public void setApprovalThreshold(final BigDecimal approvalThreshold) {
        this.approvalThreshold = approvalThreshold;
    }

    public boolean hasDailyWithdrawLimit() {
        return this.dailyWithdrawLimit != null && this.dailyWithdrawLimit.signum() >= 0;
    }

    public boolean hasDailyDepositLimit() {
        return this.dailyDepositLimit != null && this.dailyDepositLimit.signum() >= 0;
    }

    public Map<String, BigDecimal> dailyWithdrawTotals() {
        return this.dailyWithdrawTotals;
    }

    public Map<String, BigDecimal> dailyDepositTotals() {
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

    public boolean canWithdraw(final String currencyId, final BigDecimal amount) {
        if (this.dailyWithdrawLimit == null || this.dailyWithdrawLimit.signum() < 0 || dailyWithdrawTotals == null) {
            return true;
        }
        final BigDecimal total = this.dailyWithdrawTotals.get(currencyId);
        if (total == null) {
            return amount.compareTo(this.dailyWithdrawLimit) <= 0;
        } else {
            return total.add(amount).compareTo(this.dailyWithdrawLimit) <= 0;
        }
    }

    public boolean canDeposit(final String currencyId, final BigDecimal amount) {
        if (this.dailyDepositLimit == null || this.dailyDepositLimit.signum() < 0 || dailyDepositTotals == null) {
            return true;
        }
        final BigDecimal total = this.dailyDepositTotals.get(currencyId);
        if (total == null) {
            return amount.compareTo(this.dailyDepositLimit) <= 0;
        } else {
            return total.add(amount).compareTo(this.dailyDepositLimit) <= 0;
        }
    }

    public void recordWithdraw(final String currencyId, final BigDecimal amount) {
        if (dailyWithdrawTotals == null) {
            dailyWithdrawTotals = new ConcurrentHashMap<>();
        }
        final BigDecimal total = this.dailyWithdrawTotals.get(currencyId);
        if (total == null) {
            this.dailyWithdrawTotals.put(currencyId, amount);
        } else {
            this.dailyWithdrawTotals.put(currencyId, total.add(amount));
        }
    }

    public void recordDeposit(final String currencyId, final BigDecimal amount) {
        if (dailyDepositTotals == null) {
            dailyDepositTotals = new ConcurrentHashMap<>();
        }
        final BigDecimal total = this.dailyDepositTotals.get(currencyId);
        if (total == null) {
            this.dailyDepositTotals.put(currencyId, amount);
        } else {
            this.dailyDepositTotals.put(currencyId, total.add(amount));
        }
    }

    public BigDecimal dailyWithdrawTotal(final String currencyId) {
        if (dailyWithdrawTotals == null) {
            return BigDecimal.ZERO;
        }
        final BigDecimal total = this.dailyWithdrawTotals.get(currencyId);
        return total == null ? BigDecimal.ZERO : total;
    }

    public BigDecimal dailyDepositTotal(final String currencyId) {
        if (dailyDepositTotals == null) {
            return BigDecimal.ZERO;
        }
        final BigDecimal total = this.dailyDepositTotals.get(currencyId);
        return total == null ? BigDecimal.ZERO : total;
    }

    @Override
    public int hashCode() {
        return 31 + (uuid == null ? 0 : uuid.hashCode());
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
            return other.uuid == null;
        }
        return uuid.equals(other.uuid);
    }
}
