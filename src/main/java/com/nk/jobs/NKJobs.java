package com.nk.jobs;

import com.nk.jobs.command.JobsAdminCommand;
import com.nk.jobs.command.JobsCommand;
import com.nk.jobs.data.PlayerDataManager;
import com.nk.jobs.gui.AdminMenu;
import com.nk.jobs.gui.GuiConfig;
import com.nk.jobs.gui.LeaderboardMenu;
import com.nk.jobs.gui.MenuManager;
import com.nk.jobs.gui.QuestMenu;
import com.nk.jobs.hook.EconomyHook;
import com.nk.jobs.hook.NKJobsExpansion;
import com.nk.jobs.job.BlockTracker;
import com.nk.jobs.job.JobManager;
import com.nk.jobs.job.LevelCalculator;
import com.nk.jobs.job.RewardManager;
import com.nk.jobs.leaderboard.LeaderboardManager;
import com.nk.jobs.listener.ActivityListener;
import com.nk.jobs.listener.BreakListener;
import com.nk.jobs.listener.ExplorerManager;
import com.nk.jobs.quest.QuestManager;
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
    private GuiConfig guiConfig;
    private MenuManager menuManager;
    private LeaderboardManager leaderboardManager;
    private LeaderboardMenu leaderboardMenu;
    private Messages messages;
    private QuestManager questManager;
    private QuestMenu questMenu;
    private AdminMenu adminMenu;
    private Object papiExpansion; // Object para hindi ma-load ang PlaceholderAPI classes kung wala ito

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
        messages = new Messages(this);
        levelCalculator = new LevelCalculator(this);
        guiConfig = new GuiConfig(this);
        jobManager = new JobManager(this);
        rewardManager = new RewardManager(this);
        blockTracker = new BlockTracker(this);
        playerData = new PlayerDataManager(this);
        menuManager = new MenuManager(this);
        leaderboardManager = new LeaderboardManager(this);
        leaderboardMenu = new LeaderboardMenu(this);
        questManager = new QuestManager(this);
        questMenu = new QuestMenu(this);
        adminMenu = new AdminMenu(this);

        getServer().getPluginManager().registerEvents(playerData, this);
        getServer().getPluginManager().registerEvents(blockTracker, this);
        getServer().getPluginManager().registerEvents(new BreakListener(this, blockTracker, rewardManager), this);
        getServer().getPluginManager().registerEvents(new ActivityListener(this, rewardManager), this);
        getServer().getPluginManager().registerEvents(new ExplorerManager(this, rewardManager), this);
        getServer().getPluginManager().registerEvents(menuManager, this);
        getServer().getPluginManager().registerEvents(leaderboardMenu, this);
        getServer().getPluginManager().registerEvents(questManager, this);
        getServer().getPluginManager().registerEvents(questMenu, this);
        getServer().getPluginManager().registerEvents(adminMenu, this);

        PluginCommand jobs = getCommand("jobs");
        if (jobs != null) {
            JobsCommand handler = new JobsCommand(this);
            jobs.setExecutor(handler);
            jobs.setTabCompleter(handler);
        }
        PluginCommand admin = getCommand("jobsadmin");
        if (admin != null) {
            JobsAdminCommand handler = new JobsAdminCommand(this);
            admin.setExecutor(handler);
            admin.setTabCompleter(handler);
        }

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            NKJobsExpansion expansion = new NKJobsExpansion(this);
            expansion.register();
            papiExpansion = expansion;
            getLogger().info("PlaceholderAPI expansion registered (%nkjobs_...%).");
        }

        getLogger().info("NKJobs enabled!");
    }

    @Override
    public void onDisable() {
        if (papiExpansion != null) {
            ((NKJobsExpansion) papiExpansion).unregister();
        }
        if (playerData != null) playerData.saveAll();
        if (questManager != null) questManager.saveAll();
        if (database != null) database.close();
        getLogger().info("NKJobs disabled!");
    }

    public Database getDatabase() { return database; }
    public PlayerDataManager getPlayerData() { return playerData; }
    public EconomyHook getEconomy() { return economy; }
    public LevelCalculator getLevelCalculator() { return levelCalculator; }
    public JobManager getJobManager() { return jobManager; }
    public RewardManager getRewardManager() { return rewardManager; }
    public GuiConfig getGuiConfig() { return guiConfig; }
    public MenuManager getMenuManager() { return menuManager; }
    public LeaderboardManager getLeaderboardManager() { return leaderboardManager; }
    public LeaderboardMenu getLeaderboardMenu() { return leaderboardMenu; }
    public Messages getMessages() { return messages; }
    public QuestManager getQuestManager() { return questManager; }
    public QuestMenu getQuestMenu() { return questMenu; }
    public AdminMenu getAdminMenu() { return adminMenu; }
}
