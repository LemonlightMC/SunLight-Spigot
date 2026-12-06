package su.nightexpress.sunlight.moduleImpl.economy.command;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.arguments.GreedyStringArgument;
import dev.jorel.commandapi.arguments.IntegerArgument;
import dev.jorel.commandapi.arguments.StringArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.*;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;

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
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> info((Player) s, a)),
                        new CommandAPICommand("balance")
                                .withPermission(EconomyPerms.COMMAND_BANK_BALANCE)
                                                .withRequirement(s -> s instanceof Player)
                                                .withOptionalArguments(currencyArg(), bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> balance((Player) s, a)),
                        new CommandAPICommand("list")
                                .withPermission(EconomyPerms.COMMAND_BANK_LIST)
                                                .withRequirement(s -> s instanceof Player)
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> list((Player) s)),
                        new CommandAPICommand("select")
                                .withPermission(EconomyPerms.COMMAND_BANK_SELECT)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(bankArgRequired())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> select((Player) s, a)),
                        new CommandAPICommand("create")
                                .withPermission(EconomyPerms.COMMAND_BANK_CREATE)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(new StringArgument(ARG_NAME))
                                                .withOptionalArguments(new StringArgument(ARG_TYPE).replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(
                                                        Arrays.stream(BankAccount.Type.values()).map(t -> t.name().toLowerCase(Locale.ROOT)).toList())))
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> create((Player) s, a)),
                        new CommandAPICommand("rename")
                                .withPermission(EconomyPerms.COMMAND_BANK_RENAME)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(new GreedyStringArgument(ARG_NAME))
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> rename((Player) s, a)),
                        new CommandAPICommand("type")
                                .withPermission(EconomyPerms.COMMAND_BANK_TYPE)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(new StringArgument(ARG_TYPE).replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(
                                                        Arrays.stream(BankAccount.Type.values()).map(t -> t.name().toLowerCase(Locale.ROOT)).toList())))
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> setType((Player) s, a)),
                        new CommandAPICommand("approval")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                                .withRequirement(s -> s instanceof Player)
                                                .withOptionalArguments(new DoubleArgument(ARG_AMOUNT, -1D), bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> approval((Player) s, a)),
                        new CommandAPICommand("memberlimit")
                                .withPermission(EconomyPerms.COMMAND_BANK_MEMBERLIMIT)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(memberArg())
                                                .withOptionalArguments(new DoubleArgument(ARG_AMOUNT, -1D), bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> memberLimit((Player) s, a)),
                        new CommandAPICommand("audit")
                                .withPermission(EconomyPerms.COMMAND_BANK_AUDIT)
                                                .withRequirement(s -> s instanceof Player)
                                                .withOptionalArguments(new GreedyStringArgument(ARG_FILTERS))
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> audit((Player) s, a)),
                        new CommandAPICommand("leave")
                                .withPermission(EconomyPerms.COMMAND_BANK_LEAVE)
                                                .withRequirement(s -> s instanceof Player)
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> leave((Player) s, a)),
                        new CommandAPICommand("disband")
                                .withPermission(EconomyPerms.COMMAND_BANK_DISBAND)
                                                .withRequirement(s -> s instanceof Player)
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> disband((Player) s, a)),
                        new CommandAPICommand("invite")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(memberArg())
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> invite((Player) s, a)),
                        new CommandAPICommand("accept")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(bankArgRequired())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> accept((Player) s, a)),
                        new CommandAPICommand("deny")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(bankArgRequired())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> deny((Player) s, a)),
                        new CommandAPICommand("invites")
                                .withPermission(EconomyPerms.COMMAND_BANK_INVITE)
                                                .withRequirement(s -> s instanceof Player)
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> invites((Player) s)),
                        new CommandAPICommand("deposit")
                                .withPermission(EconomyPerms.COMMAND_BANK)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                                .withOptionalArguments(currencyArg(), bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> bankDeposit((Player) s, a)),
                        new CommandAPICommand("withdraw")
                                .withPermission(EconomyPerms.COMMAND_BANK)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                                .withOptionalArguments(currencyArg(), bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> bankWithdraw((Player) s, a)),
                        new CommandAPICommand("depositall")
                                .withPermission(EconomyPerms.COMMAND_BANK_DEPOSIT_ALL)
                                                .withRequirement(s -> s instanceof Player)
                                                .withOptionalArguments(currencyArg(), bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> depositAll((Player) s, a)),
                        new CommandAPICommand("withdrawall")
                                .withPermission(EconomyPerms.COMMAND_BANK_WITHDRAW_ALL)
                                                .withRequirement(s -> s instanceof Player)
                                                .withOptionalArguments(currencyArg(), bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> withdrawAll((Player) s, a)),
                        new CommandAPICommand("settings")
                                .withPermission(EconomyPerms.COMMAND_BANK_SETTINGS)
                                                .withRequirement(s -> s instanceof Player)
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> settingsCmd((Player) s, a)),
                        new CommandAPICommand("menu")
                                .withPermission(EconomyPerms.COMMAND_BANK_MENU)
                                                .withRequirement(s -> s instanceof Player)
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> menu((Player) s, a)),
                        new CommandAPICommand("members")
                                .withPermission(EconomyPerms.COMMAND_BANK_MEMBERS)
                                                .withRequirement(s -> s instanceof Player)
                                                .withSubcommands(
                                                        new CommandAPICommand("add").withArguments(memberArg()).withOptionalArguments(bankArg()).executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> memberAdd((Player) s, a)),
                                                        new CommandAPICommand("remove").withArguments(memberArg()).withOptionalArguments(bankArg()).executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> memberRemove((Player) s, a)),
                                                        new CommandAPICommand("list").withOptionalArguments(bankArg()).executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> membersList((Player) s, a)),
                                                        new CommandAPICommand("removeall").withOptionalArguments(bankArg()).executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> membersRemoveAll((Player) s, a))
                                                )
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> membersList((Player) s, a)),
                        new CommandAPICommand("role")
                                .withPermission(EconomyPerms.COMMAND_BANK_ROLE)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(memberArg(), new StringArgument(ARG_ROLE).replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(roleIds())))
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> setRole((Player) s, a)),
                        new CommandAPICommand("roles")
                                .withPermission(EconomyPerms.COMMAND_BANK_ROLE)
                                                .withRequirement(s -> s instanceof Player)
                                                .executes((sender, args) -> {
                                                    sender.sendMessage("§6Bank roles: §f" + String.join(", ", roleIds()));
                                                    sender.sendMessage("§6Bank perms: §f" + Arrays.stream(BankPerm.values()).map(BankPerm::id).collect(Collectors.joining(", ")));
                                                    return 1;
                                                }),
                        new CommandAPICommand("limits")
                                .withPermission(EconomyPerms.COMMAND_BANK_LIMITS)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(new StringArgument(ARG_LIMIT_TYPE).replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings("withdraw", "deposit")))
                                                .withOptionalArguments(new DoubleArgument(ARG_VALUE, -1D), bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> limits((Player) s, a)),
                        new CommandAPICommand("perm")
                                .withPermission(EconomyPerms.COMMAND_BANK_PERM)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(memberArg(), new StringArgument(ARG_PERM).replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(
                                                        Arrays.stream(BankPerm.values()).map(BankPerm::id).toList())), new StringArgument(ARG_ENABLED).replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings("true", "false", "toggle")))
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> memberPerm((Player) s, a)),
                        new CommandAPICommand("requests")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                                .withRequirement(s -> s instanceof Player)
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> requests((Player) s, a)),
                        new CommandAPICommand("approve")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(new StringArgument("requestId"))
                                                .withOptionalArguments(bankArg())
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> approve((Player) s, a)),
                        new CommandAPICommand("denyrequest")
                                .withPermission(EconomyPerms.COMMAND_BANK_APPROVAL)
                                                .withRequirement(s -> s instanceof Player)
                                                .withArguments(new StringArgument("requestId"))
                                                .withOptionalArguments(new GreedyStringArgument(ARG_NOTE))
                                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> denyRequest((Player) s, a))
                ));

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        

        
    }

    private StringArgument bankArg() {
        return (StringArgument) new StringArgument(ARG_BANK).replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(info -> bankIds(module, info.sender() instanceof Player p ? p : null).toArray(String[]::new)));
    }

    private StringArgument bankArgRequired() {
        return (StringArgument) new StringArgument(ARG_BANK).replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(info -> bankIds(module, info.sender() instanceof Player p ? p : null).toArray(String[]::new)));
    }

    private StringArgument currencyArg() {
        return (StringArgument) new StringArgument(ARG_CURRENCY).replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(info -> currencyIds(module).toArray(String[]::new)));
    }

    private StringArgument memberArg() {
        return (StringArgument) new StringArgument(ARG_MEMBER).replaceSuggestions(dev.jorel.commandapi.arguments.ArgumentSuggestions.strings(info -> CommandArgumentConstants.onlinePlayerNames().toArray(String[]::new)));
    }

    private List<String> roleIds() {
        return Arrays.stream(BankAccount.Role.values()).map(r -> r.name().toLowerCase(Locale.ROOT)).toList();
    }

    private BankAccount getBank(Player player, CommandArguments args) {
        return resolveBankArg(module, player, (String) args.get(ARG_BANK));
    }

    private BankAccount getBankOrOpen(Player player, CommandArguments args) {
        return resolveBankArgOrOpen(module, player, (String) args.get(ARG_BANK));
    }

    private boolean canManage(Player player, BankAccount bank) {
        return player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN) || bank.isOwner(player.getUniqueId()) || bank.hasPerm(player.getUniqueId(), BankPerm.MANAGE_SETTINGS) || bank.hasPerm(player.getUniqueId(), BankPerm.MANAGE_MEMBERS);
    }

    private int info(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        module.sendPrefixed(EconomyLang.BANK_INFO, player, b -> b
                .with("%bank%", () -> bank.getName())
                .with("%bank_id%", bank::getId)
                .with("%bank_type%", () -> bank.getType().name().toLowerCase(Locale.ROOT))
                .with("%owner%", () -> service.nameOf(bank.getOwnerId()))
                .with("%members%", () -> String.valueOf(bank.getMembers().size()))
                .with("%frozen%", () -> String.valueOf(bank.isFrozen())));
        player.sendMessage("§7Approval threshold: §f" + formatLimit(bank.getApprovalThreshold()));
        player.sendMessage("§7Daily withdraw limit: §f" + formatLimit(bank.getDailyWithdrawLimit()));
        player.sendMessage("§7Daily deposit limit: §f" + formatLimit(bank.getDailyDepositLimit()));
        player.sendMessage("§7Pending requests: §f" + bank.getPendingWithdrawalRequests().size());
        for (Currency c : module.dataManager().getCurrencies().values()) {
            if (!c.isUsable()) continue;
            player.sendMessage(" §e" + c.getName() + ": §a" + c.format(bank.getBalance(c.getId())));
        }
        return 1;
    }

    private int balance(Player player, CommandArguments args) {
        BankAccount bank = resolveBankArg(module, player, resolveBankArgDisambiguated(player, args));
        if (bank == null) return 0;
        Currency currency = resolveCurrencyArg(player, args);
        if (currency == null) return 0;
        module.sendPrefixed(EconomyLang.BANK_BALANCE, player, b -> b
                .with("%bank%", () -> bank.getName())
                .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.BALANCE, () -> currency.format(bank.getBalance(currency.getId())))
                .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.CURRENCY_NAME, currency::getName));
        return 1;
    }

    private int list(Player player) {
        List<BankAccount> banks = module.banksOf(player.getUniqueId());
        module.sendPrefixed(EconomyLang.BANK_LIST_HEADER, player, b -> b.with("%count%", () -> String.valueOf(banks.size())));
        if (banks.isEmpty()) {
            player.sendMessage("§7No banks.");
            return 1;
        }
        String selected = service.getAccount(player.getUniqueId()).getSelectedBankId();
        for (BankAccount bank : banks) {
            String sel = bank.getId().equalsIgnoreCase(selected) ? " §a(selected)" : "";
            BankAccount.Role role = bank.getMembers().get(player.getUniqueId());
            module.sendPrefixed(EconomyLang.BANK_LIST_ENTRY, player, b -> b
                    .with("%bank%", () -> bank.getName())
                    .with("%bank_id%", bank::getId)
                    .with("%bank_type%", () -> bank.getType().name().toLowerCase(Locale.ROOT))
                    .with("%role%", () -> role == null ? "member" : role.name().toLowerCase(Locale.ROOT))
                    .with("%selected%", () -> sel));
        }
        return 1;
    }

    private int select(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        module.selectBank(player, bank);
        module.sendPrefixed(EconomyLang.BANK_SELECTED, player, b -> b.with("%bank%", () -> bank.getName()));
        return 1;
    }

    private int create(Player player, CommandArguments args) {
        String name = (String) args.get(ARG_NAME);
        String typeRaw = (String) args.get(ARG_TYPE);
        BankAccount.Type type = BankAccount.Type.PERSONAL;
        if (typeRaw != null) {
            try { type = BankAccount.Type.valueOf(typeRaw.toUpperCase(Locale.ROOT)); }
            catch (Exception e) { player.sendMessage("§cUnknown bank type."); return 0; }
        }
        if (type == BankAccount.Type.GOVERNMENT && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            return 0;
        }
        BankAccount bank = module.createBank(player, name, type);
        if (bank == null) {
            module.sendPrefixed(EconomyLang.ERROR_BANK_LIMIT, player);
            return 0;
        }
        module.sendPrefixed(EconomyLang.BANK_CREATED, player, b -> b.with("%bank%", () -> bank.getName()));
        return 1;
    }

    private int rename(Player player, CommandArguments args) {
        String raw = (String) args.get(ARG_NAME);
        String bankArg = null;
        String name = raw;
        // allow "New Name --bank id" not needed; simple: last token may be bank if matches? Keep simple: rename uses selected bank, name is greedy.
        BankAccount bank = module.primaryBank(player);
        if (bank == null) { player.sendMessage("§cNo bank selected."); return 0; }
        if (!canManage(player, bank)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
        bank.setName(name.trim());
        bank.addAudit(service.nameOf(player.getUniqueId()) + " renamed bank to " + bank.getName());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_RENAMED, player, b -> b.with("%bank%", () -> bank.getName()));
        return 1;
    }

    private int setType(Player player, CommandArguments args) {
        String typeRaw = (String) args.get(ARG_TYPE);
        BankAccount.Type type;
        try { type = BankAccount.Type.valueOf(typeRaw.toUpperCase(Locale.ROOT)); }
        catch (Exception e) { player.sendMessage("§cUnknown bank type."); return 0; }
        if (type == BankAccount.Type.GOVERNMENT && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0;
        }
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!canManage(player, bank)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
        bank.setType(type);
        bank.addAudit(service.nameOf(player.getUniqueId()) + " set type to " + type.name());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_TYPE_SET, player, b -> b.with("%bank%", () -> bank.getName()).with("%bank_type%", () -> type.name().toLowerCase(Locale.ROOT)));
        return 1;
    }

    private int approval(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!canManage(player, bank)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
        Object amtObj = args.get(ARG_AMOUNT);
        double value;
        if (amtObj instanceof Double d) value = d;
        else value = bank.getApprovalThreshold() < 0D ? 0D : -1D;
        bank.setApprovalThreshold(value);
        bank.addAudit(service.nameOf(player.getUniqueId()) + " set approval threshold to " + value);
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_APPROVAL_SET, player, b -> b.with("%bank%", () -> bank.getName()).with("%value%", () -> formatLimit(value)));
        return 1;
    }

    private int memberLimit(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!canManage(player, bank)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
        String memberName = (String) args.get(ARG_MEMBER);
        UUID targetId = resolvePlayerOrNotify(module, service, player, memberName);
        if (targetId == null) return 0;
        Object amtObj = args.get(ARG_AMOUNT);
        if (!(amtObj instanceof Double d)) {
            double cur = bank.getMemberDailyWithdrawLimit().getOrDefault(targetId, -1D);
            player.sendMessage("§6Member daily withdraw limit for §f" + service.nameOf(targetId) + "§6: §f" + formatLimit(cur));
            return 1;
        }
        bank.setMemberDailyWithdrawLimit(targetId, d);
        bank.addAudit(service.nameOf(player.getUniqueId()) + " set member limit for " + service.nameOf(targetId) + " to " + d);
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_MEMBER_LIMIT_SET, player, b -> b.with("%bank%", () -> bank.getName()).with("%target%", () -> service.nameOf(targetId)).with("%value%", () -> formatLimit(d)));
        return 1;
    }

    private int audit(Player player, CommandArguments args) {
        BankAccount bank = module.primaryBank(player);
        String raw = (String) args.get(ARG_FILTERS);
        Map<String, String> flags = parseFlags(raw);
        String bankArg = flag(flags, "bank");
        if (bankArg != null) bank = module.resolveBank(player, bankArg);
        if (bank == null) { player.sendMessage("§cNo bank selected."); return 0; }
        if (!bank.canViewAudit(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0;
        }
        int page = Math.max(1, parseIntFlag(flags, "page", 1));
        String memberFilter = flag(flags, "member");
        String roleFilter = flag(flags, "role");
        List<String> entries = new ArrayList<>(bank.getAuditLog());
        Collections.reverse(entries);
        if (memberFilter != null) {
            String mf = memberFilter.toLowerCase(Locale.ROOT);
            entries.removeIf(e -> !e.toLowerCase(Locale.ROOT).contains(mf));
        }
        if (roleFilter != null) {
            String rf = roleFilter.toLowerCase(Locale.ROOT);
            entries.removeIf(e -> !e.toLowerCase(Locale.ROOT).contains(rf));
        }
        int pageSize = 10;
        int max = Math.max(1, (entries.size() + pageSize - 1) / pageSize);
        page = Math.min(page, max);
        int from = (page - 1) * pageSize;
        int to = Math.min(entries.size(), from + pageSize);
        int fp = page, fm = max;
        BankAccount fBank = bank;
        module.sendPrefixed(EconomyLang.BANK_AUDIT_HEADER, player, b -> b.with("%bank%", () -> fBank.getName()).with("%page%", () -> String.valueOf(fp)).with("%max_page%", () -> String.valueOf(fm)));
        for (int i = from; i < to; i++) {
            String entry = entries.get(i);
            module.sendPrefixed(EconomyLang.BANK_AUDIT_ENTRY, player, b -> b.with("%entry%", () -> entry));
        }
        if (entries.isEmpty()) player.sendMessage("§7No audit entries.");
        return 1;
    }

    private int leave(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (bank.isOwner(player.getUniqueId())) { player.sendMessage("§cOwner cannot leave. Transfer ownership or disband."); return 0; }
        if (!bank.getMembers().containsKey(player.getUniqueId())) { player.sendMessage("§cYou are not a member of this bank."); return 0; }
        bank.removeMember(player.getUniqueId());
        bank.addAudit(service.nameOf(player.getUniqueId()) + " left the bank");
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_LEFT, player, b -> b.with("%bank%", () -> bank.getName()));
        return 1;
    }

    private int disband(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!bank.isOwner(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0;
        }
        double total = bank.getBalances().values().stream().mapToDouble(Double::doubleValue).sum();
        if (total > 0.0001D && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            player.sendMessage("§cBank must be empty before disbanding. Withdraw all funds first.");
            return 0;
        }
        String name = bank.getName();
        module.disbandBank(bank);
        module.sendPrefixed(EconomyLang.BANK_DISBANDED, player, b -> b.with("%bank%", () -> name));
        return 1;
    }

    private int invite(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!bank.canInvite(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0;
        }
        String memberName = (String) args.get(ARG_MEMBER);
        UUID targetId = resolvePlayerOrNotify(module, service, player, memberName);
        if (targetId == null) return 0;
        if (bank.getMembers().containsKey(targetId)) { player.sendMessage("§cThat player is already a member."); return 0; }
        long now = System.currentTimeMillis();
        bank.addInvite(new BankInvite(bank.getId(), player.getUniqueId(), targetId, now, now + 24L * 60 * 60 * 1000));
        bank.addAudit(service.nameOf(player.getUniqueId()) + " invited " + service.nameOf(targetId));
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_INVITE_SENT, player, b -> b.with("%target%", () -> service.nameOf(targetId)).with("%bank%", () -> bank.getName()));
        Player target = Bukkit.getPlayer(targetId);
        if (target != null) {
            module.sendPrefixed(EconomyLang.BANK_INVITE_RECEIVED, target, b -> b.with("%bank%", () -> bank.getName()).with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.PLAYER, player::getName));
        }
        return 1;
    }

    private int accept(Player player, CommandArguments args) {
        String bankArg = (String) args.get(ARG_BANK);
        BankAccount bank = module.findBank(bankArg);
        if (bank == null) { module.sendPrefixed(EconomyLang.ERROR_BANK_NOT_FOUND, player, b -> b.with(su.nightexpress.nightcore.util.Placeholders.GENERIC_INPUT, () -> bankArg)); return 0; }
        Optional<BankInvite> inv = bank.getInvite(player.getUniqueId());
        if (inv.isEmpty()) { player.sendMessage("§cNo pending invite for that bank."); return 0; }
        bank.removeInvite(player.getUniqueId());
        bank.setMember(player.getUniqueId(), BankAccount.Role.MEMBER);
        bank.addAudit(service.nameOf(player.getUniqueId()) + " accepted invite");
        module.dataManager().saveBank(bank);
        module.selectBank(player, bank);
        module.sendPrefixed(EconomyLang.BANK_INVITE_ACCEPTED, player, b -> b.with("%bank%", () -> bank.getName()));
        return 1;
    }

    private int deny(Player player, CommandArguments args) {
        String bankArg = (String) args.get(ARG_BANK);
        BankAccount bank = module.findBank(bankArg);
        if (bank == null) { module.sendPrefixed(EconomyLang.ERROR_BANK_NOT_FOUND, player, b -> b.with(su.nightexpress.nightcore.util.Placeholders.GENERIC_INPUT, () -> bankArg)); return 0; }
        Optional<BankInvite> inv = bank.getInvite(player.getUniqueId());
        if (inv.isEmpty()) { player.sendMessage("§cNo pending invite for that bank."); return 0; }
        bank.removeInvite(player.getUniqueId());
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.BANK_INVITE_DENIED, player, b -> b.with("%bank%", () -> bank.getName()));
        return 1;
    }

    private int invites(Player player) {
        List<BankInvite> all = new ArrayList<>();
        for (BankAccount bank : module.dataManager().getBanks().values()) {
            bank.pruneExpired();
            for (BankInvite inv : bank.getInvites()) if (inv.targetId().equals(player.getUniqueId())) all.add(inv);
        }
        module.sendPrefixed(EconomyLang.BANK_INVITES_HEADER, player, b -> b.with("%count%", () -> String.valueOf(all.size())));
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        for (BankInvite inv : all) {
            BankAccount bank = module.dataManager().getBanks().get(inv.bankId());
            String bankName = bank == null ? inv.bankId() : bank.getName();
            module.sendPrefixed(EconomyLang.BANK_INVITES_ENTRY, player, b -> b
                    .with("%bank%", () -> bankName)
                    .with("%inviter%", () -> service.nameOf(inv.inviterId()))
                    .with("%expires%", () -> fmt.format(new Date(inv.expiresAt()))));
        }
        if (all.isEmpty()) player.sendMessage("§7No pending invites.");
        return 1;
    }

    private int bankDeposit(Player player, CommandArguments args) {
        BankAccount bank = resolveBankArgOrOpen(module, player, resolveBankArgDisambiguated(player, args));
        if (bank == null) { player.sendMessage("§cNo bank available."); return 0; }
        Currency currency = resolveCurrencyArg(player, args);
        if (currency == null) return 0;
        double amount = (double) args.get(ARG_AMOUNT);
        EconomyService.OperationResult res = service.bankDeposit(player.getUniqueId(), bank, currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) { sendConfirm(module, player, currency, "BANK_DEPOSIT", res); return 1; }
        if (!res.success) { handleFail(module, service, player, currency, res, null); return 0; }
        player.sendMessage("§aDeposited " + currency.format(res.net) + " to bank " + bank.getName() + " (fee " + currency.format(res.fee) + ").");
        return 1;
    }

    private int bankWithdraw(Player player, CommandArguments args) {
        BankAccount bank = resolveBankArg(module, player, resolveBankArgDisambiguated(player, args));
        if (bank == null) { player.sendMessage("§cNo bank available."); return 0; }
        Currency currency = resolveCurrencyArg(player, args);
        if (currency == null) return 0;
        double amount = (double) args.get(ARG_AMOUNT);
        EconomyService.OperationResult res = service.bankWithdraw(player.getUniqueId(), bank, currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) { sendConfirm(module, player, currency, "BANK_WITHDRAW", res); return 1; }
        if (res.success && "APPROVAL_PENDING".equals(res.messageKey)) {
            module.sendPrefixed(EconomyLang.BANK_APPROVAL_PENDING, player, b -> b
                    .with("%request_id%", () -> res.requestId == null ? "?" : res.requestId)
                    .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.GROSS, () -> currency.format(res.gross))
                    .with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.CURRENCY_NAME, currency::getName)
                    .with("%bank%", () -> bank.getName()));
            return 1;
        }
        if (!res.success) { handleFail(module, service, player, currency, res, null); return 0; }
        player.sendMessage("§aWithdrew " + currency.format(res.net) + " from bank " + bank.getName() + " (fee " + currency.format(res.fee) + ").");
        return 1;
    }

    private int depositAll(Player player, CommandArguments args) {
        BankAccount bank = resolveBankArgOrOpen(module, player, resolveBankArgDisambiguated(player, args));
        if (bank == null) { player.sendMessage("§cNo bank available."); return 0; }
        Currency currency = resolveCurrencyArg(player, args);
        if (currency == null) return 0;
        double amount = service.getAccount(player.getUniqueId()).getBalance(currency.getId());
        if (amount <= 0D) { player.sendMessage("§cYou have no funds to deposit."); return 0; }
        EconomyService.OperationResult res = service.bankDeposit(player.getUniqueId(), bank, currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) { sendConfirm(module, player, currency, "BANK_DEPOSIT_ALL", res); return 1; }
        if (!res.success) { handleFail(module, service, player, currency, res, null); return 0; }
        module.sendPrefixed(EconomyLang.BANK_DEPOSIT_ALL, player, b -> b.with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.NET, () -> currency.format(res.net)).with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.CURRENCY_NAME, currency::getName).with("%bank%", () -> bank.getName()));
        return 1;
    }

    private int withdrawAll(Player player, CommandArguments args) {
        BankAccount bank = resolveBankArg(module, player, resolveBankArgDisambiguated(player, args));
        if (bank == null) { player.sendMessage("§cNo bank available."); return 0; }
        Currency currency = resolveCurrencyArg(player, args);
        if (currency == null) return 0;
        double amount = bank.getBalance(currency.getId());
        if (amount <= 0D) { player.sendMessage("§cBank has no funds to withdraw."); return 0; }
        EconomyService.OperationResult res = service.bankWithdraw(player.getUniqueId(), bank, currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) { sendConfirm(module, player, currency, "BANK_WITHDRAW_ALL", res); return 1; }
        if (res.success && "APPROVAL_PENDING".equals(res.messageKey)) {
            module.sendPrefixed(EconomyLang.BANK_APPROVAL_PENDING, player, b -> b.with("%request_id%", () -> res.requestId == null ? "?" : res.requestId).with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.GROSS, () -> currency.format(res.gross)).with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.CURRENCY_NAME, currency::getName).with("%bank%", () -> bank.getName()));
            return 1;
        }
        if (!res.success) { handleFail(module, service, player, currency, res, null); return 0; }
        module.sendPrefixed(EconomyLang.BANK_WITHDRAW_ALL, player, b -> b.with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.NET, () -> currency.format(res.net)).with(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders.CURRENCY_NAME, currency::getName).with("%bank%", () -> bank.getName()));
        return 1;
    }

    private int settingsCmd(Player player, CommandArguments args) { return menu(player, args); }

    private int menu(Player player, CommandArguments args) {
        BankAccount bank = getBankOrOpen(player, args);
        if (bank == null) { player.sendMessage("§cNo bank available."); return 0; }
        module.openBank(player, bank);
        return 1;
    }

    private int memberAdd(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!bank.canInvite(player.getUniqueId()) && !canManage(player, bank)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
        String name = (String) args.get(ARG_MEMBER);
        UUID targetId = resolvePlayerOrNotify(module, service, player, name);
        if (targetId == null) return 0;
        if (bank.getMembers().containsKey(targetId)) { player.sendMessage("§cThat player is already a bank member."); return 0; }
        bank.setMember(targetId, BankAccount.Role.MEMBER);
        bank.addAudit(service.nameOf(player.getUniqueId()) + " added " + service.nameOf(targetId));
        module.dataManager().saveBank(bank);
        player.sendMessage("§aAdded §f" + service.nameOf(targetId) + " §ato bank §f" + bank.getName() + "§a.");
        return 1;
    }

    private int memberRemove(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!canManage(player, bank)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
        String name = (String) args.get(ARG_MEMBER);
        UUID targetId = resolvePlayerOrNotify(module, service, player, name);
        if (targetId == null) return 0;
        if (!bank.getMembers().containsKey(targetId)) { player.sendMessage("§cThat player is not a bank member."); return 0; }
        if (bank.getOwnerId().equals(targetId)) { player.sendMessage("§cYou cannot remove the bank owner."); return 0; }
        bank.removeMember(targetId);
        bank.addAudit(service.nameOf(player.getUniqueId()) + " removed " + service.nameOf(targetId));
        module.dataManager().saveBank(bank);
        player.sendMessage("§aRemoved §f" + service.nameOf(targetId) + " §afrom bank §f" + bank.getName() + "§a.");
        return 1;
    }

    private int membersList(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) { player.sendMessage("§cNo bank available."); return 0; }
        player.sendMessage("§6§l" + bank.getName() + " §7members:");
        if (bank.getMembers().isEmpty()) { player.sendMessage("§7No members."); return 1; }
        bank.getMembers().forEach((uuid, role) -> {
            String perms = bank.getPerms(uuid).stream().map(BankPerm::id).collect(Collectors.joining(","));
            player.sendMessage(" §e" + service.nameOf(uuid) + " §8- §f" + role.name().toLowerCase(Locale.ROOT) + " §7[" + perms + "]");
        });
        return 1;
    }

    private int membersRemoveAll(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!canManage(player, bank)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
        List<UUID> toRemove = bank.getMembers().keySet().stream().filter(uuid -> !bank.getOwnerId().equals(uuid)).toList();
        if (toRemove.isEmpty()) { player.sendMessage("§7No members to remove."); return 1; }
        toRemove.forEach(bank::removeMember);
        bank.addAudit(service.nameOf(player.getUniqueId()) + " removed all members (" + toRemove.size() + ")");
        module.dataManager().saveBank(bank);
        player.sendMessage("§aRemoved §f" + toRemove.size() + " §amember(s) from bank §f" + bank.getName() + "§a.");
        return 1;
    }

    private int setRole(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!canManage(player, bank) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
        String name = (String) args.get(ARG_MEMBER);
        UUID targetId = resolvePlayerOrNotify(module, service, player, name);
        if (targetId == null) return 0;
        String roleRaw = String.valueOf(args.get(ARG_ROLE)).toUpperCase(Locale.ROOT);
        final BankAccount.Role role;
        try { role = BankAccount.Role.valueOf(roleRaw); }
        catch (IllegalArgumentException ex) { player.sendMessage("§cUnknown role. Use: " + String.join(", ", roleIds())); return 0; }
        if (role == BankAccount.Role.OWNER && !bank.getOwnerId().equals(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) {
            module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0;
        }
        if (bank.getOwnerId().equals(targetId) && role != BankAccount.Role.OWNER) { player.sendMessage("§cBank owner role cannot be changed."); return 0; }
        bank.setMember(targetId, role);
        if (role == BankAccount.Role.OWNER) bank.setOwnerId(targetId);
        bank.addAudit(service.nameOf(player.getUniqueId()) + " set role of " + service.nameOf(targetId) + " to " + role.name());
        module.dataManager().saveBank(bank);
        player.sendMessage("§aSet §f" + service.nameOf(targetId) + " §arole to §f" + role.name().toLowerCase(Locale.ROOT) + " §ain bank §f" + bank.getName() + "§a.");
        return 1;
    }

    private int limits(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) { player.sendMessage("§cNo bank available."); return 0; }
        String type = String.valueOf(args.get(ARG_LIMIT_TYPE)).toLowerCase(Locale.ROOT);
        Object valueObj = args.get(ARG_VALUE);
        if (valueObj instanceof Double value) {
            if (!canManage(player, bank)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
            switch (type) {
                case "withdraw" -> { bank.setDailyWithdrawLimit(value); module.dataManager().saveBank(bank); player.sendMessage("§aSet bank daily withdraw limit to §f" + formatLimit(value) + "§a."); return 1; }
                case "deposit" -> { bank.setDailyDepositLimit(value); module.dataManager().saveBank(bank); player.sendMessage("§aSet bank daily deposit limit to §f" + formatLimit(value) + "§a."); return 1; }
                default -> { player.sendMessage("§cUse withdraw or deposit."); return 0; }
            }
        }
        switch (type) {
            case "withdraw" -> player.sendMessage("§6Bank daily withdraw limit: §f" + formatLimit(bank.getDailyWithdrawLimit()));
            case "deposit" -> player.sendMessage("§6Bank daily deposit limit: §f" + formatLimit(bank.getDailyDepositLimit()));
            default -> { player.sendMessage("§cUse withdraw or deposit."); return 0; }
        }
        return 1;
    }

    private int memberPerm(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        if (!canManage(player, bank) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
        String name = (String) args.get(ARG_MEMBER);
        UUID targetId = resolvePlayerOrNotify(module, service, player, name);
        if (targetId == null) return 0;
        BankPerm perm = BankPerm.fromInput((String) args.get(ARG_PERM));
        if (perm == null) { player.sendMessage("§cUnknown bank perm. Use: " + Arrays.stream(BankPerm.values()).map(BankPerm::id).collect(Collectors.joining(", "))); return 0; }
        String enabledRaw = String.valueOf(args.get(ARG_ENABLED)).toLowerCase(Locale.ROOT);
        boolean enabled = enabledRaw.equals("true") || enabledRaw.equals("on") || enabledRaw.equals("yes") || (enabledRaw.equals("toggle") && !bank.hasPerm(targetId, perm));
        if (!(enabledRaw.equals("true") || enabledRaw.equals("false") || enabledRaw.equals("on") || enabledRaw.equals("off") || enabledRaw.equals("yes") || enabledRaw.equals("no") || enabledRaw.equals("toggle"))) {
            player.sendMessage("§cUse true, false, or toggle."); return 0;
        }
        if (enabledRaw.equals("false") || enabledRaw.equals("off") || enabledRaw.equals("no")) enabled = false;
        bank.setPerm(targetId, perm, enabled);
        bank.addAudit(service.nameOf(player.getUniqueId()) + " set perm " + perm.id() + "=" + enabled + " for " + service.nameOf(targetId));
        module.dataManager().saveBank(bank);
        boolean en = enabled;
        module.sendPrefixed(EconomyLang.BANK_PERMISSION_SET, player, b -> b.with("%perm%", perm::id).with("%target%", () -> service.nameOf(targetId)).with("%bank%", () -> bank.getName()).with("%state%", () -> String.valueOf(en)));
        return 1;
    }

    private int requests(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) { player.sendMessage("§cNo bank available."); return 0; }
        if (!bank.canApprove(player.getUniqueId()) && !player.hasPermission(EconomyPerms.COMMAND_BANK_ADMIN)) { module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player); return 0; }
        List<BankWithdrawalRequest> pending = bank.getPendingWithdrawalRequests();
        player.sendMessage("§6Pending withdrawal requests for §f" + bank.getName() + "§6: §f" + pending.size());
        for (BankWithdrawalRequest r : pending) {
            Currency c = module.dataManager().getCurrency(r.currencyId());
            String amt = c == null ? String.valueOf(r.gross()) : c.format(r.gross());
            player.sendMessage(" §e" + r.id() + " §7" + service.nameOf(r.actorId()) + " §f" + amt + " §7" + r.currencyId());
        }
        if (pending.isEmpty()) player.sendMessage("§7No pending requests.");
        return 1;
    }

    private int approve(Player player, CommandArguments args) {
        BankAccount bank = getBank(player, args);
        if (bank == null) return 0;
        String id = (String) args.get("requestId");
        EconomyService.OperationResult res = service.approveBankWithdrawal(player.getUniqueId(), bank, id);
        if (!res.success) { handleFail(module, service, player, module.dataManager().getPrimaryCurrency(), res, null); return 0; }
        module.sendPrefixed(EconomyLang.BANK_APPROVAL_APPROVED, player, b -> b.with("%request_id%", () -> id).with("%bank%", () -> bank.getName()));
        return 1;
    }

    private int denyRequest(Player player, CommandArguments args) {
        // greedy note may include bank id at end? keep simple: denyrequest <id> [note...], uses selected bank
        BankAccount bank = module.primaryBank(player);
        if (bank == null) { player.sendMessage("§cNo bank selected."); return 0; }
        String id = (String) args.get("requestId");
        String note = (String) args.get(ARG_NOTE);
        EconomyService.OperationResult res = service.denyBankWithdrawal(player.getUniqueId(), bank, id, note);
        if (!res.success) { handleFail(module, service, player, module.dataManager().getPrimaryCurrency(), res, null); return 0; }
        module.sendPrefixed(EconomyLang.BANK_APPROVAL_DENIED, player, b -> b.with("%request_id%", () -> id).with("%bank%", () -> bank.getName()));
        return 1;
    }

    private Currency resolveCurrencyArg(Player player, CommandArguments args) {
        String curArg = (String) args.get(ARG_CURRENCY);
        String bankArg = (String) args.get(ARG_BANK);
        // disambiguate: if currency arg is actually a bank and bank arg is absent
        if (curArg != null && bankArg == null && module.dataManager().getCurrency(curArg) == null && module.findBank(curArg) != null) {
            // treat as bank, currency default
            return service.resolveCurrency(null);
        }
        return currencyOrDefault(module, service, player, curArg);
    }

    private String resolveBankArgDisambiguated(Player player, CommandArguments args) {
        String curArg = (String) args.get(ARG_CURRENCY);
        String bankArg = (String) args.get(ARG_BANK);
        if (bankArg != null) return bankArg;
        if (curArg != null && module.dataManager().getCurrency(curArg) == null && module.findBank(curArg) != null) return curArg;
        return null;
    }

    private String formatLimit(final double value) { return value < 0D ? "unlimited" : String.valueOf(value); }
}
