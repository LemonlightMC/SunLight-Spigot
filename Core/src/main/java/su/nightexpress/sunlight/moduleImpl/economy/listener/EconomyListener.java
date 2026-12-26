package su.nightexpress.sunlight.moduleImpl.economy.listener;

import java.math.BigDecimal;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import su.nightexpress.nightcore.manager.AbstractListener;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

public class EconomyListener extends AbstractListener<SunLightPlugin> {

    private final EconomyModule module;

    public EconomyListener(final SunLightPlugin plugin, final EconomyModule module) {
        super(plugin);
        this.module = module;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRedeem(final PlayerInteractEvent event) {
        final Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        final ItemStack itemStack = event.getItem();
        if (itemStack == null || itemStack.getType().isAir() || !itemStack.hasItemMeta()) {
            return;
        }
        final ItemMeta meta = itemStack.getItemMeta();
        if (meta == null) {
            return;
        }
        final PersistentDataContainer pdc = meta.getPersistentDataContainer();
        final String currencyId = pdc.get(Currency.KEY_CURRENCY, PersistentDataType.STRING);
        if (currencyId == null || currencyId.isBlank()) {
            return;
        }
        final Currency currency = module.service().resolveCurrency(currencyId);
        if (currency == null) {
            return;
        }
        final BigDecimal amount = readAmount(pdc);
        if (amount == null || amount.signum() <= 0) {
            return;
        }

        final Player player = event.getPlayer();
        if (!player.hasPermission(EconomyPerms.COMMAND_ITEM_REDEEM)) {
            return;
        }
        final int count = player.isSneaking() ? itemStack.getAmount() : 1;
        final BigDecimal total = amount.multiply(BigDecimal.valueOf(count));

        final EconomyResult<?> result = module.service().externalDeposit(player.getUniqueId(), player.getName(),
                currency, total, TransactionType.ITEM_REDEEM, "Redeem Item");
        if (result.isSuccess()) {
            if (count >= itemStack.getAmount()) {
                player.getInventory().removeItem(itemStack);
            } else {
                itemStack.setAmount(itemStack.getAmount() - count);
            }
            result.sendMessage(module, EconomyLang.ITEM_REDEEM, player, null);
        } else {
            result.sendMessage(module, player);
        }
        event.setCancelled(true);
    }

    private static BigDecimal readAmount(final PersistentDataContainer pdc) {
        final String raw = pdc.get(Currency.KEY_AMOUNT, PersistentDataType.STRING);
        if (raw != null && !raw.isBlank()) {
            try {
                return new BigDecimal(raw.trim());
            }
            catch (NumberFormatException ignored) {
                return null;
            }
        }
        final Double legacy = pdc.get(Currency.KEY_AMOUNT, PersistentDataType.DOUBLE);
        if (legacy == null || !Double.isFinite(legacy)) {
            return null;
        }
        return BigDecimal.valueOf(legacy);
    }

    @EventHandler
    public void onJoin(final PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        // Preload off the main thread to avoid DB/cache-miss stalls, then run join logic on main thread.
        this.module.plugin().runTaskAsync(() -> {
            this.module.service().getAccount(player.getUniqueId());
            this.module.plugin().runTask(() -> {
                if (!player.isOnline()) {
                    return;
                }
                this.module.service().tryDailyReward(player);
                this.module.salaryService().payAccruedOnJoin(player);
            });
        });
    }
}
