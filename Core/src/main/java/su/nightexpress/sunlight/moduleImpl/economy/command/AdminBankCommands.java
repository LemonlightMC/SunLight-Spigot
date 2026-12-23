package su.nightexpress.sunlight.moduleImpl.economy.command;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandArgumentConstants.Target;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.*;

public class AdminBankCommands {

        public static List<CommandAPICommand> buildCommands(final EconomyModule module) {
                return List.of(
                                new CommandAPICommand("info")
                                                .withArguments(CommandArgumentConstants
                                                                .string(CommandArgumentConstants.PLAYER,
                                                                                info -> CommandArgumentConstants
                                                                                                .onlinePlayerNames()))
                                                .withOptionalArguments(bankArg(module))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> banksInfo(
                                                                                module, player, args)),
                                new CommandAPICommand("freeze")
                                                .withArguments(
                                                                CommandArgumentConstants
                                                                                .string(CommandArgumentConstants.PLAYER,
                                                                                                info -> CommandArgumentConstants
                                                                                                                .onlinePlayerNames()),
                                                                bankArg(module))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> banksFreeze(
                                                                                module, player, args, true)),
                                new CommandAPICommand("unfreeze")
                                                .withArguments(
                                                                CommandArgumentConstants
                                                                                .string(CommandArgumentConstants.PLAYER,
                                                                                                info -> CommandArgumentConstants
                                                                                                                .onlinePlayerNames()),
                                                                bankArg(module))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> banksFreeze(
                                                                                module, player, args, false)),
                                new CommandAPICommand("disband")
                                                .withArguments(
                                                                CommandArgumentConstants
                                                                                .string(CommandArgumentConstants.PLAYER,
                                                                                                info -> CommandArgumentConstants
                                                                                                                .onlinePlayerNames()),
                                                                bankArg(module))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> banksDisband(
                                                                                module, player, args)),
                                new CommandAPICommand("list")
                                                .withArguments(CommandArgumentConstants
                                                                .string(CommandArgumentConstants.PLAYER,
                                                                                info -> CommandArgumentConstants
                                                                                                .onlinePlayerNames()))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> banksList(
                                                                                module, player, args)),
                                new CommandAPICommand("baltop")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BALTOP_BANKS)
                                                .withOptionalArguments(currencyArg(module))
                                                .executes((final CommandSender player,
                                                                final CommandArguments args) -> baltopBanks(
                                                                                module, player, args)));

        }

        private static int banksInfo(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender, args, null);
                if (target == null) {
                        return 1;
                }
                final Object rawObj = args.get(ARG_BANK);
                if (rawObj == null || !(rawObj instanceof final String raw) || raw.isBlank()) {
                        if (sender instanceof final Player p) {
                                module.openBankList(p, target.targetId());
                                return 1;
                        }
                        return banksList(module, sender, args);
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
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

        private static int banksFreeze(final EconomyModule module,
                        final CommandSender sender, final CommandArguments args, final boolean freeze) {
                final Target target = CommandArgumentConstants.target(module, sender, args, null);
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
                                b -> b.with("%bank%", () -> bank.name()).with("%state%", () -> String.valueOf(freeze)));
                return 1;
        }

        private static int banksDisband(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender, args, null);
                if (target == null) {
                        return 1;
                }
                final BankAccount bank = resolveBank(module, sender, target.targetId(), args);
                if (bank == null) {
                        return 0;
                }
                module.bankService().disbandBank(bank);
                module.sendPrefixed(EconomyLang.BANK_DISBANDED, sender, b -> b.with("%bank%", () -> bank.name()));
                return 1;
        }

        private static int banksList(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender, args, null);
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

        private static int baltopBanks(final EconomyModule module, final CommandSender sender,
                        final CommandArguments args) {
                final Currency currency = resolveCurrency(module, sender, args);
                if (currency == null) {
                        return 0;
                }
                final List<BankAccount> banks = new ArrayList<>(module.dataManager().getBanks().values());
                banks.sort(Comparator.comparingDouble((final BankAccount b) -> b.getBalance(currency)).reversed());
                module.sendPrefixed(EconomyLang.ADMIN_BANK_BALTOP_HEADER, sender,
                                b -> b.with("%currency%", currency::name));
                int i = 1;
                for (final BankAccount b : banks) {
                        if (i > 10) {
                                break;
                        }
                        final double bal = b.getBalance(currency);
                        if (bal <= 0D) {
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
