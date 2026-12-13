package su.nightexpress.sunlight.moduleImpl.economy.command;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.ItemCurrency;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
import su.nightexpress.sunlight.utils.Utils;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static su.nightexpress.nightcore.util.Placeholders.GENERIC_INPUT;
import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.*;

public class AdminCommandProvider extends CommandProvider<EconomyModule> {

    private final EconomyService service;

    public AdminCommandProvider(final EconomyModule module) {
        super(module, "economy_admin");
        this.service = module.service();
    }

    @Override
    public void setup() {
        register(new CommandAPICommand("economy")
                .withFullDescription(EconomyLang.COMMAND_ECO_DESC.text())
                .withPermission(EconomyPerms.COMMAND)
                .withAliases("eco")
                .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s, a) -> runIntegrity(s))
                .withSubcommands(buildAdminSubcommands().toArray(new CommandAPICommand[0])));
    }

    private int runIntegrity(final CommandSender sender) {
        if (!sender.hasPermission(EconomyPerms.COMMAND_ECO_INTEGRITY)) {
            su.nightexpress.nightcore.core.config.CoreLang.ERROR_NO_PERMISSION.message().send(sender);
            return 0;
        }
        for (final String line : service.integrityCheck()) {
            sender.sendMessage("§7- §f" + line);
        }
        return 1;
    }

    public List<CommandAPICommand> buildAdminSubcommands() {
        return List.of(
                new CommandAPICommand("give")
                        .withPermission(EconomyPerms.COMMAND_ECO_GIVE)
                        .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                        .withOptionalArguments(
                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                        .executes(this::giveCmd),
                new CommandAPICommand("take")
                        .withPermission(EconomyPerms.COMMAND_ECO_TAKE)
                        .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                        .withOptionalArguments(
                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                        .executes(this::takeCmd),
                new CommandAPICommand("set")
                        .withPermission(EconomyPerms.COMMAND_ECO_SET)
                        .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                new DoubleArgument(ARG_AMOUNT, 0D))
                        .withOptionalArguments(
                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                        .executes(this::setCmd),
                new CommandAPICommand("reset")
                        .withPermission(EconomyPerms.COMMAND_ECO_RESET)
                        .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                info -> CommandArgumentConstants.onlinePlayerNames()))
                        .withOptionalArguments(
                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                        .executes(this::resetCmd),
                new CommandAPICommand("freeze")
                        .withPermission(EconomyPerms.COMMAND_ECO_ACCOUNT)
                        .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                info -> CommandArgumentConstants.onlinePlayerNames()))
                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s, a) -> toggleFreeze(s, a,
                                true)),
                new CommandAPICommand("unfreeze")
                        .withPermission(EconomyPerms.COMMAND_ECO_ACCOUNT)
                        .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                info -> CommandArgumentConstants.onlinePlayerNames()))
                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s, a) -> toggleFreeze(s, a,
                                false)),
                new CommandAPICommand("reload")
                        .withPermission(EconomyPerms.COMMAND_ECO_ADMIN)
                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s, a) -> {
                            module.reloadEconomy();
                            s.sendMessage("§aEconomy module reloaded.");
                            return 1;
                        }),
                new CommandAPICommand("report")
                        .withPermission(EconomyPerms.COMMAND_ECO_REPORT)
                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s, a) -> {
                            final var report = service.moneySupplyReport();
                            module.sendPrefixed(EconomyLang.REPORT_HEADER, s, b -> b
                                    .with("%accounts%", () -> String.valueOf(report.get("accounts")))
                                    .with("%banks%", () -> String.valueOf(report.get("banks"))));
                            final Object cur = report.get("currencies");
                            if (cur instanceof final Map<?, ?> m) {
                                for (final var e : m.entrySet()) {
                                    s.sendMessage(" §e" + e.getKey() + ": §a" + e.getValue());
                                }
                            }
                            return 1;
                        }),
                new CommandAPICommand("export")
                        .withPermission(EconomyPerms.COMMAND_ECO_EXPORT)
                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s, a) -> {
                            try {
                                final String file = module.historyService().exportHistoryCsv(r -> true);
                                module.sendPrefixed(EconomyLang.EXPORT_DONE, s, b -> b.with("%file%", () -> file));
                                return 1;
                            } catch (final Exception e) {
                                s.sendMessage("§cExport failed: " + e.getMessage());
                                return 0;
                            }
                        }),
                new CommandAPICommand("integrity")
                        .withPermission(EconomyPerms.COMMAND_ECO_INTEGRITY)
                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s, a) -> {
                            for (final String line : service.integrityCheck()) {
                                s.sendMessage("§7- §f" + line);
                            }
                            return 1;
                        }),
                new CommandAPICommand("item")
                        .withPermission(EconomyPerms.COMMAND_ECO_ITEM)
                        .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                        .withOptionalArguments(
                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                        .executes(this::giveItem),
                new CommandAPICommand("currency")
                        .withPermission(EconomyPerms.COMMAND_ECO_CURRENCY)
                        .withSubcommands(
                                new CommandAPICommand("create")
                                        .withArguments(CommandArgumentConstants.string(ARG_ID,
                                                i -> List.of("gold", "gems", "tokens")))
                                        .withOptionalArguments(CommandArgumentConstants.string("name", i -> List.of()),
                                                CommandArgumentConstants.string("symbol", i -> List.of("$", "€", "G")))
                                        .executes(this::currencyCreate),
                                new CommandAPICommand("delete")
                                        .withArguments(CommandArgumentConstants.string(ARG_CURRENCY,
                                                info -> currencyIds(module)))
                                        .executes(this::currencyDelete),
                                new CommandAPICommand("edit")
                                        .withArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                        info -> currencyIds(module)),
                                                CommandArgumentConstants.string("field",
                                                        info -> List.of("name", "symbol", "format", "decimals", "decimal_places",
                                                                "enabled", "exchange", "pay_allowed", "bank_deposit_allowed",
                                                                "bank_withdraw_allowed", "item_withdraw_allowed", "primary",
                                                                "start", "min", "max", "rate", "spread",
                                                                "pay_fee_percent", "pay_fee_fixed", "pay_tax_percent",
                                                                "exchange_fee_percent", "deposit_fee_percent", "withdraw_fee_percent",
                                                                "min_pay", "max_pay", "min_exchange", "max_exchange",
                                                                "min_withdraw", "max_withdraw", "min_deposit", "max_deposit",
                                                                "transfer_permission", "receive_permission", "own_permission")),
                                                CommandArgumentConstants.string(ARG_VALUE,
                                                        info -> List.of("true", "false", "0", "1")))
                                        .executes(this::currencyEdit),
                                new CommandAPICommand("info")
                                        .withArguments(CommandArgumentConstants.string(ARG_CURRENCY,
                                                info -> currencyIds(module)))
                                        .executes(this::currencyInfo),
                                new CommandAPICommand("enable")
                                        .withArguments(CommandArgumentConstants.string(ARG_CURRENCY,
                                                info -> currencyIds(module)))
                                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s,
                                                a) -> setCurrencyEnabled(s, a, true)),
                                new CommandAPICommand("disable")
                                        .withArguments(CommandArgumentConstants.string(ARG_CURRENCY,
                                                info -> currencyIds(module)))
                                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s,
                                                a) -> setCurrencyEnabled(s, a, false)),
                                new CommandAPICommand("rate")
                                        .withArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                        info -> currencyIds(module)),
                                                new DoubleArgument(ARG_RATE, 0.000001D))
                                        .executes(this::currencyRate),
                                new CommandAPICommand("primary")
                                        .withArguments(CommandArgumentConstants.string(ARG_CURRENCY,
                                                info -> currencyIds(module)))
                                        .executes(this::currencyPrimary))
                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s, a) -> {
                            s.sendMessage("§6Currencies: §f" + String.join(", ", currencyIds(module)));
                            return 1;
                        }),
                new CommandAPICommand("banks")
                        .withPermission(EconomyPerms.COMMAND_ECO_BANK)
                        .withSubcommands(
                                new CommandAPICommand("info")
                                        .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                        .withOptionalArguments(CommandArgumentConstants.string(ARG_BANK,
                                                info -> new java.util.ArrayList<>(
                                                        module.dataManager().getBanks().keySet())))
                                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s,
                                                a) -> banksInfo(s, a)),
                                new CommandAPICommand("freeze")
                                        .withArguments(
                                                CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                        info -> CommandArgumentConstants.onlinePlayerNames()),
                                                CommandArgumentConstants.string(ARG_BANK,
                                                        info -> new java.util.ArrayList<>(
                                                                module.dataManager().getBanks().keySet())))
                                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s,
                                                a) -> banksFreeze(s, a, true)),
                                new CommandAPICommand("unfreeze")
                                        .withArguments(
                                                CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                        info -> CommandArgumentConstants.onlinePlayerNames()),
                                                CommandArgumentConstants.string(ARG_BANK,
                                                        info -> new java.util.ArrayList<>(
                                                                module.dataManager().getBanks().keySet())))
                                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s,
                                                a) -> banksFreeze(s, a, false)),
                                new CommandAPICommand("disband")
                                        .withArguments(
                                                CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                        info -> CommandArgumentConstants.onlinePlayerNames()),
                                                CommandArgumentConstants.string(ARG_BANK,
                                                        info -> new java.util.ArrayList<>(
                                                                module.dataManager().getBanks().keySet())))
                                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s,
                                                a) -> banksDisband(s, a)),
                                new CommandAPICommand("list")
                                        .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                        .executes((dev.jorel.commandapi.executors.ResultingCommandExecutor) (s,
                                                a) -> banksList(s, a)))
                        .executes((s, a) -> {
                            s.sendMessage("§cUsage: /eco banks <info|freeze|unfreeze|disband|list> ...");
                            return 0;
                        }),
                new CommandAPICommand("baltopbanks")
                        .withPermission(EconomyPerms.COMMAND_ECO_BALTOP_BANKS)
                        .withOptionalArguments(
                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                        .executes(this::baltopBanks));
    }

    private int giveCmd(final CommandSender sender, final CommandArguments args) {
        return adminModify(sender, args, 1);
    }

    private int takeCmd(final CommandSender sender, final CommandArguments args) {
        return adminModify(sender, args, -1);
    }

    private int setCmd(final CommandSender sender, final CommandArguments args) {
        return adminModify(sender, args, 0);
    }

    private int adminModify(final CommandSender sender, final CommandArguments args, final int mode) {
        final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
        final double amount = (double) args.get(ARG_AMOUNT);
        final String curId = (String) args.get(ARG_CURRENCY);
        final Currency currency = currencyOrDefault(module, service, sender, curId);
        if (currency == null)
            return 0;

        final UUID targetId = resolvePlayerOrNotify(module, service, sender, targetName);
        if (targetId == null)
            return 0;

        final UUID actor = sender instanceof final Player p ? p.getUniqueId() : new UUID(0, 0);
        final EconomyService.OperationResult res = switch (mode) {
            case 1 -> service.adminGive(actor, targetId, currency, amount, "admin give");
            case -1 -> service.adminTake(actor, targetId, currency, amount, "admin take");
            default -> service.adminSet(actor, targetId, currency, amount, "admin set");
        };
        if (!res.success) {
            handleFail(module, service, sender, currency, res, targetName);
            return 0;
        }

        final String tname = Utils.nameOf(targetId);
        if (mode == 1) {
            module.sendPrefixed(EconomyLang.ADMIN_GIVE, sender, b -> b
                    .with(EconomyPlaceholders.TARGET, () -> tname)
                    .with(EconomyPlaceholders.AMOUNT, () -> currency.format(amount))
                    .with(EconomyPlaceholders.CURRENCY_NAME, currency::name));
        } else if (mode == -1) {
            module.sendPrefixed(EconomyLang.ADMIN_TAKE, sender, b -> b
                    .with(EconomyPlaceholders.TARGET, () -> tname)
                    .with(EconomyPlaceholders.AMOUNT, () -> currency.format(amount))
                    .with(EconomyPlaceholders.CURRENCY_NAME, currency::name));
        } else {
            module.sendPrefixed(EconomyLang.ADMIN_SET, sender, b -> b
                    .with(EconomyPlaceholders.TARGET, () -> tname)
                    .with(EconomyPlaceholders.AMOUNT, () -> currency.format(amount))
                    .with(EconomyPlaceholders.CURRENCY_NAME, currency::name));
        }
        return 1;
    }

    private int toggleFreeze(final CommandSender sender, final CommandArguments args, final boolean freeze) {
        final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
        final UUID targetId = resolvePlayerOrNotify(module, service, sender, targetName);
        if (targetId == null)
            return 0;

        final EconomyAccount acc = service.getAccount(targetId);
        acc.setFrozen(freeze);
        module.sendPrefixed(freeze ? EconomyLang.ACCOUNT_FROZEN : EconomyLang.ACCOUNT_UNFROZEN, sender,
                b -> b.with(EconomyPlaceholders.TARGET, acc::ownerName));
        return 1;
    }

    private int giveItem(final CommandSender sender, final CommandArguments args) {
        final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
        final double amount = (double) args.get(ARG_AMOUNT);
        final Currency currency = currencyOrDefault(module, service, sender, (String) args.get(ARG_CURRENCY));
        if (currency == null) {
            return 0;
        }

        final UUID targetId = resolvePlayerOrNotify(module, service, sender, targetName);
        if (targetId == null) {
            return 0;
        }

        final Player target = Bukkit.getPlayer(targetId);
        if (target == null) {
            sender.sendMessage("§cTarget player must be online to receive item currency.");
            return 0;
        }
        target.getInventory().addItem(new ItemCurrency(currency, amount).toItem());
        sender.sendMessage("§aGave " + currency.format(amount) + " item currency to " + target.getName() + ".");
        return 1;
    }

    private int setCurrencyEnabled(final CommandSender sender, final CommandArguments args, final boolean enabled) {
        final Currency c = module.dataManager().getCurrency((String) args.get(ARG_CURRENCY));
        if (c == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
            return 0;
        }
        c.setEnabled(enabled);
        module.dataManager().saveCurrencies();
        sender.sendMessage("§aCurrency " + c.id() + " is now " + (enabled ? "enabled" : "disabled") + ".");
        return 1;
    }

    private int resetCmd(final CommandSender sender, final CommandArguments args) {
        final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
        final UUID targetId = resolvePlayerOrNotify(module, service, sender, targetName);
        if (targetId == null)
            return 0;
        final String curId = (String) args.get(ARG_CURRENCY);
        if (curId == null) {
            final EconomyAccount acc = service.getAccount(targetId);
            for (final Currency c : module.dataManager().getCurrencies().values()) {
                service.adminSet(sender instanceof final Player p ? p.getUniqueId() : new UUID(0, 0), targetId, c,
                        c.startBalance(), "admin reset");
            }
            sender.sendMessage("§aReset all balances for " + acc.ownerName() + ".");
            return 1;
        }
        final Currency currency = currencyOrDefault(module, service, sender, curId);
        if (currency == null)
            return 0;
        final EconomyService.OperationResult res = service.adminSet(
                sender instanceof final Player p ? p.getUniqueId() : new UUID(0, 0), targetId, currency,
                currency.startBalance(), "admin reset");
        if (!res.success) {
            handleFail(module, service, sender, currency, res, targetName);
            return 0;
        }
        module.sendPrefixed(EconomyLang.ECO_RESET, sender,
                b -> b.with(EconomyPlaceholders.TARGET, () -> Utils.nameOf(targetId))
                        .with(EconomyPlaceholders.CURRENCY_NAME, currency::name));
        return 1;
    }

    private int currencyCreate(final CommandSender sender, final CommandArguments args) {
        final String id = ((String) args.get(ARG_ID)).toLowerCase(Locale.ROOT);
        if (module.dataManager().getCurrencies().containsKey(id)) {
            sender.sendMessage("§cCurrency already exists.");
            return 0;
        }
        String name = (String) args.get("name");
        String symbol = (String) args.get("symbol");
        if (name == null || name.isBlank())
            name = id;
        if (symbol == null || symbol.isBlank())
            symbol = "$";
        final Currency c = new Currency(id, name, name, symbol, "%amount% %name%", false, false, true, true, true, 0D,
                0D, 1_000_000_000D);
        c.sanitize(module);
        module.dataManager().getCurrencies().put(id, c);
        module.dataManager().saveCurrencies();
        sender.sendMessage("§aCreated currency " + id + ".");
        return 1;
    }

    private int currencyRate(final CommandSender sender, final CommandArguments args) {
        final Currency c = module.dataManager().getCurrency((String) args.get(ARG_CURRENCY));
        if (c == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender,
                    b -> b.with(GENERIC_INPUT, () -> String.valueOf(args.get(ARG_CURRENCY))));
            return 0;
        }
        c.setExchangeRate((double) args.get(ARG_RATE));
        module.dataManager().saveCurrencies();
        sender.sendMessage("§aSet exchange rate of " + c.id() + " to " + c.exchangeRate() + ".");
        return 1;
    }

    private int currencyPrimary(final CommandSender sender, final CommandArguments args) {
        final Currency target = module.dataManager().getCurrency((String) args.get(ARG_CURRENCY));
        if (target == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
            return 0;
        }
        module.dataManager().getCurrencies().values().forEach(c -> c.setPrimary(c == target));
        module.dataManager().saveCurrencies();
        sender.sendMessage("§aPrimary currency set to " + target.id() + ".");
        return 1;
    }

    private int currencyDelete(final CommandSender sender, final CommandArguments args) {
        final Currency c = module.dataManager().getCurrency((String) args.get(ARG_CURRENCY));
        if (c == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
            return 0;
        }
        if (c.isPrimary()) {
            sender.sendMessage("§cCannot delete primary currency. Set another primary first.");
            return 0;
        }
        module.dataManager().deleteCurrency(c);
        module.sendPrefixed(EconomyLang.ECO_CURRENCY_DELETED, sender,
                b -> b.with(EconomyPlaceholders.CURRENCY_NAME, c::name));
        return 1;
    }

    private int currencyInfo(final CommandSender sender, final CommandArguments args) {
        final Currency c = module.dataManager().getCurrency((String) args.get(ARG_CURRENCY));
        if (c == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
            return 0;
        }
        module.sendPrefixed(EconomyLang.ECO_CURRENCY_INFO, sender, b -> b
                .with(EconomyPlaceholders.CURRENCY_NAME, c::name)
                .with("%currency_id%", c::id)
                .with("%enabled%", () -> String.valueOf(c.isEnabled()))
                .with("%primary%", () -> String.valueOf(c.isPrimary()))
                .with("%rate%", () -> String.valueOf(c.exchangeRate()))
                .with("%symbol%", c::symbol));
        return 1;
    }

    private int currencyEdit(final CommandSender sender, final CommandArguments args) {
        final Currency c = module.dataManager().getCurrency((String) args.get(ARG_CURRENCY));
        if (c == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
            return 0;
        }
        final String field = String.valueOf(args.get("field")).toLowerCase(Locale.ROOT);
        final String value = String.valueOf(args.get(ARG_VALUE));
        try {
            switch (field) {
                case "name" -> c.setName(value);
                case "symbol" -> c.setSymbol(value);
                case "format" -> c.setFormat(value);
                case "decimals" -> c.setDecimals(Boolean.parseBoolean(value));
                case "decimal_places", "precision" -> c.setDecimalPlaces(Integer.parseInt(value));
                case "enabled" -> c.setEnabled(Boolean.parseBoolean(value));
                case "exchange" -> c.setExchangeAllowed(Boolean.parseBoolean(value));
                case "pay_allowed" -> c.setPayAllowed(Boolean.parseBoolean(value));
                case "bank_deposit_allowed" -> c.setBankDepositAllowed(Boolean.parseBoolean(value));
                case "bank_withdraw_allowed" -> c.setBankWithdrawAllowed(Boolean.parseBoolean(value));
                case "item_withdraw_allowed" -> c.setItemWithdrawAllowed(Boolean.parseBoolean(value));
                case "primary" -> {
                    if (Boolean.parseBoolean(value)) {
                        module.dataManager().getCurrencies().values().forEach(x -> x.setPrimary(x == c));
                    }
                }
                case "start" -> c.setStartBalance(Double.parseDouble(value));
                case "min" -> c.setMinBalance(Double.parseDouble(value));
                case "max" -> c.setMaxBalance(Double.parseDouble(value));
                case "rate" -> c.setExchangeRate(Double.parseDouble(value));
                case "spread" -> c.setExchangeSpreadPercent(Double.parseDouble(value));
                case "pay_fee_percent" -> c.setPayFeePercent(Double.parseDouble(value));
                case "pay_fee_fixed" -> c.setPayFeeFixed(Double.parseDouble(value));
                case "pay_tax_percent" -> c.setPayTaxPercent(Double.parseDouble(value));
                case "exchange_fee_percent" -> c.setExchangeFeePercent(Double.parseDouble(value));
                case "deposit_fee_percent" -> c.setDepositFeePercent(Double.parseDouble(value));
                case "withdraw_fee_percent" -> c.setWithdrawFeePercent(Double.parseDouble(value));
                case "min_pay" -> c.setMinPayAmount(Double.parseDouble(value));
                case "max_pay" -> c.setMaxPayAmount(Double.parseDouble(value));
                case "min_exchange" -> c.setMinExchangeAmount(Double.parseDouble(value));
                case "max_exchange" -> c.setMaxExchangeAmount(Double.parseDouble(value));
                case "min_withdraw" -> c.setMinWithdrawAmount(Double.parseDouble(value));
                case "max_withdraw" -> c.setMaxWithdrawAmount(Double.parseDouble(value));
                case "min_deposit" -> c.setMinDepositAmount(Double.parseDouble(value));
                case "max_deposit" -> c.setMaxDepositAmount(Double.parseDouble(value));
                case "transfer_permission" -> c.setTransferPermission(value);
                case "receive_permission" -> c.setReceivePermission(value);
                case "own_permission" -> c.setOwnPermission(value);
                default -> {
                    sender.sendMessage("§cUnknown field.");
                    return 0;
                }
            }
            c.sanitize();
        } catch (final Exception e) {
            sender.sendMessage("§cInvalid value: " + e.getMessage());
            return 0;
        }
        module.dataManager().saveCurrencies();
        sender.sendMessage("§aUpdated currency " + c.id() + " field " + field + ".");
        return 1;
    }

    private int banksInfo(final CommandSender sender, final CommandArguments args) {
        final String playerName = (String) args.get(CommandArgumentConstants.PLAYER);
        final UUID targetId = resolvePlayerOrNotify(module, service, sender, playerName);
        if (targetId == null)
            return 0;
        final String bankArg = (String) args.get(ARG_BANK);
        if (bankArg == null) {
            if (sender instanceof final Player p) {
                module.openBankList(p, targetId);
                return 1;
            }
            return banksList(sender, args);
        }
        final su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount bank = module.findBank(bankArg);
        if (bank == null) {
            sender.sendMessage("§cBank not found.");
            return 0;
        }
        sender.sendMessage("§6Bank: §f" + bank.name() + " §7(" + bank.id() + ") type=" + bank.type()
                + " owner=" + Utils.nameOf(bank.ownerId()) + " frozen=" + bank.isFrozen());
        for (final Currency c : module.dataManager().getCurrencies().values()) {
            if (!c.isUsable())
                continue;
            sender.sendMessage(" §e" + c.name() + ": §a" + c.format(bank.getBalance(c.id())));
        }
        return 1;
    }

    private int banksFreeze(final CommandSender sender, final CommandArguments args, final boolean freeze) {
        final String bankArg = (String) args.get(ARG_BANK);
        final su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount bank = module.findBank(bankArg);
        if (bank == null) {
            sender.sendMessage("§cBank not found.");
            return 0;
        }
        bank.setFrozen(freeze);
        bank.addAudit((sender.getName()) + " set frozen=" + freeze);
        module.dataManager().saveBank(bank);
        module.sendPrefixed(EconomyLang.ECO_BANK_FROZEN, sender,
                b -> b.with("%bank%", () -> bank.name()).with("%state%", () -> String.valueOf(freeze)));
        return 1;
    }

    private int banksDisband(final CommandSender sender, final CommandArguments args) {
        final String bankArg = (String) args.get(ARG_BANK);
        final su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount bank = module.findBank(bankArg);
        if (bank == null) {
            sender.sendMessage("§cBank not found.");
            return 0;
        }
        final String name = bank.name();
        module.disbandBank(bank);
        module.sendPrefixed(EconomyLang.BANK_DISBANDED, sender, b -> b.with("%bank%", () -> name));
        return 1;
    }

    private int banksList(final CommandSender sender, final CommandArguments args) {
        final String playerName = (String) args.get(CommandArgumentConstants.PLAYER);
        final UUID targetId = resolvePlayerOrNotify(module, service, sender, playerName);
        if (targetId == null)
            return 0;
        final List<su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount> banks = module.banksOf(targetId);
        sender.sendMessage("§6Banks of §f" + Utils.nameOf(targetId) + "§6: §f" + banks.size());
        for (final su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount b : banks) {
            sender.sendMessage(" §e" + b.id() + " §7- §f" + b.name() + " §8("
                    + b.typeName() + ", frozen=" + b.isFrozen() + ")");
        }
        return 1;
    }

    private int baltopBanks(final CommandSender sender, final CommandArguments args) {
        final String curId = (String) args.get(ARG_CURRENCY);
        final Currency c = currencyOrDefault(module, service, sender, curId);
        if (c == null)
            return 0;
        final List<su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount> banks = new java.util.ArrayList<>(
                module.dataManager().getBanks().values());
        banks.sort(java.util.Comparator
                .comparingDouble(
                        (final su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount b) -> b
                                .getBalance(c.id()))
                .reversed());
        sender.sendMessage("§6§lTop Banks §7(" + c.name() + ")");
        int i = 1;
        for (final su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount b : banks) {
            if (i > 10)
                break;
            final double bal = b.getBalance(c.id());
            if (bal <= 0D)
                continue;
            sender.sendMessage("§e#" + i + " §f" + b.name() + " §8- §a" + c.format(bal) + " §7("
                    + b.typeName() + ")");
            i++;
        }
        if (i == 1)
            sender.sendMessage("§7No data.");
        return 1;
    }
}
