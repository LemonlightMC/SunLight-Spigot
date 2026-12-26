package su.nightexpress.sunlight.moduleImpl.economy.command;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.ArgumentSuggestions;
import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.arguments.GreedyStringArgument;
import dev.jorel.commandapi.arguments.IntegerArgument;
import dev.jorel.commandapi.arguments.StringArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandArgumentConstants.Target;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm.Role;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
import su.nightexpress.sunlight.utils.Utils;

import static su.nightexpress.nightcore.util.Placeholders.GENERIC_INPUT;
import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.*;
import static su.nightexpress.sunlight.command.CommandArgumentConstants.playerArgument;

public class AdminBankCommands {

        private static final String ARG_REASON = "reason";

        public static List<CommandAPICommand> buildCommands(final EconomyModule module) {
                return List.of(
                                new CommandAPICommand("info")
                                                .withArguments(playerArgument())
                                                .withOptionalArguments(bankArg(module, true))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> banksInfo(
                                                                                module, player, args)),
                                new CommandAPICommand("balance")
                                                .withArguments(playerArgument(), bankArg(module, true))
                                                .withOptionalArguments(currencyArg(module))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> bankBalance(
                                                                                module, sender, args)),
                                new CommandAPICommand("list")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_MEMBERS)
                                                .withArguments(playerArgument())
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> banksList(
                                                                                module, player, args)),
                                new CommandAPICommand("listall")
                                                .withOptionalArguments(new IntegerArgument(ARG_PAGE, 1))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> listAll(
                                                                                module, sender, args)),
                                new CommandAPICommand("baltop")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BALTOP_BANKS)
                                                .withOptionalArguments(currencyArg(module))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> baltopBanks(
                                                                                module, player, args)),
                                new CommandAPICommand("create")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_CREATE)
                                                .withArguments(playerArgument(),
                                                                new StringArgument(ARG_NAME))
                                                .withOptionalArguments(new StringArgument(ARG_TYPE)
                                                                .replaceSuggestions(ArgumentSuggestions.strings(
                                                                                BankAccount.Type.displayNames())))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> createBank(
                                                                                module, sender, args)),
                                new CommandAPICommand("rename")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_RENAME)
                                                .withArguments(playerArgument(), bankArg(module, true),
                                                                new GreedyStringArgument(ARG_NAME))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> renameBank(
                                                                                module, sender, args)),
                                new CommandAPICommand("type")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_TYPE)
                                                .withArguments(playerArgument(), bankArg(module, true),
                                                                new StringArgument(ARG_TYPE).replaceSuggestions(
                                                                                ArgumentSuggestions.strings(
                                                                                                BankAccount.Type.displayNames())))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> setType(
                                                                                module, sender, args)),
                                new CommandAPICommand("owner")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_OWNER)
                                                .withArguments(playerArgument(), bankArg(module, true), memberArg())
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> setOwner(
                                                                                module, sender, args)),
                                new CommandAPICommand("freeze")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_FREEZE)
                                                .withArguments(playerArgument())
                                                .withOptionalArguments(bankArg(module, true))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> banksFreeze(
                                                                                module, player, args, true)),
                                new CommandAPICommand("unfreeze")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_FREEZE)
                                                .withArguments(playerArgument())
                                                .withOptionalArguments(bankArg(module, true))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> banksFreeze(
                                                                                module, player, args, false)),
                                new CommandAPICommand("disband")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_DISBAND)
                                                .withArguments(playerArgument())
                                                .withOptionalArguments(bankArg(module, true))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> banksDisband(
                                                                                module, player, args)),
                                new CommandAPICommand("delete")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_DELETE)
                                                .withArguments(playerArgument(), bankArg(module, true))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> deleteBank(
                                                                                module, sender, args)),
                                new CommandAPICommand("give")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_GIVE)
                                                .withArguments(playerArgument(), bankArg(module, true),
                                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                                .withOptionalArguments(currencyArg(module),
                                                                new GreedyStringArgument(ARG_REASON))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> giveBank(
                                                                                module, sender, args)),
                                new CommandAPICommand("take")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_TAKE)
                                                .withArguments(playerArgument(), bankArg(module, true),
                                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                                .withOptionalArguments(currencyArg(module),
                                                                new GreedyStringArgument(ARG_REASON))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> takeBank(
                                                                                module, sender, args)),
                                new CommandAPICommand("set")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_SET)
                                                .withArguments(playerArgument(), bankArg(module, true),
                                                                new DoubleArgument(ARG_AMOUNT, 0D))
                                                .withOptionalArguments(currencyArg(module),
                                                                new GreedyStringArgument(ARG_REASON))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> setBank(
                                                                                module, sender, args)),
                                new CommandAPICommand("members")
                                                .withArguments(playerArgument(), bankArg(module, true))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> members(
                                                                                module, sender, args)),
                                new CommandAPICommand("member")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_MEMBER)
                                                .withSubcommands(
                                                                new CommandAPICommand("add")
                                                                                .withArguments(playerArgument(), bankArg(module, true),
                                                                                                memberArg())
                                                                                .executes((final CommandSender sender,
                                                                                                final CommandArguments args) -> memberAdd(
                                                                                                                module,
                                                                                                                sender,
                                                                                                                args)),
                                                                new CommandAPICommand("remove")
                                                                                .withArguments(playerArgument(), bankArg(module, true),
                                                                                                memberArg())
                                                                                .executes((final CommandSender sender,
                                                                                                final CommandArguments args) -> memberRemove(
                                                                                                                module,
                                                                                                                sender,
                                                                                                                args))),
                                new CommandAPICommand("role")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_ROLE)
                                                .withArguments(playerArgument(), bankArg(module, true), memberArg(),
                                                                new StringArgument(ARG_ROLE)
                                                                                .replaceSuggestions(ArgumentSuggestions
                                                                                                .strings(Role.displayNames())))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> roleSet(
                                                                                module, sender, args)),
                                new CommandAPICommand("perm")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_PERM)
                                                .withArguments(playerArgument(), bankArg(module, true), memberArg(),
                                                                new StringArgument(ARG_PERM)
                                                                                .replaceSuggestions(ArgumentSuggestions
                                                                                                .strings(BankPerm
                                                                                                                .displayNames())),
                                                                new StringArgument(ARG_ENABLED)
                                                                                .replaceSuggestions(ArgumentSuggestions
                                                                                                .strings(
                                                                                                                "true",
                                                                                                                "false",
                                                                                                                "toggle")))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> permSet(
                                                                                module, sender, args)),
                                new CommandAPICommand("memberlimit")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_LIMITS)
                                                .withArguments(playerArgument(), bankArg(module, true), new IntegerArgument("limit", -1))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> memberLimit(
                                                                                module, sender, args)),
                                new CommandAPICommand("approval")
                                                .withArguments(playerArgument(), bankArg(module, true),
                                                                new DoubleArgument(ARG_AMOUNT, -1D))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> approval(
                                                                                module, sender, args)),
                                new CommandAPICommand("limits")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_LIMITS)
                                                .withArguments(playerArgument(), bankArg(module, true),
                                                                new StringArgument(ARG_LIMIT_TYPE)
                                                                                .replaceSuggestions(ArgumentSuggestions
                                                                                                .strings(
                                                                                                                "withdraw",
                                                                                                                "deposit")),
                                                                new DoubleArgument(ARG_VALUE, -1D))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> limits(
                                                                                module, sender, args)),
                                new CommandAPICommand("resetdaily")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_RESET_DAILY)
                                                .withArguments(playerArgument(), bankArg(module, true))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> resetDaily(
                                                                                module, sender, args)),
                                new CommandAPICommand("requests")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_REQUESTS)
                                                .withArguments(playerArgument(), bankArg(module, true))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> requests(
                                                                                module, sender, args)),
                                new CommandAPICommand("approve")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_APPROVE)
                                                .withArguments(playerArgument(), bankArg(module, true), new StringArgument("requestId"))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> approve(
                                                                                module, sender, args)),
                                new CommandAPICommand("deny")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_DENY)
                                                .withArguments(playerArgument(), bankArg(module, true), new StringArgument("requestId"))
                                                .withOptionalArguments(new GreedyStringArgument(ARG_NOTE))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> deny(
                                                                                module, sender, args)),
                                new CommandAPICommand("audit")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_AUDIT)
                                                .withArguments(bankArg(module, true))
                                                .withOptionalArguments(new GreedyStringArgument(ARG_FILTERS))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> audit(
                                                                                module, sender, args)),
                                new CommandAPICommand("auditclear")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK_AUDIT_CLEAR)
                                                .withArguments(bankArg(module, true))
                                                .executes((final CommandSender sender,
                                                                final CommandArguments args) -> auditClear(
                                                                                module, sender, args)));

        }

        private static UUID resolveAdminPlayerId(final EconomyModule module, final CommandSender sender,
                        final String name) {
                final UUID uuid = module.service().resolvePlayerId(name);
                if (uuid == null) {
                        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                        b -> b.with(GENERIC_INPUT, () -> name == null ? "?" : name));
                }
                return uuid;
        }

        private static String formatLimit(final BigDecimal value) {
                return value .signum() < 0 ? "unlimited" : String.valueOf(value);
        }

        private static int banksInfo(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        if (sender instanceof final Player p) {
                                module.openBankList(p, target.targetId());
                                return 1;
                        }
                        return banksList(module, sender, args);
                }

                return sendBankInfo(module, sender, bank);
        }

        private static int sendBankInfo(final EconomyModule module, final CommandSender sender,
                        final BankAccount bank) {
                module.sendPrefixed(EconomyLang.ADMIN_BANK_INFO, sender, b -> b
                                .with("%bank%", bank::name)
                                .with("%bank_id%", () -> String.valueOf(bank.id()))
                                .with("%bank_type%", () -> bank.type().displayName())
                                .with("%owner%", bank::ownerName)
                                .with("%frozen%", () -> String.valueOf(bank.isFrozen())));
                for (final Currency currency : module.dataManager().getCurrencies().values()) {
                        if (!currency.isUsable()) {
                                continue;
                        }
                        module.sendPrefixed(EconomyLang.BANK_VIEW_ENTRY, sender, b -> b
                                        .with("%currency%", currency::name)
                                        .with("%balance%", () -> currency.format(bank.getBalance(currency))));
                }
                return 1;
        }

        private static int bankBalance(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final Currency currency = resolveCurrency(module, sender, (String) args.get(ARG_CURRENCY));
                if (currency == null) {
                        return 0;
                }
                module.sendPrefixed(EconomyLang.ADMIN_BANK_BALANCE, sender, b -> b
                                .with("%bank%", bank::name)
                                .with("%currency%", currency::name)
                                .with("%balance%", () -> currency.format(bank.getBalance(currency))));
                return 1;
        }

        private static int createBank(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final String ownerName = (String) args.get(CommandArgumentConstants.PLAYER);
                final UUID ownerId = resolveAdminPlayerId(module, sender, ownerName);
                if (ownerId == null) {
                        return 0;
                }
                final BankAccount.Type type = BankAccount.Type.from((String) args.get(ARG_TYPE));
                if (args.get(ARG_TYPE) != null && type == null) {
                        module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_BANKTYPE, sender);
                        return 0;
                }
                final BankAccount.Type finalType = type == null ? BankAccount.Type.PERSONAL : type;
                final BankAccount bank = module.bankService().createBank((String) args.get(ARG_NAME), ownerId,
                                ownerName,
                                finalType);
                if (bank == null) {
                        module.sendPrefixed(EconomyLang.ERROR_BANK_LIMIT, sender);
                        return 0;
                }
                bank.addAudit(sender.getName() + " created bank for " + ownerName);
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_CREATED, sender, b -> b
                                .with("%bank%", bank::name)
                                .with("%bank_type%", () -> finalType.displayName())
                                .with("%owner%", () -> ownerName));
                return 1;
        }

        private static int renameBank(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final String name = (String) args.get(ARG_NAME);
                bank.setName(name);
                bank.addAudit(sender.getName() + " renamed bank to " + bank.name());
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_RENAMED, sender, b -> b.with("%bank%", bank::name));
                return 1;
        }

        private static int setType(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final BankAccount.Type type = BankAccount.Type.from((String) args.get(ARG_TYPE));
                if (type == null) {
                        module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_BANKTYPE, sender);
                        return 0;
                }
                bank.setType(type);
                bank.addAudit(sender.getName() + " set type to " + type.name());
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_TYPE_SET, sender, b -> b
                                .with("%bank%", bank::name)
                                .with("%bank_type%", type::displayName));
                return 1;
        }

        private static int setOwner(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final String targetName = (String) args.get(ARG_MEMBER);
                final UUID targetId = resolveAdminPlayerId(module, sender, targetName);
                if (targetId == null) {
                        return 0;
                }
                bank.setOwner(targetId);
                bank.addAudit(sender.getName() + " transferred ownership to " + targetName);
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_OWNER_SET, sender, b -> b
                                .with("%bank%", bank::name)
                                .with("%target%", () -> targetName));
                return 1;
        }

        private static int banksFreeze(final EconomyModule module,
                        final CommandSender sender, final CommandArguments args, final boolean freeze) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                bank.setFrozen(freeze);
                bank.addAudit((sender.getName()) + " set frozen=" + freeze);
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ECO_BANK_FROZEN, sender,
                                b -> b.with("%bank%", bank::name).with("%state%", () -> String.valueOf(freeze)));
                return 1;
        }

        private static int banksDisband(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                module.bankService().disbandBank(bank);
                module.sendPrefixed(EconomyLang.BANK_DISBANDED, sender, b -> b.with("%bank%", bank::name));
                return 1;
        }

        private static int deleteBank(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                module.bankService().disbandBank(bank);
                module.sendPrefixed(EconomyLang.BANK_DISBANDED, sender, b -> b.with("%bank%", bank::name));
                return 1;
        }

        private static int giveBank(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final Currency currency = resolveCurrency(module, sender, (String) args.get(ARG_CURRENCY));
                if (currency == null) {
                        return 0;
                }
                final BigDecimal amount = BigDecimal.valueOf((Double) args.get(ARG_AMOUNT));
                final String reason = (String) args.get(ARG_REASON);
                final var result = module.bankService().adminGive(bank, currency, amount, reason);
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                result.sendMessage(module, sender, b -> b.with("%bank%", bank::name).with("%target%", bank::name));
                return 1;
        }

        private static int takeBank(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final Currency currency = resolveCurrency(module, sender, (String) args.get(ARG_CURRENCY));
                if (currency == null) {
                        return 0;
                }
                final BigDecimal amount = BigDecimal.valueOf((Double) args.get(ARG_AMOUNT));
                final String reason = (String) args.get(ARG_REASON);
                final var result = module.bankService().adminTake(bank, currency, amount, reason);
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                result.sendMessage(module, sender, b -> b.with("%bank%", bank::name).with("%target%", bank::name));
                return 1;
        }

        private static int setBank(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final Currency currency = resolveCurrency(module, sender, (String) args.get(ARG_CURRENCY));
                if (currency == null) {
                        return 0;
                }
                final BigDecimal amount = BigDecimal.valueOf((Double) args.get(ARG_AMOUNT));
                final String reason = (String) args.get(ARG_REASON);
                final var result = module.bankService().adminSet(bank, currency, amount, reason);
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                result.sendMessage(module, sender, b -> b.with("%bank%", bank::name).with("%target%", bank::name));
                return 1;
        }

        private static int members(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                module.sendPrefixed(EconomyLang.ADMIN_BANK_MEMBERS_HEADER, sender, b -> b.with("%bank%", bank::name));
                if (bank.members().isEmpty()) {
                        module.sendPrefixed(EconomyLang.ADMIN_BANK_MEMBERS_EMPTY, sender);
                        return 1;
                }
                bank.members().forEach((uuid, member) -> {
                        final String perms = bank.getPerms(uuid).stream().map(BankPerm::id)
                                        .collect(Collectors.joining(","));
                        module.sendPrefixed(EconomyLang.ADMIN_BANK_MEMBER_ENTRY, sender, b -> b
                                        .with("%member%", () -> Utils.nameOf(uuid))
                                        .with("%role%", () -> member.role().displayName())
                                        .with("%perms%", () -> perms));
                });
                return 1;
        }

        private static int memberAdd(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final String name = (String) args.get(ARG_MEMBER);
                final UUID targetId = resolveAdminPlayerId(module, sender, name);
                if (targetId == null) {
                        return 0;
                }
                if (bank.members().containsKey(targetId)) {
                        module.sendPrefixed(EconomyLang.BANK_ALREADY_MEMBER, sender);
                        return 0;
                }
                bank.setMember(targetId, Role.MEMBER);
                bank.addAudit(sender.getName() + " added " + name);
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_MEMBER_ADDED, sender, b -> b
                                .with("%target%", () -> name)
                                .with("%bank%", bank::name));
                return 1;
        }

        private static int memberRemove(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final String name = (String) args.get(ARG_MEMBER);
                final UUID targetId = resolveAdminPlayerId(module, sender, name);
                if (targetId == null) {
                        return 0;
                }
                if (!bank.members().containsKey(targetId)) {
                        module.sendPrefixed(EconomyLang.BANK_TARGET_NOT_MEMBER, sender);
                        return 0;
                }
                if (bank.isOwner(targetId)) {
                        module.sendPrefixed(EconomyLang.BANK_CANT_REMOVE_OWNER, sender);
                        return 0;
                }
                bank.removeMember(targetId);
                bank.addAudit(sender.getName() + " removed " + name);
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_MEMBER_REMOVED, sender, b -> b
                                .with("%target%", () -> name)
                                .with("%bank%", bank::name));
                return 1;
        }

        private static int roleSet(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final String name = (String) args.get(ARG_MEMBER);
                final UUID targetId = resolveAdminPlayerId(module, sender, name);
                if (targetId == null) {
                        return 0;
                }
                final Role role = Role.from(String.valueOf(args.get(ARG_ROLE)));
                if (role == null) {
                        module.sendPrefixed(EconomyLang.BANK_ROLE_UNKNOWN, sender);
                        return 0;
                }
                bank.setMember(targetId, role);
                if (role == Role.OWNER) {
                        bank.setOwner(targetId);
                }
                bank.addAudit(sender.getName() + " set role of " + name + " to " + role.name());
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_ROLE_SET, sender, b -> b
                                .with("%target%", () -> name)
                                .with("%role%", () -> role.name().toLowerCase(Locale.ROOT))
                                .with("%bank%", bank::name));
                return 1;
        }

        private static int permSet(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final String name = (String) args.get(ARG_MEMBER);
                final UUID targetId = resolveAdminPlayerId(module, sender, name);
                if (targetId == null) {
                        return 0;
                }
                final BankPerm perm = BankPerm.fromInput((String) args.get(ARG_PERM));
                if (perm == null) {
                        module.sendPrefixed(EconomyLang.BANK_PERM_UNKNOWN, sender,
                                        b -> b.with("%perms%", () -> Arrays.stream(BankPerm.values()).map(BankPerm::id)
                                                        .collect(Collectors.joining(", "))));
                        return 0;
                }
                final String enabledRaw = String.valueOf(args.get(ARG_ENABLED)).toLowerCase(Locale.ROOT);
                final boolean enabled;
                if (enabledRaw.equals("false") || enabledRaw.equals("off") || enabledRaw.equals("no")) {
                        enabled = false;
                } else if (enabledRaw.equals("true") || enabledRaw.equals("on") || enabledRaw.equals("yes")) {
                        enabled = true;
                } else if (enabledRaw.equals("toggle")) {
                        enabled = !bank.hasPerm(targetId, perm);
                } else {
                        module.sendPrefixed(EconomyLang.BANK_PERM_INVALID_STATE, sender);
                        return 0;
                }
                bank.setPerm(targetId, perm, enabled);
                bank.addAudit(sender.getName() + " set perm " + perm.id() + "=" + enabled + " for " + name);
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_PERM_SET, sender, b -> b
                                .with("%perm%", perm::id)
                                .with("%target%", () -> name)
                                .with("%bank%", bank::name)
                                .with("%state%", () -> String.valueOf(enabled)));
                return 1;
        }

        private static int memberLimit(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final int limit = (int) args.get("limit");
                bank.setMemberLimit(limit);
                bank.addAudit(sender.getName() + " set member limit to " + limit);
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_MEMBER_LIMIT_SET, sender, b -> b
                                .with("%bank%", bank::name)
                                .with("%value%", () -> formatLimit(BigDecimal.valueOf(limit))));
                return 1;
        }

        private static int approval(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final BigDecimal value = BigDecimal.valueOf((Double) args.get(ARG_AMOUNT));
                bank.setApprovalThreshold(value);
                bank.addAudit(sender.getName() + " set approval threshold to " + value);
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_APPROVAL_SET, sender, b -> b
                                .with("%bank%", bank::name)
                                .with("%value%", () -> formatLimit(value)));
                return 1;
        }

        private static int limits(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final String type = String.valueOf(args.get(ARG_LIMIT_TYPE)).toLowerCase(Locale.ROOT);
                final BigDecimal value = BigDecimal.valueOf((Double) args.get(ARG_VALUE));
                switch (type) {
                        case "withdraw" -> bank.setDailyWithdrawLimit(value);
                        case "deposit" -> bank.setDailyDepositLimit(value);
                        default -> {
                                module.sendPrefixed(EconomyLang.BANK_LIMIT_TYPE_USAGE, sender);
                                return 0;
                        }
                }
                bank.addAudit(sender.getName() + " set " + type + " limit to " + value);
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_LIMIT_SET, sender, b -> b
                                .with("%bank%", bank::name)
                                .with("%type%", () -> type)
                                .with("%value%", () -> formatLimit(value)));
                return 1;
        }

        private static int resetDaily(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                bank.resetDailyTotals();
                bank.addAudit(sender.getName() + " reset daily totals");
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_DAILY_RESET, sender, b -> b.with("%bank%", bank::name));
                return 1;
        }

        private static int requests(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final List<BankWithdrawalRequest> pending = bank.pendingWithdrawalRequests();
                module.sendPrefixed(EconomyLang.ADMIN_BANK_REQUESTS_HEADER, sender, b -> b
                                .with("%bank%", bank::name)
                                .with("%count%", () -> String.valueOf(pending.size())));
                for (final BankWithdrawalRequest r : pending) {
                        module.sendPrefixed(EconomyLang.ADMIN_BANK_REQUESTS_ENTRY, sender, b -> b
                                        .with("%request_id%", r::id)
                                        .with("%account%", () -> r.account().name())
                                        .with("%amount%", () -> r.currency().format(r.gross()))
                                        .with("%currency%", () -> r.currency().name()));
                }
                if (pending.isEmpty()) {
                        module.sendPrefixed(EconomyLang.ADMIN_BANK_REQUESTS_EMPTY, sender);
                }
                return 1;
        }

        private static int approve(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final String id = (String) args.get("requestId");
                final UUID approverId = sender instanceof final Player player ? player.getUniqueId()
                                : EconomyService.TREASURY_BANK_ID;
                final var result = module.bankService().approveBankWithdrawal(approverId, sender.getName(), bank, id,
                                true);
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                module.sendPrefixed(EconomyLang.BANK_APPROVAL_APPROVED, sender,
                                b -> b.with("%request_id%", () -> id).with("%bank%", bank::name));
                return 1;
        }

        private static int deny(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final String id = (String) args.get("requestId");
                final UUID approverId = sender instanceof final Player player ? player.getUniqueId()
                                : EconomyService.TREASURY_BANK_ID;
                final var result = module.bankService().denyBankWithdrawal(approverId, sender.getName(), bank, id,
                                (String) args.get(ARG_NOTE), true);
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                module.sendPrefixed(EconomyLang.BANK_APPROVAL_DENIED, sender,
                                b -> b.with("%request_id%", () -> id).with("%bank%", bank::name));
                return 1;
        }

        private static int audit(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                final String raw = (String) args.get(ARG_FILTERS);
                final Map<String, String> flags = parseFlags(raw);
                int page = Math.max(1, parseIntFlag(flags, "page", 1));
                final String filter = flag(flags, "filter", "member", "q");
                final List<String> entries = new ArrayList<>(bank.auditLog());
                java.util.Collections.reverse(entries);
                if (filter != null && !filter.isBlank()) {
                        final String needle = filter.toLowerCase(Locale.ROOT);
                        entries.removeIf(e -> !e.toLowerCase(Locale.ROOT).contains(needle));
                }
                final int pageSize = 10;
                final int max = Math.max(1, (entries.size() + pageSize - 1) / pageSize);
                page = Math.min(page, max);
                final int from = (page - 1) * pageSize;
                final int to = Math.min(entries.size(), from + pageSize);
                final int fp = page;
                final int fm = max;
                module.sendPrefixed(EconomyLang.ADMIN_BANK_AUDIT_HEADER, sender, b -> b
                                .with("%bank%", bank::name)
                                .with("%page%", () -> String.valueOf(fp))
                                .with("%max_page%", () -> String.valueOf(fm)));
                for (int i = from; i < to; i++) {
                        final String entry = entries.get(i);
                        module.sendPrefixed(EconomyLang.ADMIN_BANK_AUDIT_ENTRY, sender,
                                        b -> b.with("%entry%", () -> entry));
                }
                if (entries.isEmpty()) {
                        module.sendPrefixed(EconomyLang.ADMIN_BANK_AUDIT_EMPTY, sender);
                }
                return 1;
        }

        private static int auditClear(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                bank.setAuditLog(List.of());
                bank.addAudit(sender.getName() + " cleared audit log");
                module.dataManager().saveBank(bank);
                module.sendPrefixed(EconomyLang.ADMIN_BANK_AUDIT_CLEARED, sender, b -> b.with("%bank%", bank::name));
                return 1;
        }

        private static int banksList(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final List<BankAccount> banks = module.bankService().banksOf(target.targetId());
                module.sendPrefixed(EconomyLang.BANK_LIST_TARGET_HEADER, sender, b -> b
                                .with("%player%", target::targetName)
                                .with("%count%", () -> String.valueOf(banks.size())));
                for (final BankAccount b : banks) {
                        module.sendPrefixed(EconomyLang.BANK_LIST_ADMIN_ENTRY, sender, m -> m
                                        .with("%bank_id%", () -> String.valueOf(b.id()))
                                        .with("%bank%", b::name)
                                        .with("%bank_type%", () -> b.type().displayName())
                                        .with("%frozen%", () -> String.valueOf(b.isFrozen())));
                }
                return 1;
        }

        private static int listAll(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final int requestedPage = args.get(ARG_PAGE) == null ? 1 : (int) args.get(ARG_PAGE);
                final List<BankAccount> banks = new ArrayList<>(module.dataManager().getBanks().values());
                banks.sort(Comparator.comparing(BankAccount::name, String.CASE_INSENSITIVE_ORDER));
                final int pageSize = 10;
                final int max = Math.max(1, (banks.size() + pageSize - 1) / pageSize);
                final int page = Math.min(Math.max(1, requestedPage), max);
                final int from = (page - 1) * pageSize;
                final int to = Math.min(banks.size(), from + pageSize);
                final int fp = page;
                final int fm = max;
                module.sendPrefixed(EconomyLang.ADMIN_BANK_LISTALL_HEADER, sender, b -> b
                                .with("%count%", () -> String.valueOf(banks.size()))
                                .with("%page%", () -> String.valueOf(fp))
                                .with("%max_page%", () -> String.valueOf(fm)));
                for (int i = from; i < to; i++) {
                        final BankAccount b = banks.get(i);
                        module.sendPrefixed(EconomyLang.ADMIN_BANK_LISTALL_ENTRY, sender, m -> m
                                        .with("%bank_id%", () -> String.valueOf(b.id()))
                                        .with("%bank%", b::name)
                                        .with("%owner%", b::ownerName)
                                        .with("%bank_type%", () -> b.type().displayName())
                                        .with("%frozen%", () -> String.valueOf(b.isFrozen())));
                }
                if (banks.isEmpty()) {
                        module.sendPrefixed(EconomyLang.ADMIN_BANK_LISTALL_EMPTY, sender);
                }
                return 1;
        }

        private static int baltopBanks(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Currency currency = resolveCurrency(module, sender, args);
                if (currency == null) {
                        return 0;
                }
                final List<BankAccount> banks = new ArrayList<>(module.dataManager().getBanks().values());
                banks.sort((a, b) -> b.getBalance(currency).compareTo(a.getBalance(currency)));
                module.sendPrefixed(EconomyLang.ADMIN_BANK_BALTOP_HEADER, sender,
                                b -> b.with("%currency%", currency::name));
                int i = 1;
                for (final BankAccount b : banks) {
                        if (i > 10) {
                                break;
                        }
                        final BigDecimal bal = b.getBalance(currency);
                        if (bal .signum() <= 0) {
                                continue;
                        }
                        final int rank = i;
                        module.sendPrefixed(EconomyLang.ADMIN_BANK_BALTOP_ENTRY, sender, m -> m
                                        .with("%rank%", () -> String.valueOf(rank))
                                        .with("%bank%", b::name)
                                        .with("%balance%", () -> currency.format(bal))
                                        .with("%bank_type%", () -> b.type().displayName()));
                        i++;
                }
                if (i == 1) {
                        module.sendPrefixed(EconomyLang.ADMIN_BANK_BALTOP_EMPTY, sender);
                }
                return 1;
        }
}
