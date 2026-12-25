package su.nightexpress.sunlight.moduleImpl.economy;

import java.math.BigDecimal;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.hook.placeholder.PlaceholderRegistry;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankMember;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class EconomyPlaceholders {

    public static void registerPlaceholders(final EconomyModule module, final PlaceholderRegistry registry) {
        registry.register("balance", (player, payload) -> {
            final Currency c = resolveCurrency(module, payload);
            return c == null ? "0" : c.format(balanceOf(module, player, c.id()));
        });
        registry.register("balance_raw", (player, payload) -> {
            final Currency c = resolveCurrency(module, payload);
            return c == null ? "0" : String.valueOf(balanceOf(module, player, c.id()));
        });

        registry.register("bank_balance", (player, payload) -> {
            final Currency c = resolveCurrency(module, payload);
            return c == null ? "0" : c.format(bankBalanceOf(module, player, c.id()));
        });
        registry.register("bank_balance_raw", (player, payload) -> {
            final Currency c = resolveCurrency(module, payload);
            return c == null ? "0" : String.valueOf(bankBalanceOf(module, player, c.id()));
        });

        registry.register("bank_name", (player, payload) -> {
            final BankAccount bank = primaryBank(module, player);
            return bank == null ? "" : bank.name();
        });
        registry.register("bank_id", (player, payload) -> {
            final BankAccount bank = primaryBank(module, player);
            return bank == null ? "" : bank.id().toString();
        });
        registry.register("bank_type", (player, payload) -> {
            final BankAccount bank = primaryBank(module, player);
            return bank == null ? "" : bank.type().displayName();
        });
        registry.register("bank_role", (player, payload) -> {
            final BankAccount bank = primaryBank(module, player);
            if (bank == null || player == null) {
                return "";
            }
            final BankMember member = bank.getMember(player.getUniqueId());
            if (member == null) {
                return "";
            }
            return member.roleName();
        });
        registry.register("bank_members_count", (player, payload) -> {
            final BankAccount bank = primaryBank(module, player);
            return bank == null ? "0" : String.valueOf(bank.memberCount());
        });

        registry.register("pay_enabled", (player, payload) -> String
                .valueOf(account(module, player).map(PlayerAccount::isPayEnabled).orElse(true)));
        registry.register("baltop_hidden", (player, payload) -> String
                .valueOf(account(module, player).map(PlayerAccount::isBaltopHidden).orElse(false)));
        registry.register("trusted_only", (player, payload) -> String
                .valueOf(account(module, player).map(PlayerAccount::isTrustedOnly).orElse(false)));
        registry.register("trusted_count",
                (player, payload) -> String.valueOf(account(module, player).map(a -> a.trustedCount()).orElse(0)));
        registry.register("account_frozen", (player, payload) -> String
                .valueOf(account(module, player).map(PlayerAccount::isFrozen).orElse(false)));

        registry.register("primary_currency_id", (player, payload) -> {
            final Currency c = module.dataManager().getPrimaryCurrency();
            return c == null ? "" : c.id();
        });
        registry.register("primary_currency_name", (player, payload) -> {
            final Currency c = module.dataManager().getPrimaryCurrency();
            return c == null ? "" : c.name();
        });
        registry.register("primary_currency_symbol", (player, payload) -> {
            final Currency c = module.dataManager().getPrimaryCurrency();
            return c == null ? "" : c.symbol();
        });

        registry.register("currency_count",
                (player, payload) -> String.valueOf(module.dataManager().getCurrencies().size()));

        registry.register("baltop_position", (player, payload) -> {
            final Currency c = resolveCurrency(module, payload);
            if (c == null || player == null)
                return "0";
            return String.valueOf(baltopPosition(module, c.id(), player.getUniqueId()));
        });
        registry.register("baltop_size", (player, payload) -> {
            final Currency c = resolveCurrency(module, payload);
            return c == null ? "0" : String.valueOf(module.service().getBaltop(c.id()).size());
        });

        for (final Currency currency : module.dataManager().getCurrencies().values()) {
            final String id = currency.id();
            registry.register("balance_" + id, (player, payload) -> currency.format(balanceOf(module, player, id)));
            registry.register("balance_raw_" + id, (player, payload) -> String.valueOf(balanceOf(module, player, id)));
            registry.register("bank_balance_" + id,
                    (player, payload) -> currency.format(bankBalanceOf(module, player, id)));
            registry.register("bank_balance_raw_" + id,
                    (player, payload) -> String.valueOf(bankBalanceOf(module, player, id)));
            registry.register("currency_" + id + "_name", (player, payload) -> currency.name());
            registry.register("currency_" + id + "_symbol", (player, payload) -> currency.symbol());
            registry.register("currency_" + id + "_id", (player, payload) -> currency.id());
            registry.register("baltop_position_" + id, (player, payload) -> {
                if (player == null)
                    return "0";
                return String.valueOf(baltopPosition(module, id, player.getUniqueId()));
            });
            registry.register("baltop_size_" + id,
                    (player, payload) -> String.valueOf(module.service().getBaltop(id).size()));
        }
    }

    private static Currency resolveCurrency(final EconomyModule module, final String payload) {
        if (payload == null || payload.isBlank()) {
            return module.dataManager().getPrimaryCurrency();
        }
        final Currency currency = module.dataManager().getCurrency(payload);
        return currency != null ? currency : module.dataManager().getPrimaryCurrency();
    }

    private static BigDecimal balanceOf(final EconomyModule module, final Player player, final String currencyId) {
        if (player == null) {
            return BigDecimal.ZERO;
        }
        return module.service().getAccount(player.getUniqueId()).getBalance(
                module.service().resolveCurrency(currencyId));
    }

    private static BigDecimal bankBalanceOf(final EconomyModule module, final Player player, final String currencyId) {
        if (player == null) {
            return BigDecimal.ZERO;
        }
        final BankAccount bank = module.bankService().primaryBank(player.getUniqueId());

        return bank == null ? BigDecimal.ZERO : bank.getBalance(module.service().resolveCurrency(currencyId));
    }

    private static BankAccount primaryBank(final EconomyModule module, final Player player) {
        if (player == null) {
            return null;
        }
        return module.bankService().primaryBank(player.getUniqueId());
    }

    private static Optional<PlayerAccount> account(final EconomyModule module, final Player player) {
        if (player == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(module.service().getAccount(player.getUniqueId()));
    }

    private static int baltopPosition(final EconomyModule module, final String currencyId, final UUID playerId) {
        final List<Map.Entry<UUID, BigDecimal>> baltop = module.service().getBaltop(currencyId);
        for (int i = 0; i < baltop.size(); i++) {
            if (baltop.get(i).getKey().equals(playerId))
                return i + 1;
        }
        return 0;
    }
}
