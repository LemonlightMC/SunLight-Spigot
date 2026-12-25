package su.nightexpress.sunlight.moduleImpl.economy.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import su.nightexpress.nightcore.manager.AbstractListener;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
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
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        final Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        final ItemStack itemStack = event.getItem();
        if (itemStack == null || !itemStack.hasItemMeta()) {
            return;
        }
        final ItemMeta meta = itemStack.getItemMeta();
        if (meta == null) {
            return;
        }
        final Currency currency = module.service()
                .resolveCurrency(
                        meta.getPersistentDataContainer().get(Currency.KEY_CURRENCY, PersistentDataType.STRING));
        if (currency == null) {
            return;
        }
        final Double amount = meta.getPersistentDataContainer().get(
                Currency.KEY_AMOUNT,
                PersistentDataType.DOUBLE);
        if (amount == null || amount <= 0D || !Double.isFinite(amount)) {
            return;
        }

        final Player player = event.getPlayer();
        final EconomyResult<?> result = module.service().externalDeposit(player.getUniqueId(), player.getName(),
                currency, amount, TransactionType.ITEM_REDEEM, "Redeem Item");
        if (result.isSuccess()) {
            if (player.isSneaking()) {
                player.getInventory().removeItem(itemStack);
            } else {
                itemStack.setAmount(itemStack.getAmount() - 1);
            }
            result.sendMessage(module, EconomyLang.ITEM_REDEEM, player, null);
        } else {
            result.sendMessage(module, player);
        }
        event.setCancelled(true);
    }

    @EventHandler
    public void onJoin(final PlayerJoinEvent event) {
        module.service().tryDailyReward(event.getPlayer());
    }
}
