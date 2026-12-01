package su.nightexpress.sunlight.moduleImpl.economy.listener;

import org.bukkit.entity.Player;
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
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.ItemCurrencyUtil;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

public class EconomyListener extends AbstractListener<SunLightPlugin> {

    private final EconomyModule module;

    public EconomyListener(SunLightPlugin plugin, EconomyModule module) {
        super(plugin);
        this.module = module;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRedeem(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND)
            return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK)
            return;
        ItemStack item = event.getItem();
        if (item == null)
            return;
        String curId = ItemCurrencyUtil.readCurrency(plugin, item);
        if (curId == null)
            return;
        double amount = ItemCurrencyUtil.readAmount(plugin, item);
        if (amount <= 0D)
            return;
        Currency currency = module.service().resolveCurrency(curId);
        if (currency == null)
            return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        item.setAmount(item.getAmount() - 1);
        module.service().depositRaw(player.getUniqueId(), currency, amount, TransactionType.ITEM_REDEEM, "redeem item");
        player.sendMessage("§aRedeemed §f" + currency.format(amount) + " §ainto your balance.");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        module.service().tryDailyReward(event.getPlayer());
    }
}
