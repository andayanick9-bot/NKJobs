package com.nk.jobs.hook;

import com.nk.jobs.NKJobs;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

public class EconomyHook {

    private final NKJobs plugin;
    private Economy economy;

    public EconomyHook(NKJobs plugin) {
        this.plugin = plugin;
        setup();
    }

    public boolean setup() {
        if (plugin.getServer().getPluginManager().getPlugin("Vault") == null) return false;
        RegisteredServiceProvider<Economy> rsp =
                plugin.getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return false;
        economy = rsp.getProvider();
        return true;
    }

    public void deposit(OfflinePlayer player, double amount) {
        if (amount <= 0) return;
        if (economy == null && !setup()) return; // retry kung huli nag-load ang economy plugin
        economy.depositPlayer(player, amount);
    }
}
