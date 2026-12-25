package su.nightexpress.sunlight.utils;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import su.nightexpress.nightcore.util.Reflex;

import java.util.concurrent.CompletableFuture;

public class Utils {
  private static final boolean isPapiPresent = Reflex.classExists("me.clip.placeholderapi.PlaceholderAPI");
  public static final long FULL_DAY_MS = 20L * 60L * 60L * 1000L;

  public static boolean isInstalled(String pluginName) {
    Plugin plugin = Bukkit.getPluginManager().getPlugin(pluginName);
    return plugin != null;
  }

  public static boolean isLoaded(String pluginName) {
    Plugin plugin = Bukkit.getPluginManager().getPlugin(pluginName);
    return plugin != null && plugin.isEnabled();
  }

  public static boolean hasPlaceholderAPI() {
    return isPapiPresent;
  }

  public static <T> CompletableFuture<T> loggable(CompletableFuture<T> future) {
    return future.whenComplete(Utils::printStacktrace);
  }

  public static <T> void printStacktrace(T object, Throwable throwable) {
    if (throwable != null) {
      throwable.printStackTrace();
    }
  }

  public static String prepareLowercase(String str) {
    if (str == null || str.isEmpty()) {
      return null;
    }
    str = str.trim().toLowerCase(Locale.ROOT);
    return str.isEmpty() ? null : str;
  }

  public static String lowercase(String str) {
    return str == null ? null : str.toLowerCase(Locale.ROOT);
  }

  public static List<String> lowercaseAll(List<String> list) {
    if (list == null) {
      return List.of();
    }
    return list.stream().map(Utils::lowercase).toList();
  }

  public static UUID resolveUUID(String value) {
    if (value == null || value.isEmpty()) {
      return null;
    }
    try {
      return UUID.fromString(value);
    } catch (Exception e) {
      return null;
    }
  }

  public static double round2(final double v) {
    if (!Double.isFinite(v))
      return 0D;
    return Math.round(v * 100D) / 100D;
  }

  public static java.math.BigDecimal round2(final java.math.BigDecimal value) {
    if (value == null) {
      return java.math.BigDecimal.ZERO;
    }
    return value.setScale(2, java.math.RoundingMode.HALF_UP);
  }

  public static <T extends Enum<T>> T enumValueOf(String str, Class<T> type) {
    try {
      return str == null ? null : Enum.valueOf(type, str.toUpperCase(Locale.ROOT));
    } catch (Exception exception) {
      return null;
    }
  }

  public static <T extends Enum<T>> Optional<T> enumOptionalValueOf(String str, Class<T> type) {
    try {
      return str == null ? Optional.empty() : Optional.of(Enum.valueOf(type, str.toUpperCase(Locale.ROOT)));
    } catch (Exception exception) {
      return Optional.empty();
    }
  }

  public static String enumToString(Class<? extends Enum<?>> type) {
    return Stream.of(type.getEnumConstants())
        .sorted(Comparator.comparingInt(Enum::ordinal)).map(Object::toString).reduce("", (prev, curr) -> {
          return prev.isEmpty() ? curr.toString() : prev + ", " + curr;
        });
  }

  public static List<String> getEnumNames(Class<? extends Enum<?>> type) {
    return Stream.of(type.getEnumConstants())
        .sorted(Comparator.comparingInt(Enum::ordinal))
        .map(Object::toString)
        .toList();
  }

  public static String[] getEnumNamesArray(Class<? extends Enum<?>> type) {
    return Stream.of(type.getEnumConstants())
        .sorted(Comparator.comparingInt(Enum::ordinal))
        .map(Object::toString)
        .toArray(String[]::new);
  }

  public static Player getPlayer(String name) {
    return Bukkit.getServer().getPlayerExact(name);
  }

  public static Player getPlayer(UUID uuid) {
    return Bukkit.getServer().getPlayer(uuid);
  }

  public static boolean isOnline(final UUID playerId) {
    return Bukkit.getPlayer(playerId) != null;
  }

  public static Set<Player> onlinePlayers() {
    return Set.copyOf(Bukkit.getServer().getOnlinePlayers());
  }

  public static String nameOf(final UUID id) {
    if (id == null)
      return "SYSTEM";
    if (id.getMostSignificantBits() == 0 && id.getLeastSignificantBits() == 0)
      return "SYSTEM";
    final OfflinePlayer off = Bukkit.getOfflinePlayer(id);
    return off != null && off.getName() != null ? off.getName() : id.toString().substring(0, 8);
  }

  public static String nameOfUUID(final String id) {
    if (id == null) {
      return null;
    }
    try {
      return nameOf(UUID.fromString(id));
    } catch (Exception e) {
      return null;
    }
  }

  public static void broadcastActionbar(
      final String msg) {
    for (final Player player : Bukkit.getOnlinePlayers()) {
      sendActionbar(player, msg);
    }
  }

  @SuppressWarnings("deprecation")
  public static void sendActionbar(
      final Player p,
      final String msg) {
    p.spigot().sendMessage(
        ChatMessageType.ACTION_BAR,
        TextComponent.fromLegacy(msg));
  }

}
