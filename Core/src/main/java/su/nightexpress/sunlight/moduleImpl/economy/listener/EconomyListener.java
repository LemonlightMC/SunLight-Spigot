package su.nightexpress.sunlight.moduleImpl.economy.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import su.nightexpress.nightcore.manager.AbstractListener;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.ItemCurrency;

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
        final ItemStack stack = event.getItem();
        final ItemCurrency itemCurrency = ItemCurrency.fromItem(module, stack);
        if (itemCurrency == null) {
            return;
        }

        event.setCancelled(true);
        itemCurrency.redeem(module, event.getPlayer());
        stack.setAmount(stack.getAmount() - 1);
    }

    @EventHandler
    public void onJoin(final PlayerJoinEvent event) {
        module.service().tryDailyReward(event.getPlayer());
    }
}
