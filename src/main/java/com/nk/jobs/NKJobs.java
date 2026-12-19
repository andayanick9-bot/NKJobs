package com.nk.jobs;

import com.nk.jobs.command.JobsCommand;
import com.nk.jobs.data.PlayerDataManager;
import com.nk.jobs.hook.EconomyHook;
import com.nk.jobs.job.BlockTracker;
import com.nk.jobs.job.JobManager;
import com.nk.jobs.job.LevelCalculator;
import com.nk.jobs.job.RewardManager;
import com.nk.jobs.listener.ActivityListener;
import com.nk.jobs.listener.BreakListener;
import com.nk.jobs.listener.ExplorerManager;
import com.nk.jobs.storage.Database;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;

public class NKJobs extends JavaPlugin {

    private Database database;
    private PlayerDataManager playerData;
    private EconomyHook economy;
    private LevelCalculator levelCalculator;
    private JobManager jobManager;
    private RewardManager rewardManager;
    private BlockTracker blockTracker;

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
        rewardManager = new RewardManager(this);
        blockTracker = new BlockTracker(this);
        playerData = new PlayerDataManager(this);

        getServer().getPluginManager().registerEvents(playerData, this);
        getServer().getPluginManager().registerEvents(blockTracker, this);
        getServer().getPluginManager().registerEvents(new BreakListener(this, blockTracker, rewardManager), this);
        getServer().getPluginManager().registerEvents(new ActivityListener(this, rewardManager), this);
        getServer().getPluginManager().registerEvents(new ExplorerManager(this, rewardManager), this);

        PluginCommand jobs = getCommand("jobs");
        if (jobs != null) {
            JobsCommand handler = new JobsCommand(this);
            jobs.setExecutor(handler);
            jobs.setTabCompleter(handler);
        }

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
    public RewardManager getRewardManager() { return rewardManager; }
}
