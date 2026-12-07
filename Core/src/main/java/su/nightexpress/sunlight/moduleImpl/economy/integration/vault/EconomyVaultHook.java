package su.nightexpress.sunlight.moduleImpl.economy.integration.vault;

import org.bukkit.Bukkit;
import org.bukkit.plugin.ServicePriority;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;

public final class EconomyVaultHook {

    private final EconomyModule module;
    private final SunLightPlugin plugin;

    private Object vaultProvider;
    private Object vaultUnlockedProvider;

    public EconomyVaultHook(EconomyModule module) {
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

    private void hookVault() {
        try {
            Class.forName("net.milkbowl.vault.economy.Economy");
        }
        catch (ClassNotFoundException ignored) {
            return;
        }

        try {
            VaultEconomyProvider provider = new VaultEconomyProvider(this.module);
            Bukkit.getServicesManager().register(net.milkbowl.vault.economy.Economy.class, provider, this.plugin, ServicePriority.Highest);
            this.vaultProvider = provider;
            this.plugin.info("[Economy] Hooked into Vault Economy API.");
        }
        catch (Throwable throwable) {
            this.plugin.warn("[Economy] Failed to hook into Vault Economy API: " + throwable.getMessage());
        }
    }

    private void unhookVault() {
        if (!(this.vaultProvider instanceof net.milkbowl.vault.economy.Economy provider)) return;
        try {
            Bukkit.getServicesManager().unregister(net.milkbowl.vault.economy.Economy.class, provider);
        }
        catch (Throwable ignored) {
        }
        this.vaultProvider = null;
    }

    private void hookVaultUnlocked() {
        try {
            Class.forName("net.milkbowl.vault2.economy.Economy");
        }
        catch (ClassNotFoundException ignored) {
            return;
        }

        // TODO: Implement VaultUnlocked provider (VaultUnlockedEconomyProvider is missing).
        this.plugin.warn("[Economy] VaultUnlocked Economy API detected, but no provider implementation is present.");
    }

    private void unhookVaultUnlocked() {
        this.vaultUnlockedProvider = null;
    }
}
