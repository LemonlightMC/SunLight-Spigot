package su.nightexpress.sunlight.api.provider;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface GlowProvider {

    @Nullable
    String getGlowColor(@NotNull Player player);

    boolean isGlowEnabled(@NotNull Player player);
}
