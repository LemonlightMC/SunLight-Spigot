package su.nightexpress.sunlight.moduleImpl.economy.command;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.ArgumentSuggestions;
import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.arguments.GreedyStringArgument;
import dev.jorel.commandapi.arguments.StringArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandArgumentConstants.Target;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.*;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm.Role;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultBankPlayerTransfer;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
import su.nightexpress.sunlight.utils.Utils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.*;

public class BankCommandProvider extends CommandProvider<EconomyModule> {

    private final EconomyService service;

    public BankCommandProvider(final EconomyModule module) {
        super(module, "economy_bank");
        this.service = module.service();
    }

    @Override
    public void setup() {
        register(new CommandAPICommand("bank")
                .withFullDescription(EconomyLang.COMMAND_BANK_DESC.text())
                .withPermission(EconomyPerms.COMMAND_BANK)
                .withRequirement(s -> s instanceof Player)
                .executesPlayer((player, args) -> {
                    module.openBank((Player) player);
                    return 1;
                })
                .withAliases("banks")
                .withSubcommands(
                        new CommandAPICommand("info")
                                .withPermission(EconomyPerms.COMMAND_BANK_INFO)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::info),
                        new CommandAPICommand("balance")
                                .withPermission(EconomyPerms.COMMAND_BANK_BALANCE)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(currencyArg(module), bankArg(module))
                                .executesPlayer(this::balance),
                        new CommandAPICommand("list")
                                .withPermission(EconomyPerms.COMMAND_BANK_LIST)
                                .withRequirement(s -> s instanceof Player)
                                .executesPlayer(this::list),
                        new CommandAPICommand("select")
                                .withPermission(EconomyPerms.COMMAND_BANK_SELECT)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(bankArg(module))
                                .executesPlayer(this::select),
                        new CommandAPICommand("create")
                                .withPermission(EconomyPerms.COMMAND_BANK_CREATE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument(ARG_NAME))
                                .withOptionalArguments(new StringArgument(ARG_TYPE)
                                        .replaceSuggestions(ArgumentSuggestions.strings(
                                                Arrays.stream(BankAccount.Type.values())
                                                        .map(t -> t.name().toLowerCase(Locale.ROOT)).toList())))
                                .executesPlayer(this::create),
                        new CommandAPICommand("rename")
                                .withPermission(EconomyPerms.COMMAND_BANK_RENAME)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new GreedyStringArgument(ARG_NAME))
                                .executesPlayer(this::rename),
                        new CommandAPICommand("type")
                                .withPermission(EconomyPerms.COMMAND_BANK_TYPE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument(ARG_TYPE)
                                        .replaceSuggestions(ArgumentSuggestions.strings(
                                                Arrays.stream(BankAccount.Type.values())
                                                        .map(t -> t.name().toLowerCase(Locale.ROOT)).toList())))
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::setType),
                        new CommandAPICommand("approval")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(new DoubleArgument(ARG_AMOUNT, -1D), bankArg(module))
                                .executesPlayer(this::approval),
                        new CommandAPICommand("withdrawlimit")
                                .withPermission(EconomyPerms.COMMAND_BANK_MEMBERLIMIT)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg())
                                .withOptionalArguments(new DoubleArgument(ARG_AMOUNT, -1D), bankArg(module))
                                .executesPlayer(this::memberWithdrawLimit),
                        new CommandAPICommand("audit")
                                .withPermission(EconomyPerms.COMMAND_BANK_AUDIT)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(new GreedyStringArgument(ARG_FILTERS))
                                .executesPlayer(this::audit),
                        new CommandAPICommand("leave")
                                .withPermission(EconomyPerms.COMMAND_BANK_LEAVE)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::leave),
                        new CommandAPICommand("disband")
                                .withPermission(EconomyPerms.COMMAND_BANK_DISBAND)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::disband),
                        new CommandAPICommand("transferowner")
                                .withPermission(EconomyPerms.COMMAND_BANK_DISBAND)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg())
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::transferOwner),
                        new CommandAPICommand("invite")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg())
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::invite),
                        new CommandAPICommand("accept")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(bankArg(module))
                                .executesPlayer(this::accept),
                        new CommandAPICommand("deny")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(bankArg(module))
                                .executesPlayer(this::deny),
                        new CommandAPICommand("invites")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .executesPlayer(this::invites),
                        new CommandAPICommand("deposit")
                                .withPermission(EconomyPerms.COMMAND_BANK)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(currencyArg(module), bankArg(module))
                                .executesPlayer(this::bankDeposit),
                        new CommandAPICommand("withdraw")
                                .withPermission(EconomyPerms.COMMAND_BANK)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(currencyArg(module), bankArg(module))
                                .executesPlayer(this::bankWithdraw),
                        new CommandAPICommand("depositall")
                                .withPermission(EconomyPerms.COMMAND_BANK_DEPOSIT_ALL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(currencyArg(module), bankArg(module))
                                .executesPlayer(this::depositAll),
                        new CommandAPICommand("withdrawall")
                                .withPermission(EconomyPerms.COMMAND_BANK_WITHDRAW_ALL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(currencyArg(module), bankArg(module))
                                .executesPlayer(this::withdrawAll),
                        new CommandAPICommand("settings")
                                .withPermission(EconomyPerms.COMMAND_BANK_SETTINGS)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::settingsCmd),
                        new CommandAPICommand("menu")
                                .withPermission(EconomyPerms.COMMAND_BANK_MENU)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::menu),
                        new CommandAPICommand("members")
                                .withPermission(EconomyPerms.COMMAND_BANK_MEMBERS)
                                .withRequirement(s -> s instanceof Player)
                                .withSubcommands(
                                        new CommandAPICommand("add").withArguments(memberArg())
                                                .withOptionalArguments(bankArg(module))
                                                .executesPlayer(this::memberAdd),
                                        new CommandAPICommand("remove").withArguments(memberArg())
                                                .withOptionalArguments(bankArg(module))
                                                .executesPlayer(this::memberRemove),
                                        new CommandAPICommand("list").withOptionalArguments(bankArg(module))
                                                .executesPlayer(this::membersList),
                                        new CommandAPICommand("removeall").withOptionalArguments(bankArg(module))
                                                .executesPlayer(this::membersRemoveAll))
                                .executesPlayer(this::membersList),
                        new CommandAPICommand("role")
                                .withPermission(EconomyPerms.COMMAND_BANK_ROLE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg(),
                                        new StringArgument(ARG_ROLE)
                                                .replaceSuggestions(ArgumentSuggestions.strings(Role.displayNames())))
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::setRole),
                        new CommandAPICommand("roles")
                                .withPermission(EconomyPerms.COMMAND_BANK_ROLE)
                                .withRequirement(s -> s instanceof Player)
                                .executesPlayer((player, args) -> {
                                    player.sendMessage("§6Bank roles: §f" + String.join(", ", Role.displayNames()));
                                    player.sendMessage("§6Bank perms: §f" + Arrays.stream(BankPerm.values())
                                            .map(BankPerm::id).collect(Collectors.joining(", ")));
                                    return 1;
                                }),
                        new CommandAPICommand("limits")
                                .withPermission(EconomyPerms.COMMAND_BANK_LIMITS)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument(ARG_LIMIT_TYPE)
                                        .replaceSuggestions(ArgumentSuggestions
                                                .strings("withdraw", "deposit")))
                                .withOptionalArguments(new DoubleArgument(ARG_VALUE, -1D), bankArg(module))
                                .executesPlayer(this::limits),
                        new CommandAPICommand("perm")
                                .withPermission(EconomyPerms.COMMAND_BANK_PERM)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg(),
                                        new StringArgument(ARG_PERM).replaceSuggestions(
                                                ArgumentSuggestions.strings(
                                                        Arrays.stream(BankPerm.values()).map(BankPerm::id).toList())),
                                        new StringArgument(ARG_ENABLED)
                                                .replaceSuggestions(ArgumentSuggestions
                                                        .strings("true", "false", "toggle")))
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::memberPerm),
                        new CommandAPICommand("requests")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::requests),
                        new CommandAPICommand("approve")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument("requestId"))
                                .withOptionalArguments(bankArg(module))
                                .executesPlayer(this::approve),
                        new CommandAPICommand("denyrequest")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument("requestId"))
                                .withOptionalArguments(new GreedyStringArgument(ARG_NOTE))
                                .executesPlayer(this::denyRequest)));

    }

    private boolean canManage(final Player player, final BankAccount bank) {
        return player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN) || bank.isOwner(player.getUniqueId())
                || bank.hasPerm(player.getUniqueId(), BankPerm.MANAGE_SETTINGS)
                || bank.hasPerm(player.getUniqueId(), BankPerm.MANAGE_MEMBERS);
    }

    private int info(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }

        module.sendPrefixed(EconomyLang.BANK_INFO, player, b -> b
                .with("%bank%", () -> bank.name())
                .with("%bank_id%", () -> String.valueOf(bank.id()))
                .with("%bank_type%", () -> bank.type().displayName())
                .with("%owner%", () -> bank.ownerName())
                .with("%members%", () -> String.valueOf(bank.members().size()))
                .with("%frozen%", () -> String.valueOf(bank.isFrozen())));
        player.sendMessage("§7Approval threshold: §f" + formatLimit(bank.approvalThreshold()));
        player.sendMessage("§7Daily withdraw limit: §f" + formatLimit(bank.dailyWithdrawLimit()));
        player.sendMessage("§7Daily deposit limit: §f" + formatLimit(bank.dailyDepositLimit()));
        player.sendMessage("§7Pending requests: §f" + bank.pendingWithdrawalRequests().size());
        for (final Currency c : module.dataManager().getCurrencies().values()) {
            if (!c.isUsable()) {
                continue;
            }
            player.sendMessage(" §e" + c.name() + ": §a" + c.format(bank.getBalance(c)));
        }
        return 1;
    }

    private int balance(final Player player, final CommandArguments args) {
        final Currency currency = resolveCurrency(module, player, args);
        if (currency == null) {
            return 0;
        }
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }

        module.sendPrefixed(EconomyLang.BANK_BALANCE, player, b -> b
                .with("%bank%", () -> bank.name())
                .with(EconomyPlaceholders.BALANCE,
                        () -> currency.format(bank.getBalance(currency)))
                .with(EconomyPlaceholders.CURRENCY_NAME,
                        currency::name));
        return 1;
    }

    private int list(final Player player, final CommandArguments args) {
        final List<BankAccount> banks = module.bankService().banksOf(player.getUniqueId());
        if (banks.isEmpty()) {
            module.sendPrefixed(EconomyLang.BANK_LIST_NONE, player);
            return 1;
        }
        final UUID selected = service.getAccount(player.getUniqueId()).selectedBankId();
        module.sendPrefixed(EconomyLang.BANK_LIST_HEADER, player,
                b -> b.with("%count%", () -> String.valueOf(banks.size())));
        for (final BankAccount bank : banks) {
            final BankMember member = bank.members().get(player.getUniqueId());
            module.sendPrefixed(EconomyLang.BANK_LIST_ENTRY, player, b -> b
                    .with("%bank%", () -> bank.name())
                    .with("%bank_id%", () -> String.valueOf(bank.id()))
                    .with("%bank_type%", () -> bank.type().displayName())
                    .with("%role%", () -> member == null ? "None" : member.roleName())
                    .with("%selected%", () -> bank.id().equals(selected) ? " §a(primary)" : ""));
        }
        return 1;
    }

    private int select(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        module.bankService().selectBank(player.getUniqueId(), bank, false);
        module.sendPrefixed(EconomyLang.BANK_SELECTED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int create(final Player player, final CommandArguments args) {
        final BankAccount.Type type = BankAccount.Type.from((String) args.get(ARG_TYPE));
        if (type == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_BANKTYPE, player);
            return 0;
        }

        if (type == BankAccount.Type.GOVERNMENT && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final BankAccount bank = module.bankService().createBank(player.getUniqueId(), (String) args.get(ARG_NAME),
                type);
        if (bank == null) {
            module.sendPrefixed(EconomyLang.ERROR_BANK_LIMIT, player);
            return 0;
        }
        module.sendPrefixed(EconomyLang.BANK_CREATED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int rename(final Player player, final CommandArguments args) {
        final BankAccount bank = module.bankService().primaryBank(player.getUniqueId());
        if (bank == null) {
            player.sendMessage("§cNo bank selected.");
            return 0;
        }
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        bank.setName((String) args.get(ARG_NAME));
        bank.addAudit(player.getName() + " renamed bank to " + bank.name(), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_RENAMED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int setType(final Player player, final CommandArguments args) {
        final BankAccount.Type type = BankAccount.Type.from((String) args.get(ARG_TYPE));
        if (type == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_BANKTYPE, player);
            return 0;
        }
        if (type == BankAccount.Type.GOVERNMENT && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        bank.setType(type);
        bank.addAudit(player.getName() + " set type to " + type.name(), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_TYPE_SET,
                player, b -> b.with("%bank%", () -> bank.name())
                        .with("%bank_type%", () -> type.name().toLowerCase(Locale.ROOT)));
        return 1;
    }

    private int approval(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final Object amtObj = args.get(ARG_AMOUNT);
        double value;
        if (amtObj instanceof final Double d)
            value = d;
        else
            value = bank.approvalThreshold() < 0D ? 0D : -1D;
        bank.setApprovalThreshold(value);
        bank.addAudit(player.getName() + " set approval threshold to " + value, module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_APPROVAL_SET,
                player,
                b -> b.with("%bank%", () -> bank.name()).with("%value%", () -> formatLimit(value)));
        return 1;
    }

    private int memberWithdrawLimit(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String memberName = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, player, memberName);
        if (targetId == null) {
            return 0;
        }
        final Object amtObj = args.get(ARG_AMOUNT);
        if (amtObj == null || !(amtObj instanceof final Double amount)) {
            final double cur = bank.dailyWithdrawLimit(targetId);
            module.sendPrefixed(EconomyLang.BANK_MEMBER_LIMIT_INFO, player, b -> b.with("%bank%", () -> bank.name())
                    .with("%target%", () -> memberName).with("%value%", () -> formatLimit(cur)));
            return 1;
        }
        bank.setDailyWithdrawLimit(targetId, amount);
        bank.addAudit(player.getName() + " set member limit for " + memberName
                + " to " + amount, module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_MEMBER_LIMIT_SET,
                player, b -> b.with("%bank%", () -> bank.name())
                        .with("%target%", () -> memberName).with("%value%", () -> formatLimit(amount)));
        return 1;
    }

    private int audit(final Player player, final CommandArguments args) {
        BankAccount bank = module.bankService().primaryBank(player.getUniqueId());
        final String raw = (String) args.get(ARG_FILTERS);
        final Map<String, String> flags = parseFlags(raw);
        final String bankArg = flag(flags, "bank");
        if (bankArg != null)
            bank = module.bankService().resolveBank(player, bankArg);
        if (bank == null) {
            player.sendMessage("§cNo bank selected.");
            return 0;
        }
        if (!bank.canViewAudit(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        int page = Math.max(1, parseIntFlag(flags, "page", 1));
        final String memberFilter = flag(flags, "member");
        final String roleFilter = flag(flags, "role");
        final List<String> entries = new ArrayList<>(bank.auditLog());
        Collections.reverse(entries);
        if (memberFilter != null) {
            final String mf = memberFilter.toLowerCase(Locale.ROOT);
            entries.removeIf(e -> !e.toLowerCase(Locale.ROOT).contains(mf));
        }
        if (roleFilter != null) {
            final String rf = roleFilter.toLowerCase(Locale.ROOT);
            entries.removeIf(e -> !e.toLowerCase(Locale.ROOT).contains(rf));
        }
        final int pageSize = 10;
        final int max = Math.max(1, (entries.size() + pageSize - 1) / pageSize);
        page = Math.min(page, max);
        final int from = (page - 1) * pageSize;
        final int to = Math.min(entries.size(), from + pageSize);
        final int fp = page, fm = max;
        final BankAccount fBank = bank;
        module.sendPrefixed(EconomyLang.BANK_AUDIT_HEADER,
                player, b -> b.with("%bank%", () -> fBank.name())
                        .with("%page%", () -> String.valueOf(fp)).with("%max_page%", () -> String.valueOf(fm)));
        for (int i = from; i < to; i++) {
            final String entry = entries.get(i);
            module.sendPrefixed(EconomyLang.BANK_AUDIT_ENTRY, player, b -> b.with("%entry%", () -> entry));
        }
        if (entries.isEmpty())
            player.sendMessage("§7No audit entries.");
        return 1;
    }

    private int leave(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (bank.isOwner(player.getUniqueId())) {
            module.sendPrefixed(EconomyLang.BANK_OWNER_CANT_LEAVE, player);
            return 0;
        }
        if (!bank.members().containsKey(player.getUniqueId())) {
            module.sendPrefixed(EconomyLang.BANK_NOT_A_MEMBER, player);
            return 0;
        }
        bank.removeMember(player.getUniqueId());
        bank.addAudit(player.getName() + " left the bank", module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_LEFT, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int transferOwner(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!bank.isOwner(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String memberName = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, player, memberName);
        if (targetId == null) {
            return 0;
        }
        if (bank.isOwner(targetId)) {
            module.sendPrefixed(EconomyLang.BANK_ALREADY_OWNER, player);
            return 0;
        }
        bank.setOwner(targetId);
        bank.addAudit(player.getName() + " transferred ownership to " + memberName, module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_OWNER_SET,
                player, b -> b
                        .with("%bank%", bank::name)
                        .with(EconomyPlaceholders.TARGET, () -> memberName));
        return 1;
    }

    private int disband(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!bank.isOwner(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        if (bank.totalBalance() > 0.0001D && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            player.sendMessage("§cBank must be empty before disbanding. Withdraw all funds first.");
            return 0;
        }
        module.bankService().disbandBank(bank);
        module.sendPrefixed(EconomyLang.BANK_DISBANDED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int invite(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!bank.canInvite(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String memberName = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, player, memberName);
        if (targetId == null) {
            return 0;
        }
        if (bank.members().containsKey(targetId)) {
            player.sendMessage("§cThat player is already a member.");
            return 0;
        }
        if (!bank.canAddMember() && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            player.sendMessage("§cThis bank has reached its member limit.");
            return 0;
        }
        bank.addInvite(new BankInvite(bank, player.getUniqueId(), targetId,
                module.settings().bankInviteExpirySeconds() * 1000L));
        bank.addAudit(player.getName() + " invited " + memberName, module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_INVITE_SENT,
                player,
                b -> b.with("%target%", () -> memberName).with("%bank%", () -> bank.name()));
        final Player target = Bukkit.getPlayer(targetId);
        if (target != null) {
            module.sendPrefixed(EconomyLang.BANK_INVITE_RECEIVED, target,
                    b -> b.with("%bank%", () -> bank.name()).with(
                            EconomyPlaceholders.PLAYER,
                            player::getName));
        }
        return 1;
    }

    private int accept(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        final Optional<BankInvite> inv = bank.getInvite(player.getUniqueId());
        if (inv.isEmpty()) {
            player.sendMessage("§cNo pending invite for that bank.");
            return 0;
        }
        if (!bank.canAddMember() && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            player.sendMessage("§cThis bank has reached its member limit.");
            return 0;
        }
        bank.removeInvite(inv.get());
        bank.setMember(player.getUniqueId(), Role.MEMBER);
        bank.addAudit(player.getName() + " accepted invite", module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.bankService().selectBank(player, bank);
        module.sendPrefixed(EconomyLang.BANK_INVITE_ACCEPTED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int deny(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        final Optional<BankInvite> inv = bank.getInvite(player.getUniqueId());
        if (inv.isEmpty()) {
            player.sendMessage("§cNo pending invite for that bank.");
            return 0;
        }
        bank.removeInvite(inv.get());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_INVITE_DENIED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int invites(final Player player, final CommandArguments args) {
        final List<BankInvite> all = new ArrayList<>();
        for (final BankAccount bank : module.dataManager().getBanks().values()) {
            bank.pruneExpired();
            for (final BankInvite inv : bank.invites()) {
                if (inv.targetId().equals(player.getUniqueId())) {
                    all.add(inv);
                }
            }
        }
        module.sendPrefixed(EconomyLang.BANK_INVITES_HEADER,
                player,
                b -> b.with("%count%", () -> String.valueOf(all.size())));
        final SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        for (final BankInvite inv : all) {
            module.sendPrefixed(EconomyLang.BANK_INVITES_ENTRY,
                    player, b -> b
                            .with("%bank%", () -> inv.bank().name())
                            .with("%inviter%", () -> Utils.nameOf(inv.inviterId()))
                            .with("%expires%", () -> fmt.format(new Date(inv.expiresAt()))));
        }
        if (all.isEmpty())
            player.sendMessage("§7No pending invites.");
        return 1;
    }

    private int bankDeposit(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        final Currency currency = resolveCurrencyArg(player, args);
        if (currency == null) {
            return 0;
        }
        final EconomyResultBankPlayerTransfer result = module.bankService().bankDeposit(player.getUniqueId(),
                player.getName(), bank,
                currency, (double) args.get(ARG_AMOUNT),
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (handleResult(module, player, result)) {
            return 1;
        }
        player.sendMessage("§aDeposited " + currency.format(result.net) + " to bank " + bank.name() + " (fee "
                + currency.format(result.fee) + ").");
        return 1;
    }

    private int bankWithdraw(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        final Currency currency = resolveCurrencyArg(player, args);
        if (currency == null) {
            return 0;
        }
        final EconomyResultBankPlayerTransfer result = module.bankService().bankWithdraw(player.getUniqueId(),
                player.getName(),
                bank,
                currency, (double) args.get(ARG_AMOUNT),
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (handleResult(module, player, result)) {
            return 1;
        }
        player.sendMessage("§aWithdrew " + currency.format(result.net) + " from bank " + bank.name() + " (fee "
                + currency.format(result.fee) + ").");
        return 1;
    }

    private int depositAll(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        final Currency currency = resolveCurrencyArg(player, args);
        if (currency == null) {
            return 0;
        }
        final double amount = service.getAccount(player.getUniqueId()).getBalance(currency);
        if (amount <= 0D) {
            player.sendMessage("§cYou have no funds to deposit.");
            return 0;
        }
        final EconomyResultBankPlayerTransfer result = module.bankService().bankDeposit(player.getUniqueId(),
                player.getName(),
                bank,
                currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (handleResult(module, player, result)) {
            return 1;
        }
        module.sendPrefixed(EconomyLang.BANK_DEPOSIT_ALL,
                player,
                b -> b.with(EconomyPlaceholders.NET,
                        () -> currency.format(result.net))
                        .with(EconomyPlaceholders.CURRENCY_NAME,
                                currency::name)
                        .with("%bank%", () -> bank.name()));
        return 1;
    }

    private int withdrawAll(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        final Currency currency = resolveCurrencyArg(player, args);
        if (currency == null) {
            return 0;
        }
        final double amount = bank.getBalance(currency);
        if (amount <= 0D) {
            player.sendMessage("§cBank has no funds to withdraw.");
            return 0;
        }
        final EconomyResultBankPlayerTransfer result = module.bankService().bankWithdraw(player.getUniqueId(),
                player.getName(),
                bank,
                currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (handleResult(module, player, result)) {
            return 1;
        }
        module.sendPrefixed(EconomyLang.BANK_WITHDRAW_ALL,
                player,
                b -> b.with(EconomyPlaceholders.NET,
                        () -> currency.format(result.net))
                        .with(EconomyPlaceholders.CURRENCY_NAME,
                                currency::name)
                        .with("%bank%", () -> bank.name()));
        return 1;
    }

    private int settingsCmd(final Player player, final CommandArguments args) {
        return menu(player, args);
    }

    private int menu(final Player player, final CommandArguments args) {
        final BankAccount bank = getBankOrOpen(player, args);
        if (bank == null) {
            player.sendMessage("§cNo bank available.");
            return 0;
        }
        module.openBank(player, bank);
        return 1;
    }

    private int memberAdd(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!bank.canInvite(player.getUniqueId()) && !canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String name = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, player, name);
        if (targetId == null) {
            return 0;
        }
        if (bank.members().containsKey(targetId)) {
            player.sendMessage("§cThat player is already a bank member.");
            return 0;
        }
        bank.setMember(targetId, Role.MEMBER);
        bank.addAudit(player.getName() + " added " + name, module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        player.sendMessage("§aAdded §f" + name + " §ato bank §f" + bank.name() + "§a.");
        return 1;
    }

    private int memberRemove(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String name = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, player, name);
        if (targetId == null) {
            return 0;
        }
        if (!bank.members().containsKey(targetId)) {
            player.sendMessage("§cThat player is not a bank member.");
            return 0;
        }
        if (bank.isOwner(targetId)) {
            player.sendMessage("§cYou cannot remove the bank owner.");
            return 0;
        }
        bank.removeMember(targetId);
        bank.addAudit(player.getName() + " removed " + name, module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        player.sendMessage("§aRemoved §f" + name + " §afrom bank §f" + bank.name() + "§a.");
        return 1;
    }

    private int membersList(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        player.sendMessage("§6§l" + bank.name() + " §7members:");
        if (bank.members().isEmpty()) {
            player.sendMessage("§7No members.");
            return 1;
        }
        bank.members().forEach((uuid, role) -> {
            final String perms = bank.getPerms(uuid).stream().map(BankPerm::id).collect(Collectors.joining(","));
            player.sendMessage(" §e" + Utils.nameOf(uuid) + " §8- §f" + role.name().toLowerCase(Locale.ROOT) + " §7["
                    + perms + "]");
        });
        return 1;
    }

    private int membersRemoveAll(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final List<UUID> toRemove = bank.members().keySet().stream().filter(uuid -> !bank.ownerId().equals(uuid))
                .toList();
        if (toRemove.isEmpty()) {
            player.sendMessage("§7No members to remove.");
            return 1;
        }
        toRemove.forEach(bank::removeMember);
        bank.addAudit(player.getName() + " removed all members (" + toRemove.size() + ")",
                module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        player.sendMessage("§aRemoved §f" + toRemove.size() + " §amember(s) from bank §f" + bank.name() + "§a.");
        return 1;
    }

    private int setRole(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!canManage(player, bank) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String name = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, player, name);
        if (targetId == null) {
            return 0;
        }
        final Role role = Role.from(String.valueOf(args.get(ARG_ROLE)));
        if (role == Role.OWNER && !bank.ownerId().equals(player.getUniqueId())
                && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        if (bank.ownerId().equals(targetId) && role != Role.OWNER) {
            player.sendMessage("§cBank owner role cannot be changed.");
            return 0;
        }
        bank.setMember(targetId, role);
        if (role == Role.OWNER) {
            bank.setOwner(targetId);
        }
        bank.addAudit(player.getName() + " set role of " + name + " to "
                + role.name(), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        player.sendMessage("§aSet §f" + name + " §arole to §f"
                + role.name().toLowerCase(Locale.ROOT) + " §ain bank §f" + bank.name() + "§a.");
        return 1;
    }

    private int limits(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        final String type = String.valueOf(args.get(ARG_LIMIT_TYPE)).toLowerCase(Locale.ROOT);
        final Object valueObj = args.get(ARG_VALUE);
        if (valueObj != null && valueObj instanceof final Double value) {
            if (!canManage(player, bank)) {
                module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
                return 0;
            }
            switch (type) {
                case "withdraw" -> {
                    bank.setDailyWithdrawLimit(value);
                    module.dataManager().saveBank(bank);
                    player.sendMessage("§aSet bank daily withdraw limit to §f" + formatLimit(value) + "§a.");
                    return 1;
                }
                case "deposit" -> {
                    bank.setDailyDepositLimit(value);
                    module.dataManager().saveBank(bank);
                    player.sendMessage("§aSet bank daily deposit limit to §f" + formatLimit(value) + "§a.");
                    return 1;
                }
                default -> {
                    player.sendMessage("§cUse withdraw or deposit.");
                    return 0;
                }
            }
        }
        switch (type) {
            case "withdraw" ->
                player.sendMessage("§6Bank daily withdraw limit: §f" + formatLimit(bank.dailyWithdrawLimit()));
            case "deposit" ->
                player.sendMessage("§6Bank daily deposit limit: §f" + formatLimit(bank.dailyDepositLimit()));
            default -> {
                player.sendMessage("§cUse withdraw or deposit.");
                return 0;
            }
        }
        return 1;
    }

    private int memberPerm(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!canManage(player, bank) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String name = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, player, name);
        if (targetId == null) {
            return 0;
        }
        final BankPerm perm = BankPerm.fromInput((String) args.get(ARG_PERM));
        if (perm == null) {
            player.sendMessage("§cUnknown bank perm. Use: "
                    + Arrays.stream(BankPerm.values()).map(BankPerm::id).collect(Collectors.joining(", ")));
            return 0;
        }
        final String enabledRaw = String.valueOf(args.get(ARG_ENABLED)).toLowerCase(Locale.ROOT);
        boolean enabled = false;
        if (enabledRaw.equals("false") || enabledRaw.equals("off") || enabledRaw.equals("no")) {
            enabled = false;
        } else if (enabledRaw.equals("true") || enabledRaw.equals("on") || enabledRaw.equals("yes")) {
            enabled = true;
        } else if (enabledRaw.equals("toggle")) {
            enabled = !bank.hasPerm(targetId, perm);
        } else {
            player.sendMessage("§cUse true, false, or toggle.");
        }

        bank.setPerm(targetId, perm, enabled);
        bank.addAudit(player.getName() + " set perm " + perm.id() + "=" + enabled + " for "
                + name, module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        final boolean en = enabled;
        module.sendPrefixed(EconomyLang.BANK_PERMISSION_SET, player,
                b -> b.with("%perm%", perm::id).with("%target%", () -> name)
                        .with("%bank%", () -> bank.name()).with("%state%", () -> String.valueOf(en)));
        return 1;
    }

    private int requests(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        if (!bank.canApprove(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final List<BankWithdrawalRequest> pending = bank.pendingWithdrawalRequests();
        player.sendMessage("§6Pending withdrawal requests for §f" + bank.name() + "§6: §f" + pending.size());
        for (final BankWithdrawalRequest r : pending) {
            player.sendMessage(
                    " §e" + r.id() + " §7" + r.account().name() + " §f" + r.currency().format(r.gross()) + " §7"
                            + r.currency());
        }
        if (pending.isEmpty()) {
            player.sendMessage("§7No pending requests.");
        }
        return 1;
    }

    private int approve(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        final String id = (String) args.get("requestId");
        final EconomyResultBankPlayerTransfer result = module.bankService().approveBankWithdrawal(player.getUniqueId(),
                player.getName(),
                bank, id);
        if (handleResult(module, player, result)) {
            return 1;
        }
        module.sendPrefixed(EconomyLang.BANK_APPROVAL_APPROVED, player,
                b -> b.with("%request_id%", () -> id).with("%bank%", () -> bank.name()));
        return 1;
    }

    private int denyRequest(final Player player, final CommandArguments args) {
        final BankAccount bank = module.bankService().primaryBank(player.getUniqueId());
        if (bank == null) {
            player.sendMessage("§cNo bank selected.");
            return 0;
        }
        final String id = (String) args.get("requestId");
        final EconomyResultBankPlayerTransfer result = module.bankService().denyBankWithdrawal(player.getUniqueId(),
                player.getName(),
                bank,
                id, (String) args.get(ARG_NOTE));
        if (handleResult(module, player, result)) {
            return 1;
        }
        module.sendPrefixed(EconomyLang.BANK_APPROVAL_DENIED, player,
                b -> b.with("%request_id%", () -> id).with("%bank%", () -> bank.name()));
        return 1;
    }

    private Currency resolveCurrencyArg(final Player player, final CommandArguments args) {
        final String curArg = (String) args.get(ARG_CURRENCY);
        final String bankArg = (String) args.get(ARG_BANK);
        // disambiguate: if currency arg is actually a bank and bank arg is absent
        if (curArg != null && bankArg == null && module.dataManager().getCurrency(curArg) == null
                && module.bankService().findBank(curArg) != null) {
            // treat as bank, currency default
            return service.resolveCurrency(null);
        }
        return resolveCurrency(module, player, curArg);
    }

    private String formatLimit(final double value) {
        return value < 0D ? "unlimited" : String.valueOf(value);
    }
}
