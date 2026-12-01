package su.nightexpress.sunlight.api.economy;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface EconomyProvider {

    Collection<String> getCurrencyIds();
    Optional<String> getPrimaryCurrencyId();

    double getBalance(UUID playerId, String currencyId);
    boolean deposit(UUID playerId, String currencyId, double amount, String reason);
    boolean withdraw(UUID playerId, String currencyId, double amount, String reason);
    boolean transfer(UUID from, UUID to, String currencyId, double amount, String reason);
    String format(String currencyId, double amount);
}
