package com.nk.jobs;

import org.bukkit.plugin.java.JavaPlugin;

public class NKJobs extends JavaPlugin {
    @Override
    public void onEnable() {
        getLogger().info("NKJobs enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("NKJobs disabled!");
    }
}
