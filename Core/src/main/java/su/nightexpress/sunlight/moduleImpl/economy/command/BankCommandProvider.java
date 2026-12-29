package su.nightexpress.sunlight.moduleImpl.economy.command;

import java.math.BigDecimal;
import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.ArgumentSuggestions;
import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.arguments.GreedyStringArgument;
import dev.jorel.commandapi.arguments.StringArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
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
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::info),
                        new CommandAPICommand("balance")
                                .withPermission(EconomyPerms.COMMAND_BANK_BALANCE)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(currencyArg(module), bankArg(module, false))
                                .executesPlayer(this::balance),
                        new CommandAPICommand("list")
                                .withPermission(EconomyPerms.COMMAND_BANK_LIST)
                                .withRequirement(s -> s instanceof Player)
                                .executesPlayer(this::list),
                        new CommandAPICommand("select")
                                .withPermission(EconomyPerms.COMMAND_BANK_SELECT)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(bankArg(module, false))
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
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::setType),
                        new CommandAPICommand("approval")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(new DoubleArgument(ARG_AMOUNT, -1D), bankArg(module, false))
                                .executesPlayer(this::approval),
                        new CommandAPICommand("withdrawlimit")
                                .withPermission(EconomyPerms.COMMAND_BANK_MEMBERLIMIT)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg())
                                .withOptionalArguments(new DoubleArgument(ARG_AMOUNT, -1D), bankArg(module, false))
                                .executesPlayer(this::memberWithdrawLimit),
                        new CommandAPICommand("audit")
                                .withPermission(EconomyPerms.COMMAND_BANK_AUDIT)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(new GreedyStringArgument(ARG_FILTERS))
                                .executesPlayer(this::audit),
                        new CommandAPICommand("leave")
                                .withPermission(EconomyPerms.COMMAND_BANK_LEAVE)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::leave),
                        new CommandAPICommand("disband")
                                .withPermission(EconomyPerms.COMMAND_BANK_DISBAND)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::disband),
                        new CommandAPICommand("transferowner")
                                .withPermission(EconomyPerms.COMMAND_BANK_TRANSFER_OWNER)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg())
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::transferOwner),
                        new CommandAPICommand("invite")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg())
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::invite),
                        new CommandAPICommand("accept")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(bankArg(module, false))
                                .executesPlayer(this::accept),
                        new CommandAPICommand("deny")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(bankArg(module, false))
                                .executesPlayer(this::deny),
                        new CommandAPICommand("invites")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .executesPlayer(this::invites),
                        new CommandAPICommand("deposit")
                                .withPermission(EconomyPerms.COMMAND_BANK_DEPOSIT)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(currencyArg(module), bankArg(module, false))
                                .executesPlayer(this::bankDeposit),
                        new CommandAPICommand("withdraw")
                                .withPermission(EconomyPerms.COMMAND_BANK_WITHDRAW)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(currencyArg(module), bankArg(module, false))
                                .executesPlayer(this::bankWithdraw),
                        new CommandAPICommand("depositall")
                                .withPermission(EconomyPerms.COMMAND_BANK_DEPOSIT_ALL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(currencyArg(module), bankArg(module, false))
                                .executesPlayer(this::depositAll),
                        new CommandAPICommand("withdrawall")
                                .withPermission(EconomyPerms.COMMAND_BANK_WITHDRAW_ALL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(currencyArg(module), bankArg(module, false))
                                .executesPlayer(this::withdrawAll),
                        new CommandAPICommand("transfer")
                                .withPermission(EconomyPerms.COMMAND_BANK_TRANSFER)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(bankArg(module, false), new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(currencyArg(module))
                                .executesPlayer(this::bankTransfer),
                        new CommandAPICommand("settings")
                                .withPermission(EconomyPerms.COMMAND_BANK_SETTINGS)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::settingsCmd),
                        new CommandAPICommand("menu")
                                .withPermission(EconomyPerms.COMMAND_BANK_MENU)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::menu),
                        new CommandAPICommand("members")
                                .withPermission(EconomyPerms.COMMAND_BANK_MEMBERS)
                                .withRequirement(s -> s instanceof Player)
                                .withSubcommands(
                                        new CommandAPICommand("add").withArguments(memberArg())
                                                .withOptionalArguments(bankArg(module, false))
                                                .executesPlayer(this::memberAdd),
                                        new CommandAPICommand("remove").withArguments(memberArg())
                                                .withOptionalArguments(bankArg(module, false))
                                                .executesPlayer(this::memberRemove),
                                        new CommandAPICommand("list").withOptionalArguments(bankArg(module, false))
                                                .executesPlayer(this::membersList),
                                        new CommandAPICommand("removeall").withOptionalArguments(bankArg(module, false))
                                                .executesPlayer(this::membersRemoveAll))
                                .executesPlayer(this::membersList),
                        new CommandAPICommand("role")
                                .withPermission(EconomyPerms.COMMAND_BANK_ROLE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg(),
                                        new StringArgument(ARG_ROLE)
                                                .replaceSuggestions(ArgumentSuggestions.strings(Role.displayNames())))
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::setRole),
                        new CommandAPICommand("roles")
                                .withPermission(EconomyPerms.COMMAND_BANK_ROLE)
                                .withRequirement(s -> s instanceof Player)
                                .executesPlayer((player, args) -> {
                                    module.sendPrefixed(EconomyLang.BANK_ROLES_LIST, player,
                                            b -> b.with("%roles%", () -> String.join(", ", Role.displayNames())));
                                    module.sendPrefixed(EconomyLang.BANK_PERMS_LIST, player,
                                            b -> b.with("%perms%", () -> Arrays.stream(BankPerm.values())
                                                    .map(BankPerm::id).collect(Collectors.joining(", "))));
                                    return 1;
                                }),
                        new CommandAPICommand("limits")
                                .withPermission(EconomyPerms.COMMAND_BANK_LIMITS)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument(ARG_LIMIT_TYPE)
                                        .replaceSuggestions(ArgumentSuggestions
                                                .strings("withdraw", "deposit")))
                                .withOptionalArguments(new DoubleArgument(ARG_VALUE, -1D), bankArg(module, false))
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
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::memberPerm),
                        new CommandAPICommand("requests")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg(module, false))
                                .executesPlayer(this::requests),
                        new CommandAPICommand("approve")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument("requestId"))
                                .withOptionalArguments(bankArg(module, false))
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
        module.sendPrefixed(EconomyLang.BANK_INFO_APPROVAL, player,
                b -> b.with("%value%", () -> formatLimit(bank.approvalThreshold())));
        module.sendPrefixed(EconomyLang.BANK_INFO_WITHDRAW_LIMIT, player,
                b -> b.with("%value%", () -> formatLimit(bank.dailyWithdrawLimit())));
        module.sendPrefixed(EconomyLang.BANK_INFO_DEPOSIT_LIMIT, player,
                b -> b.with("%value%", () -> formatLimit(bank.dailyDepositLimit())));
        module.sendPrefixed(EconomyLang.BANK_INFO_PENDING, player,
                b -> b.with("%count%", () -> String.valueOf(bank.pendingWithdrawalRequests().size())));
        for (final Currency c : module.dataManager().getCurrencies().values()) {
            if (!c.isUsable()) {
                continue;
            }
            module.sendPrefixed(EconomyLang.BANK_VIEW_ENTRY, player, b -> b
                    .with("%currency%", c::name)
                    .with("%balance%", () -> c.format(bank.getBalance(c))));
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
        final BankAccount bank = module.bankService().createBank((String) args.get(ARG_NAME), player.getUniqueId(),
                player.getName(),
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
            module.sendPrefixed(EconomyLang.ERROR_NO_BANK_SELECTED, player);
            return 0;
        }
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        bank.setName((String) args.get(ARG_NAME));
        bank.addAudit(player.getName() + " renamed bank to " + bank.name());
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
        bank.addAudit(player.getName() + " set type to " + type.name());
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
        BigDecimal value;
        if (amtObj instanceof final Double d)
            value = BigDecimal.valueOf(d);
        else
            value = bank.approvalThreshold() == null || bank.approvalThreshold().signum() < 0 ? BigDecimal.ZERO : BigDecimal.valueOf(-1);
        bank.setApprovalThreshold(value);
        bank.addAudit(player.getName() + " set approval threshold to " + value);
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
        final BankMember member = bank.getMember(targetId);
        if (member == null) {
            module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, player, b -> b.with("%target%", () -> memberName));
            return 0;
        }
        final Object amtObj = args.get(ARG_AMOUNT);
        if (!(amtObj instanceof final Double amountRaw)) {
            final BigDecimal cur = member.dailyWithdrawLimit();
            module.sendPrefixed(EconomyLang.BANK_MEMBER_LIMIT_INFO, player, b -> b.with("%bank%", () -> bank.name())
                    .with("%target%", () -> memberName).with("%value%", () -> formatLimit(cur)));
            return 1;
        }
        final BigDecimal amount = BigDecimal.valueOf(amountRaw);
        bank.setDailyWithdrawLimit(targetId, amount);
        bank.addAudit(player.getName() + " set member limit for " + memberName
                + " to " + amount);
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
            module.sendPrefixed(EconomyLang.ERROR_NO_BANK_SELECTED, player);
            return 0;
        }
        if (!bank.canViewAudit(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        int page = Math.max(1, parseIntFlag(flags, "page", 1));
        final String memberFilter = flag(flags, "member");
        final String roleFilter = flag(flags, "role");
        final String since = flag(flags, "since");
        final String until = flag(flags, "until");
        final String export = flag(flags, "export");
        final Long sinceTs = parseDateArg(since, false);
        final Long untilTs = parseDateArg(until, true);
        if (since != null && !since.isBlank() && sinceTs == null) {
            module.sendPrefixed(EconomyLang.HISTORY_INVALID_DATE, player, b -> b.with("%value%", () -> since));
            return 0;
        }
        if (until != null && !until.isBlank() && untilTs == null) {
            module.sendPrefixed(EconomyLang.HISTORY_INVALID_DATE, player, b -> b.with("%value%", () -> until));
            return 0;
        }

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
        if (sinceTs != null || untilTs != null) {
            entries.removeIf(e -> {
                final Long ts = parseAuditTimestamp(e);
                if (ts == null) return false;
                if (sinceTs != null && ts < sinceTs) return true;
                if (untilTs != null && ts > untilTs) return true;
                return false;
            });
        }

        if (export != null && !export.isBlank()) {
            try {
                final String file = exportBankAudit(bank, entries, export);
                module.sendPrefixed(EconomyLang.EXPORT_DONE, player, b -> b.with("%file%", () -> file));
                return 1;
            } catch (final Exception e) {
                module.sendPrefixed(EconomyLang.ADMIN_EXPORT_FAILED, player, b -> b.with("%error%", () -> String.valueOf(e.getMessage())));
                return 0;
            }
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
            module.sendPrefixed(EconomyLang.BANK_AUDIT_ENTRY, player,
                    b -> b.with("%entry%", () -> BankAccount.formatAudit(entry)));
        }
        if (entries.isEmpty())
            module.sendPrefixed(EconomyLang.BANK_AUDIT_EMPTY, player);
        return 1;
    }

    private static Long parseDateArg(final String value, final boolean endOfDay) {
        if (value == null || value.isBlank()) return null;
        final String raw = value.trim();
        boolean numeric = !raw.isEmpty();
        for (int i = 0; i < raw.length(); i++) {
            if (!Character.isDigit(raw.charAt(i))) { numeric = false; break; }
        }
        if (numeric) {
            try { return Long.parseLong(raw); } catch (final NumberFormatException ignored) { return null; }
        }
        final java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        final String[] patterns = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm"};
        for (final String pattern : patterns) {
            try {
                final java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern(pattern);
                final java.time.LocalDateTime ldt = java.time.LocalDateTime.parse(raw, fmt);
                return ldt.atZone(zone).toInstant().toEpochMilli();
            } catch (final Exception ignored) {}
        }
        try {
            final java.time.LocalDate date = java.time.LocalDate.parse(raw, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE);
            if (endOfDay) return date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L;
            return date.atStartOfDay(zone).toInstant().toEpochMilli();
        } catch (final Exception ignored) {}
        return null;
    }

    private static Long parseAuditTimestamp(final String entry) {
        if (entry == null || entry.length() < 19) return null;
        // format: [dd-MM-yy HH:mm:ss] action
        final int end = entry.indexOf(']');
        if (!entry.startsWith("[") || end <= 1) return null;
        final String ts = entry.substring(1, end).trim();
        try {
            final java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("dd-MM-yy HH:mm:ss");
            final java.time.LocalDateTime ldt = java.time.LocalDateTime.parse(ts, fmt);
            return ldt.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (final Exception ignored) {
            return null;
        }
    }

    private String exportBankAudit(final BankAccount bank, final List<String> entries, final String format) throws Exception {
        final boolean json = "json".equalsIgnoreCase(format) || "json".equalsIgnoreCase(format.trim());
        final java.nio.file.Path out = this.module.plugin().getDataFolder().toPath().resolve("modules").resolve("economy").resolve("exports");
        java.nio.file.Files.createDirectories(out);
        final String name = "bank-audit-" + sanitizeFile(bank.name()) + "-"
                + java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.now())
                + (json ? ".json" : ".csv");
        final java.nio.file.Path file = out.resolve(name);
        try (java.io.BufferedWriter writer = java.nio.file.Files.newBufferedWriter(file, java.nio.charset.StandardCharsets.UTF_8)) {
            if (json) {
                writer.write("[\n");
                for (int i = 0; i < entries.size(); i++) {
                    if (i > 0) writer.write(",\n");
                    final String entry = entries.get(i);
                    final Long ts = parseAuditTimestamp(entry);
                    final String action = BankAccount.formatAudit(entry);
                    writer.write("  {\"timestamp\":" + (ts == null ? 0L : ts) + ",\"action\":\"" + escapeJson(action) + "\",\"raw\":\"" + escapeJson(entry) + "\"}");
                }
                writer.write("\n]\n");
            } else {
                writer.write("timestamp,action,raw\n");
                for (final String entry : entries) {
                    final Long ts = parseAuditTimestamp(entry);
                    writer.write(String.valueOf(ts == null ? 0L : ts));
                    writer.write(',');
                    writer.write(csv(BankAccount.formatAudit(entry)));
                    writer.write(',');
                    writer.write(csv(entry));
                    writer.write('\n');
                }
            }
        }
        return file.toString();
    }

    private static String sanitizeFile(final String value) {
        if (value == null || value.isBlank()) return "bank";
        return value.replaceAll("[^a-zA-Z0-9._-]+", "_");
    }

    private static String csv(final String value) {
        if (value == null || value.isEmpty()) return "";
        final String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\n") || escaped.contains("\r") || escaped.contains("\"")) {
            return '"' + escaped + '"';
        }
        return escaped;
    }

    private static String escapeJson(final String value) {
        if (value == null || value.isEmpty()) return "";
        final StringBuilder sb = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            final char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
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
        bank.addAudit(player.getName() + " left the bank");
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
        bank.addAudit(player.getName() + " transferred ownership to " + memberName);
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
        if (bank.totalBalance().compareTo(new BigDecimal("0.0001")) > 0 && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.BANK_DISBAND_NOT_EMPTY, player);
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
            module.sendPrefixed(EconomyLang.BANK_ALREADY_MEMBER, player);
            return 0;
        }
        if (!bank.canAddMember() && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.BANK_MEMBER_LIMIT, player);
            return 0;
        }
        bank.addInvite(new BankInvite(bank, player.getUniqueId(), player.getName(), targetId, memberName,
                module.settings().bankInviteExpirySeconds() * 1000L));
        bank.addAudit(player.getName() + " invited " + memberName);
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
            module.sendPrefixed(EconomyLang.BANK_NO_PENDING_INVITE, player);
            return 0;
        }
        if (!bank.canAddMember() && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.BANK_MEMBER_LIMIT, player);
            return 0;
        }
        bank.removeInvite(inv.get());
        bank.setMember(player.getUniqueId(), Role.MEMBER);
        bank.addAudit(player.getName() + " accepted invite");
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
            module.sendPrefixed(EconomyLang.BANK_NO_PENDING_INVITE, player);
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
                            .with("%inviter%", () -> inv.inviterName())
                            .with("%expires%", () -> fmt.format(new Date(inv.expiresAt()))));
        }
        if (all.isEmpty())
            module.sendPrefixed(EconomyLang.BANK_NO_PENDING_INVITES, player);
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
                currency, BigDecimal.valueOf((Double) args.get(ARG_AMOUNT)),
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (handleResult(module, player, result)) {
            return 1;
        }
        module.sendPrefixed(EconomyLang.BANK_DEPOSITED, player, b -> b
                .with("%net%", () -> currency.format(result.net))
                .with("%bank%", bank::name)
                .with("%fee%", () -> currency.format(result.fee)));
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
                currency, BigDecimal.valueOf((Double) args.get(ARG_AMOUNT)),
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (handleResult(module, player, result)) {
            return 1;
        }
        module.sendPrefixed(EconomyLang.BANK_WITHDREW, player, b -> b
                .with("%net%", () -> currency.format(result.net))
                .with("%bank%", bank::name)
                .with("%fee%", () -> currency.format(result.fee)));
        return 1;
    }

    private int bankTransfer(final Player player, final CommandArguments args) {
        final BankAccount from = module.bankService().primaryBank(player.getUniqueId());
        if (from == null) {
            module.sendPrefixed(EconomyLang.ERROR_NO_BANK_SELECTED, player);
            return 0;
        }
        final BankAccount to = resolveBank(module, player, player.getUniqueId(), args);
        if (to == null) {
            return 0;
        }
        final Currency currency = resolveCurrencyArg(player, args);
        if (currency == null) {
            return 0;
        }
        final BigDecimal amount = BigDecimal.valueOf((Double) args.get(ARG_AMOUNT));
        final var result = module.bankService().transferToBank(player.getUniqueId(), player.getName(), from, to, currency, amount);
        if (!result.isSuccess()) {
            module.sendPrefixed(result.messageKey, player, b -> b
                    .with("%currency_name%", currency::name)
                    .with("%amount%", () -> currency.format(amount))
                    .with("%balance%", () -> currency.format(from.getBalance(currency))));
            return 0;
        }
        module.sendPrefixed(EconomyLang.BANK_TRANSFER_DONE, player, b -> b
                .with("%from_bank%", from::name)
                .with("%to_bank%", to::name)
                .with("%gross%", () -> currency.format(result.gross))
                .with("%fee%", () -> currency.format(result.fee))
                .with("%net%", () -> currency.format(result.net))
                .with("%currency_name%", currency::name));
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
        final BigDecimal amount = service.getAccount(player.getUniqueId()).getBalance(currency);
        if (amount .signum() <= 0) {
            module.sendPrefixed(EconomyLang.ERROR_NO_FUNDS_DEPOSIT, player);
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
        final BigDecimal amount = bank.getBalance(currency);
        if (amount .signum() <= 0) {
            module.sendPrefixed(EconomyLang.ERROR_BANK_NO_FUNDS, player);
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
            module.sendPrefixed(EconomyLang.ERROR_NO_BANK_AVAILABLE, player);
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
            module.sendPrefixed(EconomyLang.BANK_ALREADY_MEMBER, player);
            return 0;
        }
        bank.setMember(targetId, Role.MEMBER);
        bank.addAudit(player.getName() + " added " + name);
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_MEMBER_ADDED, player, b -> b
                .with("%target%", () -> name)
                .with("%bank%", bank::name));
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
            module.sendPrefixed(EconomyLang.BANK_TARGET_NOT_MEMBER, player);
            return 0;
        }
        if (bank.isOwner(targetId)) {
            module.sendPrefixed(EconomyLang.BANK_CANT_REMOVE_OWNER, player);
            return 0;
        }
        bank.removeMember(targetId);
        bank.addAudit(player.getName() + " removed " + name);
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_MEMBER_REMOVED, player, b -> b
                .with("%target%", () -> name)
                .with("%bank%", bank::name));
        return 1;
    }

    private int membersList(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        module.sendPrefixed(EconomyLang.BANK_MEMBERS_HEADER, player, b -> b.with("%bank%", bank::name));
        if (bank.members().isEmpty()) {
            module.sendPrefixed(EconomyLang.BANK_MEMBERS_EMPTY, player);
            return 1;
        }
        bank.members().forEach((uuid, member) -> {
            final String perms = bank.getPerms(uuid).stream().map(BankPerm::id).collect(Collectors.joining(","));
            module.sendPrefixed(EconomyLang.BANK_MEMBER_ENTRY, player, b -> b
                    .with("%member%", () -> Utils.nameOf(uuid))
                    .with("%role%", () -> member.role().displayName())
                    .with("%perms%", () -> perms));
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
            module.sendPrefixed(EconomyLang.BANK_NO_MEMBERS_REMOVE, player);
            return 1;
        }
        toRemove.forEach(bank::removeMember);
        bank.addAudit(player.getName() + " removed all members (" + toRemove.size() + ")");
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_MEMBERS_REMOVED_ALL, player, b -> b
                .with("%count%", () -> String.valueOf(toRemove.size()))
                .with("%bank%", bank::name));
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
            module.sendPrefixed(EconomyLang.BANK_OWNER_ROLE_LOCKED, player);
            return 0;
        }
        bank.setMember(targetId, role);
        if (role == Role.OWNER) {
            bank.setOwner(targetId);
        }
        bank.addAudit(player.getName() + " set role of " + name + " to "
                + role.name());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_ROLE_SET, player, b -> b
                .with("%target%", () -> name)
                .with("%role%", () -> role.name().toLowerCase(Locale.ROOT))
                .with("%bank%", bank::name));
        return 1;
    }

    private int limits(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            return 0;
        }
        final String type = String.valueOf(args.get(ARG_LIMIT_TYPE)).toLowerCase(Locale.ROOT);
        final Object valueObj = args.get(ARG_VALUE);
        if (valueObj instanceof final Double valueRaw) {
            final BigDecimal value = BigDecimal.valueOf(valueRaw);
            if (!canManage(player, bank)) {
                module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
                return 0;
            }
            switch (type) {
                case "withdraw" -> {
                    bank.setDailyWithdrawLimit(value);
                    module.dataManager().saveBank(bank);
                    module.sendPrefixed(EconomyLang.BANK_LIMIT_WITHDRAW_SET, player,
                            b -> b.with("%value%", () -> formatLimit(value)));
                    return 1;
                }
                case "deposit" -> {
                    bank.setDailyDepositLimit(value);
                    module.dataManager().saveBank(bank);
                    module.sendPrefixed(EconomyLang.BANK_LIMIT_DEPOSIT_SET, player,
                            b -> b.with("%value%", () -> formatLimit(value)));
                    return 1;
                }
                default -> {
                    module.sendPrefixed(EconomyLang.BANK_LIMIT_TYPE_USAGE, player);
                    return 0;
                }
            }
        }
        switch (type) {
            case "withdraw" ->
                module.sendPrefixed(EconomyLang.BANK_LIMIT_WITHDRAW_INFO, player,
                        b -> b.with("%value%", () -> formatLimit(bank.dailyWithdrawLimit())));
            case "deposit" ->
                module.sendPrefixed(EconomyLang.BANK_LIMIT_DEPOSIT_INFO, player,
                        b -> b.with("%value%", () -> formatLimit(bank.dailyDepositLimit())));
            default -> {
                module.sendPrefixed(EconomyLang.BANK_LIMIT_TYPE_USAGE, player);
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
            module.sendPrefixed(EconomyLang.BANK_PERM_UNKNOWN, player,
                    b -> b.with("%perms%", () -> Arrays.stream(BankPerm.values())
                            .map(BankPerm::id).collect(Collectors.joining(", "))));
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
            module.sendPrefixed(EconomyLang.BANK_PERM_INVALID_STATE, player);
        }

        bank.setPerm(targetId, perm, enabled);
        bank.addAudit(player.getName() + " set perm " + perm.id() + "=" + enabled + " for "
                + name);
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
        module.sendPrefixed(EconomyLang.BANK_REQUESTS_HEADER, player, b -> b
                .with("%bank%", bank::name)
                .with("%count%", () -> String.valueOf(pending.size())));
        for (final BankWithdrawalRequest r : pending) {
            module.sendPrefixed(EconomyLang.BANK_REQUESTS_ENTRY, player, b -> b
                    .with("%request_id%", r::id)
                    .with("%account%", () -> r.account().name())
                    .with("%amount%", () -> r.currency().format(r.gross()))
                    .with("%currency%", () -> r.currency().name()));
        }
        if (pending.isEmpty()) {
            module.sendPrefixed(EconomyLang.BANK_REQUESTS_EMPTY, player);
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
        final String id = (String) args.get("requestId");
        final String raw = (String) args.get(ARG_NOTE);
        final Map<String, String> flags = parseFlags(raw);
        BankAccount resolvedBank = module.bankService().primaryBank(player.getUniqueId());
        final String bankArg = flag(flags, "bank");
        if (bankArg != null) {
            resolvedBank = module.bankService().resolveBank(player, bankArg);
        }
        final BankAccount bank = resolvedBank;
        if (bank == null) {
            module.sendPrefixed(EconomyLang.ERROR_NO_BANK_SELECTED, player);
            return 0;
        }
        // Note is raw text minus parsed flags; keep it simple.
        String note = raw;
        if (note != null) {
            note = note.replaceAll("(?i)--bank\\s+\\S+", "").trim();
            if (note.isBlank()) note = null;
        }
        final EconomyResultBankPlayerTransfer result = module.bankService().denyBankWithdrawal(player.getUniqueId(),
                player.getName(),
                bank,
                id, note);
        if (handleResult(module, player, result)) {
            return 1;
        }
        module.sendPrefixed(EconomyLang.BANK_APPROVAL_DENIED, player,
                b -> b.with("%request_id%", () -> id).with("%bank%", bank::name));
        return 1;
    }

    private Currency resolveCurrencyArg(final Player player, final CommandArguments args) {
        final String curArg = (String) args.get(ARG_CURRENCY);
        final String bankArg = (String) args.get(ARG_BANK);
        // disambiguate: if currency arg is actually a bank and bank arg is absent
        if (curArg != null && bankArg == null && module.dataManager().getCurrency(curArg) == null
                && module.bankService().findBank(curArg) != null) {
            // treat as bank, currency default
            return resolveCurrency(module, player, (String) null);
        }
        return resolveCurrency(module, player, curArg);
    }

    private String formatLimit(final BigDecimal value) {
        return value .signum() < 0 ? "unlimited" : String.valueOf(value);
    }

    private BankAccount getBankOrOpen(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBank(module, player, player.getUniqueId(), args);
        if (bank == null) {
            module.openBankList(player, player.getUniqueId());
        }
        return bank;
    }
}
