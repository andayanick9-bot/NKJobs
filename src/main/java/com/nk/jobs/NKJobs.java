package com.nk.jobs;

import com.nk.jobs.data.PlayerDataManager;
import com.nk.jobs.hook.EconomyHook;
import com.nk.jobs.job.JobManager;
import com.nk.jobs.job.LevelCalculator;
import com.nk.jobs.storage.Database;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;

public class NKJobs extends JavaPlugin {

    private Database database;
    private PlayerDataManager playerData;
    private EconomyHook economy;
    private LevelCalculator levelCalculator;
    private JobManager jobManager;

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

        economy = new EconomyHook(this);
        if (!economy.setup()) {
            getLogger().warning("Walang Vault economy na nakita (susubukan ulit kapag may reward).");
        }
        levelCalculator = new LevelCalculator(this);
        jobManager = new JobManager(this);
        playerData = new PlayerDataManager(this);
        getServer().getPluginManager().registerEvents(playerData, this);

        getLogger().info("NKJobs enabled!");
    }

    @Override
    public void onDisable() {
        if (playerData != null) playerData.saveAll();
        if (database != null) database.close();
        getLogger().info("NKJobs disabled!");
    }

    public Database getDatabase() { return database; }
    public PlayerDataManager getPlayerData() { return playerData; }
    public EconomyHook getEconomy() { return economy; }
    public LevelCalculator getLevelCalculator() { return levelCalculator; }
    public JobManager getJobManager() { return jobManager; }
}
