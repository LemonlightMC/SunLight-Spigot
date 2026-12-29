package su.nightexpress.sunlight.api.provider.dto;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A snapshot of an in-progress warmup, as handed out by {@link su.nightexpress.sunlight.api.provider.WarmupsProvider}.
 * <p>
 * A record of JDK and API-declared types rather than the module's own warmup class, because the
 * API module must not depend on Core.
 *
 * @param playerId         the player the warmup belongs to
 * @param kind             what the player is counting down to
 * @param totalSeconds     the original warmup duration in seconds
 * @param remainingSeconds seconds left, rounded up, never negative
 * @param finishTime       epoch milliseconds at which the warmup completes
 */
public record WarmupView(@NotNull UUID playerId,
                         @NotNull WarmupKind kind,
                         int totalSeconds,
                         int remainingSeconds,
                         long finishTime) {
}
