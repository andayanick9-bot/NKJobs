package com.nk.jobs;

import com.nk.jobs.storage.Database;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;

public class NKJobs extends JavaPlugin {

    private Database database;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        database = new Database(this);
        try {
            database.connect();
        } catch (SQLException e) {
            getLogger().severe("Hindi makakonekta sa database: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getLogger().info("NKJobs enabled!");
    }

    @Override
    public void onDisable() {
        if (database != null) database.close();
        getLogger().info("NKJobs disabled!");
    }

    public Database getDatabase() {
        return database;
    }
}
