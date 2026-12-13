package su.nightexpress.sunlight.moduleImpl.economy.command;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.arguments.GreedyStringArgument;
import dev.jorel.commandapi.arguments.StringArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.*;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm.Role;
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
                .executes((sender, args) -> {
                    module.openBank((Player) sender);
                    return 1;
                })
                .withAliases("banks")
                .withSubcommands(
                        new CommandAPICommand("info")
                                .withPermission(EconomyPerms.COMMAND_BANK_INFO)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg())
                                .executes(
                                        (dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> info((Player) s, a)),
                        new CommandAPICommand("balance")
                                .withPermission(EconomyPerms.COMMAND_BANK_BALANCE)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(currencyArg(), bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> balance((Player) s,
                                        a)),
                        new CommandAPICommand("list")
                                .withPermission(EconomyPerms.COMMAND_BANK_LIST)
                                .withRequirement(s -> s instanceof Player)
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> list((Player) s)),
                        new CommandAPICommand("select")
                                .withPermission(EconomyPerms.COMMAND_BANK_SELECT)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(bankArgRequired())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> select((Player) s,
                                        a)),
                        new CommandAPICommand("create")
                                .withPermission(EconomyPerms.COMMAND_BANK_CREATE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument(ARG_NAME))
                                .withOptionalArguments(new StringArgument(ARG_TYPE)
                                        .replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(
                                                Arrays.stream(BankAccount.Type.values())
                                                        .map(t -> t.name().toLowerCase(Locale.ROOT)).toList())))
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> create((Player) s,
                                        a)),
                        new CommandAPICommand("rename")
                                .withPermission(EconomyPerms.COMMAND_BANK_RENAME)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new GreedyStringArgument(ARG_NAME))
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> rename((Player) s,
                                        a)),
                        new CommandAPICommand("type")
                                .withPermission(EconomyPerms.COMMAND_BANK_TYPE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument(ARG_TYPE)
                                        .replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(
                                                Arrays.stream(BankAccount.Type.values())
                                                        .map(t -> t.name().toLowerCase(Locale.ROOT)).toList())))
                                .withOptionalArguments(bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> setType((Player) s,
                                        a)),
                        new CommandAPICommand("approval")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(new DoubleArgument(ARG_AMOUNT, -1D), bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> approval((Player) s, a)),
                        new CommandAPICommand("memberlimit")
                                .withPermission(EconomyPerms.COMMAND_BANK_MEMBERLIMIT)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg())
                                .withOptionalArguments(new DoubleArgument(ARG_AMOUNT, -1D), bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> memberLimit((Player) s, a)),
                        new CommandAPICommand("audit")
                                .withPermission(EconomyPerms.COMMAND_BANK_AUDIT)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(new GreedyStringArgument(ARG_FILTERS))
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> audit((Player) s,
                                        a)),
                        new CommandAPICommand("leave")
                                .withPermission(EconomyPerms.COMMAND_BANK_LEAVE)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> leave((Player) s,
                                        a)),
                        new CommandAPICommand("disband")
                                .withPermission(EconomyPerms.COMMAND_BANK_DISBAND)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> disband((Player) s,
                                        a)),
                        new CommandAPICommand("transferowner")
                                .withPermission(EconomyPerms.COMMAND_BANK_DISBAND)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg())
                                .withOptionalArguments(bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> transferOwner((Player) s,
                                        a)),
                        new CommandAPICommand("invite")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg())
                                .withOptionalArguments(bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> invite((Player) s,
                                        a)),
                        new CommandAPICommand("accept")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(bankArgRequired())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> accept((Player) s,
                                        a)),
                        new CommandAPICommand("deny")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(bankArgRequired())
                                .executes(
                                        (dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> deny((Player) s, a)),
                        new CommandAPICommand("invites")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                .withRequirement(s -> s instanceof Player)
                                .executes(
                                        (dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> invites((Player) s)),
                        new CommandAPICommand("deposit")
                                .withPermission(EconomyPerms.COMMAND_BANK)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(currencyArg(), bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> bankDeposit((Player) s, a)),
                        new CommandAPICommand("withdraw")
                                .withPermission(EconomyPerms.COMMAND_BANK)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(currencyArg(), bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> bankWithdraw((Player) s, a)),
                        new CommandAPICommand("depositall")
                                .withPermission(EconomyPerms.COMMAND_BANK_DEPOSIT_ALL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(currencyArg(), bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> depositAll((Player) s, a)),
                        new CommandAPICommand("withdrawall")
                                .withPermission(EconomyPerms.COMMAND_BANK_WITHDRAW_ALL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(currencyArg(), bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> withdrawAll((Player) s, a)),
                        new CommandAPICommand("settings")
                                .withPermission(EconomyPerms.COMMAND_BANK_SETTINGS)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> settingsCmd((Player) s, a)),
                        new CommandAPICommand("menu")
                                .withPermission(EconomyPerms.COMMAND_BANK_MENU)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg())
                                .executes(
                                        (dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> menu((Player) s, a)),
                        new CommandAPICommand("members")
                                .withPermission(EconomyPerms.COMMAND_BANK_MEMBERS)
                                .withRequirement(s -> s instanceof Player)
                                .withSubcommands(
                                        new CommandAPICommand("add").withArguments(memberArg())
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                                        a) -> memberAdd((Player) s, a)),
                                        new CommandAPICommand("remove").withArguments(memberArg())
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                                        a) -> memberRemove((Player) s, a)),
                                        new CommandAPICommand("list").withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                                        a) -> membersList((Player) s, a)),
                                        new CommandAPICommand("removeall").withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                                        a) -> membersRemoveAll((Player) s, a)))
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> membersList((Player) s, a)),
                        new CommandAPICommand("role")
                                .withPermission(EconomyPerms.COMMAND_BANK_ROLE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg(),
                                        new StringArgument(ARG_ROLE).replaceSuggestions(
                                                dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(roleIds())))
                                .withOptionalArguments(bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> setRole((Player) s,
                                        a)),
                        new CommandAPICommand("roles")
                                .withPermission(EconomyPerms.COMMAND_BANK_ROLE)
                                .withRequirement(s -> s instanceof Player)
                                .executes((sender, args) -> {
                                    sender.sendMessage("§6Bank roles: §f" + String.join(", ", roleIds()));
                                    sender.sendMessage("§6Bank perms: §f" + Arrays.stream(BankPerm.values())
                                            .map(BankPerm::id).collect(Collectors.joining(", ")));
                                    return 1;
                                }),
                        new CommandAPICommand("limits")
                                .withPermission(EconomyPerms.COMMAND_BANK_LIMITS)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument(ARG_LIMIT_TYPE)
                                        .replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions
                                                .strings("withdraw", "deposit")))
                                .withOptionalArguments(new DoubleArgument(ARG_VALUE, -1D), bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> limits((Player) s,
                                        a)),
                        new CommandAPICommand("perm")
                                .withPermission(EconomyPerms.COMMAND_BANK_PERM)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(memberArg(),
                                        new StringArgument(ARG_PERM).replaceSuggestions(
                                                dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(
                                                        Arrays.stream(BankPerm.values()).map(BankPerm::id).toList())),
                                        new StringArgument(ARG_ENABLED)
                                                .replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions
                                                        .strings("true", "false", "toggle")))
                                .withOptionalArguments(bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> memberPerm((Player) s, a)),
                        new CommandAPICommand("requests")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withOptionalArguments(bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> requests((Player) s, a)),
                        new CommandAPICommand("approve")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument("requestId"))
                                .withOptionalArguments(bankArg())
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> approve((Player) s,
                                        a)),
                        new CommandAPICommand("denyrequest")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new StringArgument("requestId"))
                                .withOptionalArguments(new GreedyStringArgument(ARG_NOTE))
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                        a) -> denyRequest((Player) s, a))));

    }

    private StringArgument bankArg() {
        return (StringArgument) new StringArgument(ARG_BANK)
                .replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(
                        info -> bankIds(module, info.sender() instanceof final Player p ? p : null)
                                .toArray(String[]::new)));
    }

    private StringArgument bankArgRequired() {
        return (StringArgument) new StringArgument(ARG_BANK)
                .replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(
                        info -> bankIds(module, info.sender() instanceof final Player p ? p : null)
                                .toArray(String[]::new)));
    }

    private StringArgument currencyArg() {
        return (StringArgument) new StringArgument(ARG_CURRENCY)
                .replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions
                        .strings(info -> currencyIds(module).toArray(String[]::new)));
    }

    private StringArgument memberArg() {
        return (StringArgument) new StringArgument(ARG_MEMBER)
                .replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions
                        .strings(info -> CommandArgumentConstants.onlinePlayerNames().toArray(String[]::new)));
    }

    private List<String> roleIds() {
        return Arrays.stream(Role.values()).map(r -> r.name().toLowerCase(Locale.ROOT)).toList();
    }

    private BankAccount getBank(final Player player, final CommandArguments args) {
        return resolveBankArg(module, player, (String) args.get(ARG_BANK));
    }

    private BankAccount getBankOrOpen(final Player player, final CommandArguments args) {
        return resolveBankArgOrOpen(module, player, (String) args.get(ARG_BANK));
    }

    private boolean canManage(final Player player, final BankAccount bank) {
        return player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN) || bank.isOwner(player.getUniqueId())
                || bank.hasPerm(player.getUniqueId(), BankPerm.MANAGE_SETTINGS)
                || bank.hasPerm(player.getUniqueId(), BankPerm.MANAGE_MEMBERS);
    }

    private int info(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        module.sendPrefixed(EconomyLang.BANK_INFO, player, b -> b
                .with("%bank%", () -> bank.name())
                .with("%bank_id%", bank::id)
                .with("%bank_type%", () -> bank.type().name().toLowerCase(Locale.ROOT))
                .with("%owner%", () -> Utils.nameOf(bank.ownerId()))
                .with("%members%", () -> String.valueOf(bank.members().size()))
                .with("%frozen%", () -> String.valueOf(bank.isFrozen())));
        player.sendMessage("§7Approval threshold: §f" + formatLimit(bank.approvalThreshold()));
        player.sendMessage("§7Daily withdraw limit: §f" + formatLimit(bank.dailyWithdrawLimit()));
        player.sendMessage("§7Daily deposit limit: §f" + formatLimit(bank.dailyDepositLimit()));
        player.sendMessage("§7Pending requests: §f" + bank.pendingWithdrawalRequests().size());
        for (final Currency c : module.dataManager().getCurrencies().values()) {
            if (!c.isUsable())
                continue;
            player.sendMessage(" §e" + c.name() + ": §a" + c.format(bank.getBalance(c.id())));
        }
        return 1;
    }

    private int balance(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBankArg(module, player, resolveBankArgDisambiguated(player, args));
        if (bank == null)
            return 0;
        final Currency currency = resolveCurrencyArg(player, args);
        if (currency == null)
            return 0;
        module.sendPrefixed(EconomyLang.BANK_BALANCE, player, b -> b
                .with("%bank%", () -> bank.name())
                .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.BALANCE,
                        () -> currency.format(bank.getBalance(currency.id())))
                .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.CURRENCY_NAME,
                        currency::name));
        return 1;
    }

    private int list(final Player player) {
        final List<BankAccount> banks = module.banksOf(player.getUniqueId());
        module.sendPrefixed(EconomyLang.BANK_LIST_HEADER, player,
                b -> b.with("%count%", () -> String.valueOf(banks.size())));
        if (banks.isEmpty()) {
            player.sendMessage("§7No banks.");
            return 1;
        }
        final String selected = service.getAccount(player.getUniqueId()).selectedBankId();
        for (final BankAccount bank : banks) {
            final String sel = bank.id().equalsIgnoreCase(selected) ? " §a(selected)" : "";
            final BankMember member = bank.members().get(player.getUniqueId());
            module.sendPrefixed(EconomyLang.BANK_LIST_ENTRY, player, b -> b
                    .with("%bank%", () -> bank.name())
                    .with("%bank_id%", bank::id)
                    .with("%bank_type%", () -> bank.typeName())
                    .with("%role%", () -> member == null ? "-" : member.roleName())
                    .with("%selected%", () -> sel));
        }
        return 1;
    }

    private int select(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        module.selectBank(player, bank);
        module.sendPrefixed(EconomyLang.BANK_SELECTED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int create(final Player player, final CommandArguments args) {
        final String name = (String) args.get(ARG_NAME);
        final String typeRaw = (String) args.get(ARG_TYPE);
        BankAccount.Type type = BankAccount.Type.PERSONAL;
        if (typeRaw != null) {
            try {
                type = BankAccount.Type.valueOf(typeRaw.toUpperCase(Locale.ROOT));
            } catch (final Exception e) {
                player.sendMessage("§cUnknown bank type.");
                return 0;
            }
        }
        if (type == BankAccount.Type.GOVERNMENT && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final BankAccount bank = module.createBank(player, name, type);
        if (bank == null) {
            module.sendPrefixed(EconomyLang.ERROR_BANK_LIMIT, player);
            return 0;
        }
        module.sendPrefixed(EconomyLang.BANK_CREATED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int rename(final Player player, final CommandArguments args) {
        final String raw = (String) args.get(ARG_NAME);
        final String name = raw;
        // allow "New Name --bank id" not needed; simple: last token may be bank if
        // matches? Keep simple: rename uses selected bank, name is greedy.
        final BankAccount bank = module.primaryBank(player);
        if (bank == null) {
            player.sendMessage("§cNo bank selected.");
            return 0;
        }
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        bank.setName(name.trim());
        bank.addAudit(player.getName() + " renamed bank to " + bank.name(), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_RENAMED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int setType(final Player player, final CommandArguments args) {
        final String typeRaw = (String) args.get(ARG_TYPE);
        BankAccount.Type type;
        try {
            type = BankAccount.Type.valueOf(typeRaw.toUpperCase(Locale.ROOT));
        } catch (final Exception e) {
            player.sendMessage("§cUnknown bank type.");
            return 0;
        }
        if (type == BankAccount.Type.GOVERNMENT && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        bank.setType(type);
        bank.addAudit(player.getName() + " set type to " + type.name(), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_TYPE_SET, player, b -> b.with("%bank%", () -> bank.name())
                .with("%bank_type%", () -> type.name().toLowerCase(Locale.ROOT)));
        return 1;
    }

    private int approval(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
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
        module.sendPrefixed(EconomyLang.BANK_APPROVAL_SET, player,
                b -> b.with("%bank%", () -> bank.name()).with("%value%", () -> formatLimit(value)));
        return 1;
    }

    private int memberLimit(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String memberName = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, service, player, memberName);
        if (targetId == null)
            return 0;
        final Object amtObj = args.get(ARG_AMOUNT);
        if (!(amtObj instanceof final Double d)) {
            final double cur = bank.dailyWithdrawLimit(targetId);
            player.sendMessage(
                    "§6Member daily withdraw limit for §f" + Utils.nameOf(targetId) + "§6: §f" + formatLimit(cur));
            return 1;
        }
        bank.setDailyWithdrawLimit(targetId, d);
        bank.addAudit(player.getName() + " set member limit for " + Utils.nameOf(targetId)
                + " to " + d, module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_MEMBER_LIMIT_SET, player, b -> b.with("%bank%", () -> bank.name())
                .with("%target%", () -> Utils.nameOf(targetId)).with("%value%", () -> formatLimit(d)));
        return 1;
    }

    private int audit(final Player player, final CommandArguments args) {
        BankAccount bank = module.primaryBank(player);
        final String raw = (String) args.get(ARG_FILTERS);
        final Map<String, String> flags = parseFlags(raw);
        final String bankArg = flag(flags, "bank");
        if (bankArg != null)
            bank = module.resolveBank(player, bankArg);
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
        module.sendPrefixed(EconomyLang.BANK_AUDIT_HEADER, player, b -> b.with("%bank%", () -> fBank.name())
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
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        if (bank.isOwner(player.getUniqueId())) {
            player.sendMessage("§cOwner cannot leave. Transfer ownership or disband.");
            return 0;
        }
        if (!bank.members().containsKey(player.getUniqueId())) {
            player.sendMessage("§cYou are not a member of this bank.");
            return 0;
        }
        bank.removeMember(player.getUniqueId());
        bank.addAudit(player.getName() + " left the bank", module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_LEFT, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int transferOwner(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!bank.isOwner(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String memberName = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, service, player, memberName);
        if (targetId == null) return 0;
        if (bank.isOwner(targetId)) {
            player.sendMessage("§cThat player is already the owner.");
            return 0;
        }
        bank.setOwner(targetId);
        bank.addAudit(player.getName() + " transferred ownership to " + Utils.nameOf(targetId), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_OWNER_SET, player, b -> b
                .with("%bank%", bank::name)
                .with(EconomyPlaceholders.TARGET, () -> Utils.nameOf(targetId)));
        return 1;
    }

    private int disband(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        if (!bank.isOwner(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final double total = bank.balances().values().stream().mapToDouble(Double::doubleValue).sum();
        if (total > 0.0001D && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            player.sendMessage("§cBank must be empty before disbanding. Withdraw all funds first.");
            return 0;
        }
        final String name = bank.name();
        module.disbandBank(bank);
        module.sendPrefixed(EconomyLang.BANK_DISBANDED, player, b -> b.with("%bank%", () -> name));
        return 1;
    }

    private int invite(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        if (!bank.canInvite(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String memberName = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, service, player, memberName);
        if (targetId == null)
            return 0;
        if (bank.members().containsKey(targetId)) {
            player.sendMessage("§cThat player is already a member.");
            return 0;
        }
        if (!bank.canAddMember() && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            player.sendMessage("§cThis bank has reached its member limit.");
            return 0;
        }
        final long now = System.currentTimeMillis();
        final long expires = now + module.settings().bankInviteExpirySeconds() * 1000L;
        bank.addInvite(new BankInvite(bank.id(), player.getUniqueId(), targetId, now, expires));
        bank.addAudit(player.getName() + " invited " + Utils.nameOf(targetId), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_INVITE_SENT, player,
                b -> b.with("%target%", () -> Utils.nameOf(targetId)).with("%bank%", () -> bank.name()));
        final Player target = Bukkit.getPlayer(targetId);
        if (target != null) {
            module.sendPrefixed(EconomyLang.BANK_INVITE_RECEIVED, target,
                    b -> b.with("%bank%", () -> bank.name()).with(
                            su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.PLAYER,
                            player::getName));
        }
        return 1;
    }

    private int accept(final Player player, final CommandArguments args) {
        final String bankArg = (String) args.get(ARG_BANK);
        final BankAccount bank = module.findBank(bankArg);
        if (bank == null) {
            module.sendPrefixed(EconomyLang.ERROR_BANK_NOT_FOUND, player,
                    b -> b.with(su.nightexpress.nightcore.util.Placeholders.GENERIC_INPUT, () -> bankArg));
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
        bank.removeInvite(player.getUniqueId());
        bank.setMember(player.getUniqueId(), Role.MEMBER);
        bank.addAudit(player.getName() + " accepted invite", module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        module.selectBank(player, bank);
        module.sendPrefixed(EconomyLang.BANK_INVITE_ACCEPTED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int deny(final Player player, final CommandArguments args) {
        final String bankArg = (String) args.get(ARG_BANK);
        final BankAccount bank = module.findBank(bankArg);
        if (bank == null) {
            module.sendPrefixed(EconomyLang.ERROR_BANK_NOT_FOUND, player,
                    b -> b.with(su.nightexpress.nightcore.util.Placeholders.GENERIC_INPUT, () -> bankArg));
            return 0;
        }
        final Optional<BankInvite> inv = bank.getInvite(player.getUniqueId());
        if (inv.isEmpty()) {
            player.sendMessage("§cNo pending invite for that bank.");
            return 0;
        }
        bank.removeInvite(player.getUniqueId());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_INVITE_DENIED, player, b -> b.with("%bank%", () -> bank.name()));
        return 1;
    }

    private int invites(final Player player) {
        final List<BankInvite> all = new ArrayList<>();
        for (final BankAccount bank : module.dataManager().getBanks().values()) {
            bank.pruneExpired();
            for (final BankInvite inv : bank.invites())
                if (inv.targetId().equals(player.getUniqueId()))
                    all.add(inv);
        }
        module.sendPrefixed(EconomyLang.BANK_INVITES_HEADER, player,
                b -> b.with("%count%", () -> String.valueOf(all.size())));
        final SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        for (final BankInvite inv : all) {
            final BankAccount bank = module.dataManager().getBanks().get(inv.bankId());
            final String bankName = bank == null ? inv.bankId() : bank.name();
            module.sendPrefixed(EconomyLang.BANK_INVITES_ENTRY, player, b -> b
                    .with("%bank%", () -> bankName)
                    .with("%inviter%", () -> Utils.nameOf(inv.inviterId()))
                    .with("%expires%", () -> fmt.format(new Date(inv.expiresAt()))));
        }
        if (all.isEmpty())
            player.sendMessage("§7No pending invites.");
        return 1;
    }

    private int bankDeposit(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBankArgOrOpen(module, player, resolveBankArgDisambiguated(player, args));
        if (bank == null) {
            player.sendMessage("§cNo bank available.");
            return 0;
        }
        final Currency currency = resolveCurrencyArg(player, args);
        if (currency == null)
            return 0;
        final double amount = (double) args.get(ARG_AMOUNT);
        final EconomyService.OperationResult res = service.bankDeposit(player.getUniqueId(), bank, currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) {
            sendConfirm(module, player, currency, "BANK_DEPOSIT", res);
            return 1;
        }
        if (!res.success) {
            handleFail(module, service, player, currency, res, null);
            return 0;
        }
        player.sendMessage("§aDeposited " + currency.format(res.net) + " to bank " + bank.name() + " (fee "
                + currency.format(res.fee) + ").");
        return 1;
    }

    private int bankWithdraw(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBankArg(module, player, resolveBankArgDisambiguated(player, args));
        if (bank == null) {
            player.sendMessage("§cNo bank available.");
            return 0;
        }
        final Currency currency = resolveCurrencyArg(player, args);
        if (currency == null)
            return 0;
        final double amount = (double) args.get(ARG_AMOUNT);
        final EconomyService.OperationResult res = service.bankWithdraw(player.getUniqueId(), bank, currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) {
            sendConfirm(module, player, currency, "BANK_WITHDRAW", res);
            return 1;
        }
        if (res.success && "APPROVAL_PENDING".equals(res.messageKey)) {
            module.sendPrefixed(EconomyLang.BANK_APPROVAL_PENDING, player, b -> b
                    .with("%request_id%", () -> res.requestId == null ? "?" : res.requestId)
                    .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.GROSS,
                            () -> currency.format(res.gross))
                    .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.CURRENCY_NAME,
                            currency::name)
                    .with("%bank%", () -> bank.name()));
            return 1;
        }
        if (!res.success) {
            handleFail(module, service, player, currency, res, null);
            return 0;
        }
        player.sendMessage("§aWithdrew " + currency.format(res.net) + " from bank " + bank.name() + " (fee "
                + currency.format(res.fee) + ").");
        return 1;
    }

    private int depositAll(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBankArgOrOpen(module, player, resolveBankArgDisambiguated(player, args));
        if (bank == null) {
            player.sendMessage("§cNo bank available.");
            return 0;
        }
        final Currency currency = resolveCurrencyArg(player, args);
        if (currency == null)
            return 0;
        final double amount = service.getAccount(player.getUniqueId()).getBalance(currency.id());
        if (amount <= 0D) {
            player.sendMessage("§cYou have no funds to deposit.");
            return 0;
        }
        final EconomyService.OperationResult res = service.bankDeposit(player.getUniqueId(), bank, currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) {
            sendConfirm(module, player, currency, "BANK_DEPOSIT_ALL", res);
            return 1;
        }
        if (!res.success) {
            handleFail(module, service, player, currency, res, null);
            return 0;
        }
        module.sendPrefixed(EconomyLang.BANK_DEPOSIT_ALL, player,
                b -> b.with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.NET,
                        () -> currency.format(res.net))
                        .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.CURRENCY_NAME,
                                currency::name)
                        .with("%bank%", () -> bank.name()));
        return 1;
    }

    private int withdrawAll(final Player player, final CommandArguments args) {
        final BankAccount bank = resolveBankArg(module, player, resolveBankArgDisambiguated(player, args));
        if (bank == null) {
            player.sendMessage("§cNo bank available.");
            return 0;
        }
        final Currency currency = resolveCurrencyArg(player, args);
        if (currency == null)
            return 0;
        final double amount = bank.getBalance(currency.id());
        if (amount <= 0D) {
            player.sendMessage("§cBank has no funds to withdraw.");
            return 0;
        }
        final EconomyService.OperationResult res = service.bankWithdraw(player.getUniqueId(), bank, currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) {
            sendConfirm(module, player, currency, "BANK_WITHDRAW_ALL", res);
            return 1;
        }
        if (res.success && "APPROVAL_PENDING".equals(res.messageKey)) {
            module.sendPrefixed(EconomyLang.BANK_APPROVAL_PENDING, player,
                    b -> b.with("%request_id%", () -> res.requestId == null ? "?" : res.requestId)
                            .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.GROSS,
                                    () -> currency.format(res.gross))
                            .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.CURRENCY_NAME,
                                    currency::name)
                            .with("%bank%", () -> bank.name()));
            return 1;
        }
        if (!res.success) {
            handleFail(module, service, player, currency, res, null);
            return 0;
        }
        module.sendPrefixed(EconomyLang.BANK_WITHDRAW_ALL, player,
                b -> b.with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.NET,
                        () -> currency.format(res.net))
                        .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.CURRENCY_NAME,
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
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        if (!bank.canInvite(player.getUniqueId()) && !canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String name = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, service, player, name);
        if (targetId == null)
            return 0;
        if (bank.members().containsKey(targetId)) {
            player.sendMessage("§cThat player is already a bank member.");
            return 0;
        }
        bank.setMember(targetId, Role.MEMBER);
        bank.addAudit(player.getName() + " added " + Utils.nameOf(targetId), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        player.sendMessage("§aAdded §f" + Utils.nameOf(targetId) + " §ato bank §f" + bank.name() + "§a.");
        return 1;
    }

    private int memberRemove(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        if (!canManage(player, bank)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String name = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, service, player, name);
        if (targetId == null)
            return 0;
        if (!bank.members().containsKey(targetId)) {
            player.sendMessage("§cThat player is not a bank member.");
            return 0;
        }
        if (bank.members().equals(targetId)) {
            player.sendMessage("§cYou cannot remove the bank owner.");
            return 0;
        }
        bank.removeMember(targetId);
        bank.addAudit(player.getName() + " removed " + Utils.nameOf(targetId), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        player.sendMessage("§aRemoved §f" + Utils.nameOf(targetId) + " §afrom bank §f" + bank.name() + "§a.");
        return 1;
    }

    private int membersList(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null) {
            player.sendMessage("§cNo bank available.");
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
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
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
        bank.addAudit(player.getName() + " removed all members (" + toRemove.size() + ")", module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        player.sendMessage("§aRemoved §f" + toRemove.size() + " §amember(s) from bank §f" + bank.name() + "§a.");
        return 1;
    }

    private int setRole(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        if (!canManage(player, bank) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String name = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, service, player, name);
        if (targetId == null)
            return 0;
        final String roleRaw = String.valueOf(args.get(ARG_ROLE)).toUpperCase(Locale.ROOT);
        final Role role;
        try {
            role = Role.valueOf(roleRaw);
        } catch (final IllegalArgumentException ex) {
            player.sendMessage("§cUnknown role. Use: " + String.join(", ", roleIds()));
            return 0;
        }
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
        if (role == Role.OWNER)
            bank.setOwner(targetId);
        bank.addAudit(player.getName() + " set role of " + Utils.nameOf(targetId) + " to "
                + role.name(), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        player.sendMessage("§aSet §f" + Utils.nameOf(targetId) + " §arole to §f"
                + role.name().toLowerCase(Locale.ROOT) + " §ain bank §f" + bank.name() + "§a.");
        return 1;
    }

    private int limits(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null) {
            player.sendMessage("§cNo bank available.");
            return 0;
        }
        final String type = String.valueOf(args.get(ARG_LIMIT_TYPE)).toLowerCase(Locale.ROOT);
        final Object valueObj = args.get(ARG_VALUE);
        if (valueObj instanceof final Double value) {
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
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        if (!canManage(player, bank) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final String name = (String) args.get(ARG_MEMBER);
        final UUID targetId = resolvePlayerOrNotify(module, service, player, name);
        if (targetId == null)
            return 0;
        final BankPerm perm = BankPerm.fromInput((String) args.get(ARG_PERM));
        if (perm == null) {
            player.sendMessage("§cUnknown bank perm. Use: "
                    + Arrays.stream(BankPerm.values()).map(BankPerm::id).collect(Collectors.joining(", ")));
            return 0;
        }
        final String enabledRaw = String.valueOf(args.get(ARG_ENABLED)).toLowerCase(Locale.ROOT);
        boolean enabled = enabledRaw.equals("true") || enabledRaw.equals("on") || enabledRaw.equals("yes")
                || (enabledRaw.equals("toggle") && !bank.hasPerm(targetId, perm));
        if (!(enabledRaw.equals("true") || enabledRaw.equals("false") || enabledRaw.equals("on")
                || enabledRaw.equals("off") || enabledRaw.equals("yes") || enabledRaw.equals("no")
                || enabledRaw.equals("toggle"))) {
            player.sendMessage("§cUse true, false, or toggle.");
            return 0;
        }
        if (enabledRaw.equals("false") || enabledRaw.equals("off") || enabledRaw.equals("no"))
            enabled = false;
        bank.setPerm(targetId, perm, enabled);
        bank.addAudit(player.getName() + " set perm " + perm.id() + "=" + enabled + " for "
                + Utils.nameOf(targetId), module.settings().bankAuditCap());
        module.dataManager().saveBank(bank);
        final boolean en = enabled;
        module.sendPrefixed(EconomyLang.BANK_PERMISSION_SET, player,
                b -> b.with("%perm%", perm::id).with("%target%", () -> Utils.nameOf(targetId))
                        .with("%bank%", () -> bank.name()).with("%state%", () -> String.valueOf(en)));
        return 1;
    }

    private int requests(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null) {
            player.sendMessage("§cNo bank available.");
            return 0;
        }
        if (!bank.canApprove(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        final List<BankWithdrawalRequest> pending = bank.pendingWithdrawalRequests();
        player.sendMessage("§6Pending withdrawal requests for §f" + bank.name() + "§6: §f" + pending.size());
        for (final BankWithdrawalRequest r : pending) {
            final Currency c = module.dataManager().getCurrency(r.currencyId());
            final String amt = c == null ? String.valueOf(r.gross()) : c.format(r.gross());
            player.sendMessage(
                    " §e" + r.id() + " §7" + Utils.nameOf(r.actorId()) + " §f" + amt + " §7" + r.currencyId());
        }
        if (pending.isEmpty())
            player.sendMessage("§7No pending requests.");
        return 1;
    }

    private int approve(final Player player, final CommandArguments args) {
        final BankAccount bank = getBank(player, args);
        if (bank == null)
            return 0;
        final String id = (String) args.get("requestId");
        final EconomyService.OperationResult res = service.approveBankWithdrawal(player.getUniqueId(), bank, id);
        if (!res.success) {
            handleFail(module, service, player, module.dataManager().getPrimaryCurrency(), res, null);
            return 0;
        }
        module.sendPrefixed(EconomyLang.BANK_APPROVAL_APPROVED, player,
                b -> b.with("%request_id%", () -> id).with("%bank%", () -> bank.name()));
        return 1;
    }

    private int denyRequest(final Player player, final CommandArguments args) {
        // greedy note may include bank id at end? keep simple: denyrequest <id>
        // [note...], uses selected bank
        final BankAccount bank = module.primaryBank(player);
        if (bank == null) {
            player.sendMessage("§cNo bank selected.");
            return 0;
        }
        final String id = (String) args.get("requestId");
        final String note = (String) args.get(ARG_NOTE);
        final EconomyService.OperationResult res = service.denyBankWithdrawal(player.getUniqueId(), bank, id, note);
        if (!res.success) {
            handleFail(module, service, player, module.dataManager().getPrimaryCurrency(), res, null);
            return 0;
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
                && module.findBank(curArg) != null) {
            // treat as bank, currency default
            return service.resolveCurrency(null);
        }
        return currencyOrDefault(module, service, player, curArg);
    }

    private String resolveBankArgDisambiguated(final Player player, final CommandArguments args) {
        final String curArg = (String) args.get(ARG_CURRENCY);
        final String bankArg = (String) args.get(ARG_BANK);
        if (bankArg != null)
            return bankArg;
        if (curArg != null && module.dataManager().getCurrency(curArg) == null && module.findBank(curArg) != null)
            return curArg;
        return null;
    }

    private String formatLimit(final double value) {
        return value < 0D ? "unlimited" : String.valueOf(value);
    }
}
