package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Consumer;

import org.bukkit.command.CommandSender;

import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.util.placeholder.PlaceholderContext;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.utils.TimeUtil;

public record PayRequest(String id, UUID from, String fromName, UUID to,
        String toName, Currency currency, BigDecimal amount,
        long createdAt,
        long expiresAt) {

    public PayRequest(UUID from, String fromName, UUID to,
            String toName, Currency currency, BigDecimal amount,
            long createdAt,
            long expiresAt) {
        this(UUID.randomUUID().toString(), from, fromName, to, toName, currency, amount, createdAt,
                expiresAt);
    }

    public PayRequest(UUID from, String fromName, UUID to,
            String toName, Currency currency, BigDecimal amount,
            long expiresAtOffset) {
        final long createdAt = System.currentTimeMillis();
        this(UUID.randomUUID().toString(), from, fromName, to, toName, currency, amount,
                createdAt,
                expiresAtOffset > 0 ? createdAt + expiresAtOffset : -1);
    }

    public boolean isExpired() {
        return expiresAt > 0 && System.currentTimeMillis() > expiresAt;
    }

    public void sendMessage(final EconomyModule module, final MessageLocale messageKey, final CommandSender sender) {
        sendMessage(module, messageKey, sender, null);
    }

    public void sendMessage(final EconomyModule module, final MessageLocale messageKey, final CommandSender sender,
            final Consumer<PlaceholderContext.Builder> placeholders) {
        module.sendPrefixed(
                messageKey,
                sender, b -> {
                    b
                            .with(EconomyPlaceholders.GROSS, () -> currency.format(amount))
                            .with(EconomyPlaceholders.AMOUNT, () -> currency.format(amount))
                            .with(EconomyPlaceholders.CURRENCY_ID, currency::id)
                            .with(EconomyPlaceholders.CURRENCY_NAME, currency::name)
                            .with(EconomyPlaceholders.CURRENCY_SYMBOL, currency::symbol)
                            .with(EconomyPlaceholders.TARGET, sender::getName)
                            .with(EconomyPlaceholders.PLAYER, () -> fromName)
                            .with("%expires%", () -> TimeUtil.formatMillis(expiresAt))
                            .with(EconomyPlaceholders.REQUEST_ID, () -> id);
                    if (placeholders != null) {
                        placeholders.accept(b);
                    }
                });
    }
}
