package su.nightexpress.sunlight.moduleImpl.economy.integration.vault;

import org.bukkit.Bukkit;
import org.bukkit.plugin.ServicePriority;

import net.milkbowl.vault.economy.Economy;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;

public final class EconomyVaultHook {

    private final EconomyModule module;
    private final SunLightPlugin plugin;

    private VaultEconomyProvider vaultProvider;
    private VaultUnlockedEconomyProvider vaultUnlockedProvider;

    public EconomyVaultHook(final EconomyModule module) {
        this.module = module;
        this.plugin = module.plugin();
    }

    public void hook() {
        this.hookVault();
        this.hookVaultUnlocked();
    }

    public void unhook() {
        this.unhookVault();
        this.unhookVaultUnlocked();
    }

    @SuppressWarnings("deprecation")
    private void hookVault() {
        try {
            Class.forName("net.milkbowl.vault.economy.Economy");
        } catch (final ClassNotFoundException ignored) {
            return;
        }

        try {
            vaultProvider = new VaultEconomyProvider(this.module);
            Bukkit.getServicesManager().register(Economy.class, vaultProvider, this.plugin, ServicePriority.Highest);
            this.plugin.info("[Economy] Hooked into Vault Economy API.");
        } catch (final Throwable throwable) {
            this.plugin.warn("[Economy] Failed to hook into Vault Economy API: " + throwable.getMessage());
        }
    }

    @SuppressWarnings("deprecation")
    private void unhookVault() {
        if (!(this.vaultProvider instanceof final Economy provider))
            return;
        try {
            Bukkit.getServicesManager().unregister(Economy.class, provider);
        } catch (final Throwable ignored) {
        }
        this.vaultProvider = null;
    }

    private void hookVaultUnlocked() {
        try {
            Class.forName("net.milkbowl.vault2.economy.Economy");
        } catch (final ClassNotFoundException ignored) {
            return;
        }

        try {
            vaultUnlockedProvider = new VaultUnlockedEconomyProvider(this.module);
            Bukkit.getServicesManager().register(net.milkbowl.vault2.economy.Economy.class,
                    vaultUnlockedProvider, this.plugin,
                    ServicePriority.Highest);
            this.plugin.info("[Economy] Hooked into VaultUnlocked Economy API.");
        } catch (final Throwable throwable) {
            this.plugin.warn("[Economy] Failed to hook into VaultUnlocked Economy API: " + throwable.getMessage());
        }
    }

    private void unhookVaultUnlocked() {
        if (!(this.vaultUnlockedProvider instanceof final net.milkbowl.vault2.economy.Economy provider))
            return;
        try {
            Bukkit.getServicesManager().unregister(net.milkbowl.vault2.economy.Economy.class, provider);
        } catch (final Throwable ignored) {
        }
        this.vaultUnlockedProvider = null;
    }
}
