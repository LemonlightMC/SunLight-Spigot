package su.nightexpress.sunlight.moduleImpl.economy.command;

import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.arguments.IntegerArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static su.nightexpress.nightcore.util.Placeholders.GENERIC_INPUT;

public class EconomyCommandProvider extends CommandProvider<EconomyModule> {

        private static final String ARG_CURRENCY = "currency";
        private static final String ARG_AMOUNT = "amount";
        private static final String ARG_FROM = "from";
        private static final String ARG_TO = "to";
        private static final String ARG_PAGE = "page";
        private static final String ARG_BANK = "bank";
        private static final String ARG_ROLE = "role";
        private static final String ARG_NAME = "name";
        private static final String ARG_RATE = "rate";
        private static final String ARG_ID = "id";

        private final EconomyService service;

        public EconomyCommandProvider(final EconomyModule module) {
                super(module, "economy");
                this.service = module.service();
        }

        @Override
        public void setup() {
                this.registerRoot("economy", cmd -> cmd
                                .withFullDescription(EconomyLang.COMMAND_ECO_DESC.text())
                                .withPermission(EconomyPerms.COMMAND))
                                .aliases("eco");

                // user commands
                this.register("balance", cmd -> cmd
                                .withFullDescription(EconomyLang.COMMAND_BALANCE_DESC.text())
                                .withPermission(EconomyPerms.COMMAND_BALANCE)
                                .withOptionalArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()),
                                                CommandArgumentConstants.targetArgument(
                                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                .executes(this::balance))
                                .aliases("bal", "money");

                this.register("wallet", cmd -> cmd
                                .withFullDescription(EconomyLang.COMMAND_WALLET_DESC.text())
                                .withPermission(EconomyPerms.COMMAND_WALLET)
                                .withRequirement(s -> s instanceof Player)
                                .executes((sender, args) -> {
                                        module.openWallet((Player) sender);
                                        return 1;
                                }));

                this.register("pay", cmd -> cmd
                                .withFullDescription(EconomyLang.COMMAND_PAY_DESC.text())
                                .withPermission(EconomyPerms.COMMAND_PAY)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(
                                                CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes(this::pay));

                this.register("paytoggle", cmd -> cmd
                                .withPermission(EconomyPerms.COMMAND_PAY_TOGGLE)
                                .withRequirement(s -> s instanceof Player)
                                .executes((sender, args) -> {
                                        final Player p = (Player) sender;
                                        final EconomyAccount acc = service.getAccount(p.getUniqueId());
                                        acc.setPayEnabled(!acc.isPayEnabled());
                                        acc.markDirty();
                                        module.sendPrefixed(acc.isPayEnabled() ? EconomyLang.PAY_TOGGLE_ON
                                                        : EconomyLang.PAY_TOGGLE_OFF, p);
                                        return 1;
                                }));

                this.register("baltoptoggle", cmd -> cmd
                                .withPermission(EconomyPerms.COMMAND_BALTOP_TOGGLE)
                                .withRequirement(s -> s instanceof Player)
                                .executes((sender, args) -> {
                                        final Player p = (Player) sender;
                                        final EconomyAccount acc = service.getAccount(p.getUniqueId());
                                        acc.setBaltopHidden(!acc.isBaltopHidden());
                                        acc.markDirty();
                                        service.rebuildBaltop();
                                        module.sendPrefixed(acc.isBaltopHidden() ? EconomyLang.BALTOP_TOGGLE_ON
                                                        : EconomyLang.BALTOP_TOGGLE_OFF, p);
                                        return 1;
                                }));

                this.register("trust", cmd -> cmd
                                .withPermission(EconomyPerms.COMMAND_PAY_TOGGLE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                .executes((sender, args) -> {
                                        final Player p = (Player) sender;
                                        final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
                                        final var opt = service.resolvePlayerId(targetName);
                                        if (opt.isEmpty()) {
                                                module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, p,
                                                                b -> b.with(GENERIC_INPUT, () -> targetName));
                                                return 0;
                                        }
                                        final EconomyAccount acc = service.getAccount(p.getUniqueId());
                                        final UUID tid = opt.get();
                                        if (acc.isTrusted(tid))
                                                acc.removeTrusted(tid);
                                        else
                                                acc.addTrusted(tid);
                                        module.sendPrefixed(
                                                        acc.isTrusted(tid) ? EconomyLang.TRUSTED_ADDED
                                                                        : EconomyLang.TRUSTED_REMOVED,
                                                        p, b -> b.with(EconomyPlaceholders.TARGET,
                                                                        () -> service.nameOf(tid)));
                                        return 1;
                                }));

                this.register("trustedmode", cmd -> cmd
                                .withPermission(EconomyPerms.COMMAND_PAY_TOGGLE)
                                .withRequirement(s -> s instanceof Player)
                                .executes((sender, args) -> {
                                        final Player p = (Player) sender;
                                        final EconomyAccount acc = service.getAccount(p.getUniqueId());
                                        acc.setTrustedOnly(!acc.isTrustedOnly());
                                        module.sendPrefixed(EconomyLang.TRUSTED_MODE, p, b -> b.with("%state%",
                                                        () -> acc.isTrustedOnly() ? "ON" : "OFF"));
                                        return 1;
                                }));

                this.register("baltop", cmd -> cmd
                                .withFullDescription(EconomyLang.COMMAND_BALTOP_DESC.text())
                                .withPermission(EconomyPerms.COMMAND_BALTOP)
                                .withOptionalArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes(this::baltop))
                                .aliases("balancetop");

                this.register("exchange", cmd -> cmd
                                .withFullDescription(EconomyLang.COMMAND_EXCHANGE_DESC.text())
                                .withPermission(EconomyPerms.COMMAND_EXCHANGE)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(
                                                CommandArgumentConstants.string(ARG_FROM, info -> currencyIds()),
                                                CommandArgumentConstants.string(ARG_TO, info -> currencyIds()),
                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .executes(this::exchange));

                this.register("confirm", cmd -> cmd
                                .withRequirement(s -> s instanceof Player)
                                .executes((sender, args) -> {
                                        final boolean ok = service.getConfirmations()
                                                        .confirm(((Player) sender).getUniqueId());
                                        if (!ok)
                                                module.sendPrefixed(EconomyLang.ERROR_OPERATION_FAILED, sender);
                                        return ok ? 1 : 0;
                                }));

                this.register("history", cmd -> cmd
                                .withFullDescription(EconomyLang.COMMAND_HISTORY_DESC.text())
                                .withPermission(EconomyPerms.COMMAND_HISTORY)
                                .withOptionalArguments(
                                                new IntegerArgument(ARG_PAGE, 1),
                                                CommandArgumentConstants.targetArgument(
                                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                .executes(this::history))
                                .aliases("transactions");

                this.register("itemwithdraw", cmd -> cmd
                                .withPermission(EconomyPerms.COMMAND_ECO_ITEM_WITHDRAW)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes(this::itemWithdraw));

                // admin under eco
                this.register("give", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_GIVE)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes(this::giveCmd)).under("economy");

                this.register("take", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_TAKE)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes(this::takeCmd)).under("economy");

                this.register("set", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_SET)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                new DoubleArgument(ARG_AMOUNT, 0D))
                                .withOptionalArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes(this::setCmd)).under("economy");

                this.register("freeze", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_ACCOUNT)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> toggleFreeze(s, a,
                                                true)))
                                .under("economy");
                this.register("unfreeze", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_ACCOUNT)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s, a) -> toggleFreeze(s, a,
                                                false)))
                                .under("economy");

                this.register("reload", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_ADMIN)
                                .executes((s, a) -> {
                                        module.reloadEconomy();
                                        s.sendMessage("§aEconomy module reloaded.");
                                        return 1;
                                })).under("economy");

                this.register("report", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_REPORT)
                                .executes((s, a) -> {
                                        final var report = service.moneySupplyReport();
                                        module.sendPrefixed(
                                                        EconomyLang.REPORT_HEADER, s, b -> b
                                                                        .with("%accounts%",
                                                                                        () -> String.valueOf(report.get(
                                                                                                        "accounts")))
                                                                        .with("%banks%", () -> String
                                                                                        .valueOf(report.get("banks"))));
                                        final Object cur = report.get("currencies");
                                        if (cur instanceof final Map<?, ?> m) {
                                                for (final var e : m.entrySet())
                                                        s.sendMessage(" §e" + e.getKey() + ": §a" + e.getValue());
                                        }
                                        return 1;
                                })).under("economy");

                this.register("export", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_EXPORT)
                                .executes((s, a) -> {
                                        try {
                                                final String file = service.exportHistoryCsv(r -> true);
                                                module.sendPrefixed(EconomyLang.EXPORT_DONE, s,
                                                                b -> b.with("%file%", () -> file));
                                                return 1;
                                        } catch (final Exception e) {
                                                s.sendMessage("§cExport failed: " + e.getMessage());
                                                return 0;
                                        }
                                })).under("economy");

                this.register("integrity", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_INTEGRITY)
                                .executes((s, a) -> {
                                        for (final String line : service.integrityCheck())
                                                s.sendMessage("§7- §f" + line);
                                        return 1;
                                })).under("economy");

                // bank commands
                this.register("bank", cmd -> cmd.withPermission(EconomyPerms.COMMAND_BANK)
                                .withRequirement(s -> s instanceof Player)
                                .executes((s, a) -> {
                                        module.openBank((Player) s);
                                        return 1;
                                })).under("economy");

                this.register("deposit", cmd -> cmd.withPermission(EconomyPerms.COMMAND_BANK)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes(this::bankDeposit)).under("economy");

                this.register("withdraw", cmd -> cmd.withPermission(EconomyPerms.COMMAND_BANK)
                                .withRequirement(s -> s instanceof Player)
                                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes(this::bankWithdraw)).under("economy");

                // admin item give
                this.register("item", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_ITEM)
                                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                .withOptionalArguments(
                                                CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes(this::giveItem)).under("economy");

                // currency admin
                this.register("currency", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_CURRENCY)
                                .executes((s, a) -> {
                                        s.sendMessage("§6Currencies: §f" + String.join(", ", currencyIds()));
                                        return 1;
                                })).under("economy");

                this.register("currencycreate", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_CURRENCY)
                                .withArguments(CommandArgumentConstants.string(ARG_ID,
                                                i -> List.of("gold", "gems", "tokens")))
                                .executes((s, a) -> {
                                        final String id = ((String) a.get(ARG_ID)).toLowerCase(Locale.ROOT);
                                        if (module.dataManager().getCurrencies().containsKey(id)) {
                                                s.sendMessage("§cCurrency already exists.");
                                                return 0;
                                        }
                                        final Currency c = new Currency(id, id, id, "$", "%amount% %name%", false,
                                                        false,
                                                        true, true, true, 0D, 0D, 1_000_000_000D);
                                        module.dataManager().getCurrencies().put(id, c);
                                        module.dataManager().saveCurrencies();
                                        s.sendMessage("§aCreated currency " + id
                                                        + ". Configure it in currencies or via DB meta-backed fields.");
                                        return 1;
                                })).under("economy");

                this.register("currencyenable", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_CURRENCY)
                                .withArguments(CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                                a) -> setCurrencyEnabled(s, a, true)))
                                .under("economy");
                this.register("currencydisable", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_CURRENCY)
                                .withArguments(CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes((dev.jorel.commandapi.executors.CommandExecutor) (s,
                                                a) -> setCurrencyEnabled(s, a, false)))
                                .under("economy");

                this.register("currencyrate", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_CURRENCY)
                                .withArguments(CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()),
                                                new DoubleArgument(ARG_RATE, 0.000001D))
                                .executes((s, a) -> {
                                        final Currency c = module.dataManager()
                                                        .getCurrency((String) a.get(ARG_CURRENCY));
                                        if (c == null) {
                                                module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, s, b -> b.with(
                                                                GENERIC_INPUT,
                                                                () -> String.valueOf(a.get(ARG_CURRENCY))));
                                                return 0;
                                        }
                                        c.setExchangeRate((double) a.get(ARG_RATE));
                                        module.dataManager().saveCurrencies();
                                        s.sendMessage("§aSet exchange rate of " + c.getId() + " to "
                                                        + c.getExchangeRate() + ".");
                                        return 1;
                                })).under("economy");

                this.register("currencyprimary", cmd -> cmd.withPermission(EconomyPerms.COMMAND_ECO_CURRENCY)
                                .withArguments(CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds()))
                                .executes((s, a) -> {
                                        final Currency target = module.dataManager()
                                                        .getCurrency((String) a.get(ARG_CURRENCY));
                                        if (target == null) {
                                                module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, s);
                                                return 0;
                                        }
                                        module.dataManager().getCurrencies().values()
                                                        .forEach(c -> c.setPrimary(c == target));
                                        module.dataManager().saveCurrencies();
                                        s.sendMessage("§aPrimary currency set to " + target.getId() + ".");
                                        return 1;
                                })).under("economy");
        }

        private List<String> currencyIds() {
                return new ArrayList<>(module.dataManager().getCurrencies().keySet());
        }

        private Currency currencyOrDefault(final String id, final CommandSender sender) {
                final Currency c = service.resolveCurrency(id == null ? null : id);
                if (c == null) {
                        module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender,
                                        b -> b.with(GENERIC_INPUT, () -> id == null ? "default" : id));
                }
                return c;
        }

        private int balance(final CommandSender sender, final CommandArguments args) {
                final String curId = (String) args.get(ARG_CURRENCY);
                final Currency currency = currencyOrDefault(curId, sender);
                if (currency == null)
                        return 0;

                final var target = CommandArgumentConstants.target(args);
                final String targetName = target == null ? null : target.playerName();
                UUID targetId;
                if (targetName != null) {
                        if (!sender.hasPermission(EconomyPerms.COMMAND_BALANCE_OTHERS)) {
                                module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, sender);
                                return 0;
                        }
                        final var opt = service.resolvePlayerId(targetName);
                        if (opt.isEmpty()) {
                                module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                                b -> b.with(GENERIC_INPUT, () -> targetName));
                                return 0;
                        }
                        targetId = opt.get();
                } else {
                        if (!(sender instanceof final Player p)) {
                                module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
                                return 0;
                        }
                        targetId = p.getUniqueId();
                }
                final EconomyAccount acc = service.getAccount(targetId);
                final String formatted = currency.format(acc.getBalance(currency.getId()));
                if (sender instanceof final Player p && p.getUniqueId().equals(targetId)) {
                        module.sendPrefixed(EconomyLang.BALANCE_SELF, sender,
                                        b -> b.with(EconomyPlaceholders.BALANCE, () -> formatted).with(
                                                        EconomyPlaceholders.CURRENCY_NAME, () -> currency.getName()));
                } else {
                        module.sendPrefixed(EconomyLang.BALANCE_OTHER, sender,
                                        b -> b.with(EconomyPlaceholders.PLAYER, () -> acc.getOwnerName())
                                                        .with(EconomyPlaceholders.BALANCE, () -> formatted)
                                                        .with(EconomyPlaceholders.CURRENCY_NAME,
                                                                        () -> currency.getName()));
                }
                return 1;
        }

        private int pay(final CommandSender sender, final CommandArguments args) {
                final Player player = (Player) sender;
                final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
                final double amount = (double) args.get(ARG_AMOUNT);
                final String curId = (String) args.get(ARG_CURRENCY);
                final Currency currency = currencyOrDefault(curId, sender);
                if (currency == null)
                        return 0;
                final var opt = service.resolvePlayerId(targetName);
                if (opt.isEmpty()) {
                        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                        b -> b.with(GENERIC_INPUT, () -> targetName));
                        return 0;
                }
                final UUID target = opt.get();
                final boolean bypassLimits = player.hasPermission(EconomyPerms.BYPASS_LIMITS)
                                || player.hasPermission(EconomyPerms.BYPASS_COOLDOWN);
                final EconomyService.OperationResult res = service.pay(player.getUniqueId(), target, currency, amount,
                                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                player.hasPermission(EconomyPerms.BYPASS_FEE)
                                                || player.hasPermission(EconomyPerms.BYPASS_TAX));
                if (res.confirmation != null) {
                        module.openConfirmDialog(player, res.confirmation);
                        module.sendPrefixed(EconomyLang.ERROR_CONFIRM_REQUIRED, player, b -> b
                                        .with(EconomyPlaceholders.OPERATION, () -> "PAY")
                                        .with(EconomyPlaceholders.CURRENCY_NAME, () -> currency.getName())
                                        .with(EconomyPlaceholders.GROSS, () -> currency.format(res.gross))
                                        .with(EconomyPlaceholders.FEE, () -> currency.format(res.fee))
                                        .with(EconomyPlaceholders.TAX, () -> currency.format(res.tax))
                                        .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));
                        return 1;
                }
                if (!res.success) {
                        handleFail(player, currency, res, targetName);
                        return 0;
                }
                final String tname = service.nameOf(target);
                module.sendPrefixed(EconomyLang.PAY_SENT, player,
                                b -> b.with(EconomyPlaceholders.TARGET, () -> tname)
                                                .with(EconomyPlaceholders.CURRENCY_NAME, () -> currency.getName())
                                                .with(EconomyPlaceholders.GROSS, () -> currency.format(res.gross))
                                                .with(EconomyPlaceholders.FEE, () -> currency.format(res.fee))
                                                .with(EconomyPlaceholders.TAX, () -> currency.format(res.tax))
                                                .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));
                final Player tp = player.getServer().getPlayer(target);
                if (tp != null)
                        module.sendPrefixed(EconomyLang.PAY_RECEIVED, tp,
                                        b -> b.with(EconomyPlaceholders.PLAYER, () -> player.getName())
                                                        .with(EconomyPlaceholders.CURRENCY_NAME,
                                                                        () -> currency.getName())
                                                        .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));
                return 1;
        }

        private int baltop(final CommandSender sender, final CommandArguments args) {
                final String curId = (String) args.get(ARG_CURRENCY);
                final Currency currency = currencyOrDefault(curId, sender);
                if (currency == null)
                        return 0;
                final var list = service.getBaltop(currency.getId());
                sender.sendMessage("§6§lTop " + currency.getNamePlural() + " §7(baltop)");
                int i = 1;
                for (final var e : list) {
                        sender.sendMessage("§e#" + i + " §f" + service.nameOf(e.getKey()) + " §8- §a"
                                        + currency.format(e.getValue()));
                        i++;
                }
                if (list.isEmpty())
                        sender.sendMessage("§7No data available yet.");
                return 1;
        }

        private int exchange(final CommandSender sender, final CommandArguments args) {
                final Player player = (Player) sender;
                final Currency from = currencyOrDefault((String) args.get(ARG_FROM), sender);
                final Currency to = currencyOrDefault((String) args.get(ARG_TO), sender);
                if (from == null || to == null)
                        return 0;
                final double amount = (double) args.get(ARG_AMOUNT);
                final EconomyService.OperationResult res = service.exchange(player.getUniqueId(), from, to, amount,
                                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                player.hasPermission(EconomyPerms.BYPASS_FEE)
                                                || player.hasPermission(EconomyPerms.BYPASS_TAX));
                if (res.confirmation != null) {
                        module.openConfirmDialog(player, res.confirmation);
                        module.sendPrefixed(EconomyLang.ERROR_CONFIRM_REQUIRED, player,
                                        b -> b.with(EconomyPlaceholders.OPERATION, () -> "EXCHANGE")
                                                        .with(EconomyPlaceholders.CURRENCY_NAME, () -> from.getName())
                                                        .with(EconomyPlaceholders.GROSS, () -> from.format(res.gross))
                                                        .with(EconomyPlaceholders.FEE, () -> from.format(res.fee))
                                                        .with(EconomyPlaceholders.TAX, () -> from.format(res.tax))
                                                        .with(EconomyPlaceholders.NET, () -> to.format(res.net)));
                        return 1;
                }
                if (!res.success) {
                        handleFail(player, from, res, null);
                        return 0;
                }
                module.sendPrefixed(EconomyLang.EXCHANGE_DONE, player,
                                b -> b.with(EconomyPlaceholders.GROSS, () -> from.format(res.gross))
                                                .with(EconomyPlaceholders.CURRENCY_NAME, () -> from.getName())
                                                .with(EconomyPlaceholders.NET, () -> to.format(res.net))
                                                .with(EconomyPlaceholders.TARGET, () -> to.getName())
                                                .with(EconomyPlaceholders.FEE, () -> from.format(res.fee)));
                return 1;
        }

        private int history(final CommandSender sender, final CommandArguments args) {
                int page = 1;
                final Object pObj = args.get(ARG_PAGE);
                if (pObj instanceof final Integer i)
                        page = Math.max(1, i);
                final var target = CommandArgumentConstants.target(args);
                UUID targetId;
                if (target != null && target.playerName() != null) {
                        if (!sender.hasPermission(EconomyPerms.COMMAND_HISTORY_OTHERS)) {
                                module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, sender);
                                return 0;
                        }
                        final var opt = service.resolvePlayerId(target.playerName());
                        if (opt.isEmpty()) {
                                module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                                b -> b.with(GENERIC_INPUT, () -> target.playerName()));
                                return 0;
                        }
                        targetId = opt.get();
                } else {
                        if (!(sender instanceof final Player p)) {
                                module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
                                return 0;
                        }
                        targetId = p.getUniqueId();
                }
                module.openHistory(sender, targetId, page);
                return 1;
        }

        private int itemWithdraw(final CommandSender sender, final CommandArguments args) {
                final Player player = (Player) sender;
                final double amount = (double) args.get(ARG_AMOUNT);
                final String curId = (String) args.get(ARG_CURRENCY);
                final Currency currency = currencyOrDefault(curId, sender);
                if (currency == null)
                        return 0;
                final EconomyService.OperationResult res = service.withdrawToItem(player.getUniqueId(), currency,
                                amount,
                                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                player.hasPermission(EconomyPerms.BYPASS_FEE)
                                                || player.hasPermission(EconomyPerms.BYPASS_TAX));
                if (res.confirmation != null) {
                        module.openConfirmDialog(player, res.confirmation);
                        module.sendPrefixed(EconomyLang.ERROR_CONFIRM_REQUIRED, player, b -> b
                                        .with(EconomyPlaceholders.OPERATION, () -> "ITEM_WITHDRAW")
                                        .with(EconomyPlaceholders.CURRENCY_NAME, () -> currency.getName())
                                        .with(EconomyPlaceholders.GROSS, () -> currency.format(res.gross))
                                        .with(EconomyPlaceholders.FEE, () -> currency.format(res.fee))
                                        .with(EconomyPlaceholders.TAX, () -> currency.format(res.tax))
                                        .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));
                        return 1;
                }
                if (!res.success) {
                        handleFail(player, currency, res, null);
                        return 0;
                }
                player.sendMessage("§aWithdrew §f" + currency.format(res.net) + " §aas a currency item (fee "
                                + currency.format(res.fee) + ").");
                return 1;
        }

        private int giveItem(final CommandSender sender, final CommandArguments args) {
                final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
                final double amount = (double) args.get(ARG_AMOUNT);
                final String curId = (String) args.get(ARG_CURRENCY);
                final Currency currency = currencyOrDefault(curId, sender);
                if (currency == null)
                        return 0;
                final var opt = service.resolvePlayerId(targetName);
                if (opt.isEmpty()) {
                        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                        b -> b.with(GENERIC_INPUT, () -> targetName));
                        return 0;
                }
                final Player target = Bukkit.getPlayer(opt.get());
                if (target == null) {
                        sender.sendMessage("§cTarget player must be online to receive item currency.");
                        return 0;
                }
                target.getInventory().addItem(su.nightexpress.sunlight.moduleImpl.economy.impl.ItemCurrencyUtil
                                .create(module.plugin(), currency, amount));
                sender.sendMessage("§aGave " + currency.format(amount) + " item currency to " + target.getName() + ".");
                return 1;
        }

        private java.util.Optional<BankAccount> primaryBank(final Player player) {
                return Optional.ofNullable(module.primaryBank(player));
        }

        private int bankDeposit(final CommandSender sender, final CommandArguments args) {
                final Player player = (Player) sender;
                var bankOpt = primaryBank(player);
                if (bankOpt.isEmpty()) {
                        module.openBank(player);
                        bankOpt = primaryBank(player);
                }
                if (bankOpt.isEmpty()) {
                        player.sendMessage("§cNo bank available.");
                        return 0;
                }
                final Currency currency = currencyOrDefault((String) args.get(ARG_CURRENCY), sender);
                if (currency == null)
                        return 0;
                final double amount = (double) args.get(ARG_AMOUNT);
                final EconomyService.OperationResult res = service.bankDeposit(player.getUniqueId(), bankOpt.get(),
                                currency, amount,
                                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                player.hasPermission(EconomyPerms.BYPASS_FEE)
                                                || player.hasPermission(EconomyPerms.BYPASS_TAX));
                if (res.confirmation != null) {
                        module.openConfirmDialog(player, res.confirmation);
                        module.sendPrefixed(EconomyLang.ERROR_CONFIRM_REQUIRED, player, b -> b
                                        .with(EconomyPlaceholders.OPERATION, () -> "BANK_DEPOSIT")
                                        .with(EconomyPlaceholders.CURRENCY_NAME, () -> currency.getName())
                                        .with(EconomyPlaceholders.GROSS, () -> currency.format(res.gross))
                                        .with(EconomyPlaceholders.FEE, () -> currency.format(res.fee))
                                        .with(EconomyPlaceholders.TAX, () -> currency.format(res.tax))
                                        .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));
                        return 1;
                }
                if (!res.success) {
                        handleFail(player, currency, res, null);
                        return 0;
                }
                player.sendMessage("§aDeposited " + currency.format(res.net) + " to bank " + bankOpt.get().getName()
                                + " (fee " + currency.format(res.fee) + ").");
                return 1;
        }

        private int bankWithdraw(final CommandSender sender, final CommandArguments args) {
                final Player player = (Player) sender;
                final var bankOpt = primaryBank(player);
                if (bankOpt.isEmpty()) {
                        player.sendMessage("§cNo bank available.");
                        return 0;
                }
                final Currency currency = currencyOrDefault((String) args.get(ARG_CURRENCY), sender);
                if (currency == null)
                        return 0;
                final double amount = (double) args.get(ARG_AMOUNT);
                final EconomyService.OperationResult res = service.bankWithdraw(player.getUniqueId(), bankOpt.get(),
                                currency, amount,
                                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                                player.hasPermission(EconomyPerms.BYPASS_FEE)
                                                || player.hasPermission(EconomyPerms.BYPASS_TAX));
                if (res.confirmation != null) {
                        module.openConfirmDialog(player, res.confirmation);
                        module.sendPrefixed(EconomyLang.ERROR_CONFIRM_REQUIRED, player, b -> b
                                        .with(EconomyPlaceholders.OPERATION, () -> "BANK_WITHDRAW")
                                        .with(EconomyPlaceholders.CURRENCY_NAME, () -> currency.getName())
                                        .with(EconomyPlaceholders.GROSS, () -> currency.format(res.gross))
                                        .with(EconomyPlaceholders.FEE, () -> currency.format(res.fee))
                                        .with(EconomyPlaceholders.TAX, () -> currency.format(res.tax))
                                        .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));
                        return 1;
                }
                if (!res.success) {
                        handleFail(player, currency, res, null);
                        return 0;
                }
                player.sendMessage("§aWithdrew " + currency.format(res.net) + " from bank " + bankOpt.get().getName()
                                + " (fee " + currency.format(res.fee) + ").");
                return 1;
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
                final Currency currency = currencyOrDefault(curId, sender);
                if (currency == null)
                        return 0;
                final var opt = service.resolvePlayerId(targetName);
                if (opt.isEmpty()) {
                        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                        b -> b.with(GENERIC_INPUT, () -> targetName));
                        return 0;
                }
                final UUID actor = sender instanceof final Player p ? p.getUniqueId() : new UUID(0, 0);
                final EconomyService.OperationResult res = switch (mode) {
                        case 1 -> service.adminGive(actor, opt.get(), currency, amount, "admin give");
                        case -1 -> service.adminTake(actor, opt.get(), currency, amount, "admin take");
                        default -> service.adminSet(actor, opt.get(), currency, amount, "admin set");
                };
                if (!res.success) {
                        handleFailSender(sender, currency, res, targetName);
                        return 0;
                }
                final String tname = service.nameOf(opt.get());
                if (mode == 1)
                        module.sendPrefixed(EconomyLang.ADMIN_GIVE, sender,
                                        b -> b.with(EconomyPlaceholders.TARGET, () -> tname)
                                                        .with(EconomyPlaceholders.AMOUNT, () -> currency.format(amount))
                                                        .with(EconomyPlaceholders.CURRENCY_NAME,
                                                                        () -> currency.getName()));
                else if (mode == -1)
                        module.sendPrefixed(EconomyLang.ADMIN_TAKE, sender,
                                        b -> b.with(EconomyPlaceholders.TARGET, () -> tname)
                                                        .with(EconomyPlaceholders.AMOUNT, () -> currency.format(amount))
                                                        .with(EconomyPlaceholders.CURRENCY_NAME,
                                                                        () -> currency.getName()));
                else
                        module.sendPrefixed(EconomyLang.ADMIN_SET, sender,
                                        b -> b.with(EconomyPlaceholders.TARGET, () -> tname)
                                                        .with(EconomyPlaceholders.AMOUNT, () -> currency.format(amount))
                                                        .with(EconomyPlaceholders.CURRENCY_NAME,
                                                                        () -> currency.getName()));
                return 1;
        }

        private int toggleFreeze(final CommandSender sender, final CommandArguments args, final boolean freeze) {
                final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
                final var opt = service.resolvePlayerId(targetName);
                if (opt.isEmpty()) {
                        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                        b -> b.with(GENERIC_INPUT, () -> targetName));
                        return 0;
                }
                final EconomyAccount acc = service.getAccount(opt.get());
                acc.setFrozen(freeze);
                module.sendPrefixed(freeze ? EconomyLang.ACCOUNT_FROZEN : EconomyLang.ACCOUNT_UNFROZEN, sender,
                                b -> b.with(EconomyPlaceholders.TARGET, () -> acc.getOwnerName()));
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
                sender.sendMessage("§aCurrency " + c.getId() + " is now " + (enabled ? "enabled" : "disabled") + ".");
                return 1;
        }

        private void handleFail(final Player player, final Currency currency, final EconomyService.OperationResult res,
                        final String targetName) {
                final String key = res.messageKey == null ? "FAIL" : res.messageKey;
                switch (key) {
                        case "SELF" -> module.sendPrefixed(EconomyLang.ERROR_SELF_PAY, player);
                        case "FUNDS" -> module.sendPrefixed(EconomyLang.ERROR_INSUFFICIENT_FUNDS, player, b -> b
                                        .with(EconomyPlaceholders.AMOUNT, () -> currency.format(0))
                                        .with(EconomyPlaceholders.CURRENCY_NAME, () -> currency.getName())
                                        .with(EconomyPlaceholders.BALANCE,
                                                        () -> currency.format(service.getAccount(player.getUniqueId())
                                                                        .getBalance(currency.getId()))));
                        case "PAY_DISABLED" -> module.sendPrefixed(EconomyLang.ERROR_PAY_DISABLED, player,
                                        b -> b.with(EconomyPlaceholders.TARGET,
                                                        () -> targetName == null ? "target" : targetName));
                        case "AMOUNT" -> module.sendPrefixed(EconomyLang.ERROR_INVALID_AMOUNT, player,
                                        b -> b.with(GENERIC_INPUT, () -> "amount"));
                        case "LIMIT" -> module.sendPrefixed(EconomyLang.ERROR_LIMIT_EXCEEDED, player);
                        case "DAILY_LIMIT" -> module.sendPrefixed(EconomyLang.ERROR_DAILY_LIMIT, player);
                        case "COOLDOWN" -> module.sendPrefixed(EconomyLang.ERROR_COOLDOWN, player);
                        case "FROZEN", "TARGET_FROZEN" -> module.sendPrefixed(EconomyLang.ERROR_FROZEN, player);
                        case "NOT_TRUSTED" -> module.sendPrefixed(EconomyLang.ERROR_NOT_TRUSTED, player,
                                        b -> b.with(EconomyPlaceholders.TARGET,
                                                        () -> targetName == null ? "target" : targetName));
                        case "APPROVAL_REQUIRED" -> module.sendPrefixed(EconomyLang.ERROR_APPROVAL, player);
                        case "EXCHANGE_DISABLED" -> module.sendPrefixed(EconomyLang.ERROR_EXCHANGE_DISABLED, player);
                        case "OFFLINE" -> module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, player,
                                        b -> b.with(GENERIC_INPUT, () -> targetName == null ? "offline" : targetName));
                        case "NO_PERMISSION" -> module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
                        default -> module.sendPrefixed(EconomyLang.ERROR_OPERATION_FAILED, player);
                }
        }

        private void handleFailSender(final CommandSender sender, final Currency currency,
                        final EconomyService.OperationResult res,
                        final String targetName) {
                if (sender instanceof final Player p) {
                        handleFail(p, currency, res, targetName);
                        return;
                }
                sender.sendMessage("§cFailed: " + res.messageKey);
        }
}