package com.nk.jobs.job;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.data.PlayerData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.concurrent.ThreadLocalRandom;

public class RewardManager {

    private final NKJobs plugin;
    private FileConfiguration cfg;

    public RewardManager(NKJobs plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File f = new File(plugin.getDataFolder(), "rewards.yml");
        if (!f.exists()) plugin.saveResource("rewards.yml", false);
        cfg = YamlConfiguration.loadConfiguration(f);
    }

    private double roll(ConfigurationSection s, String name) {
        if (s.contains(name + "-min") && s.contains(name + "-max")) {
            double min = s.getDouble(name + "-min");
            double max = s.getDouble(name + "-max");
            if (max < min) { double t = min; min = max; max = t; }
            return min + ThreadLocalRandom.current().nextDouble() * (max - min);
        }
        return s.getDouble(name, 0);
    }

    /** Magbibigay ng reward kung may entry sa rewards.yml, enabled ang job, at active ang player. */
    public boolean give(Player p, JobType job, String key) {
        ConfigurationSection s = cfg.getConfigurationSection(job.key() + "." + key.toUpperCase());
        if (s == null) return false;
        if (!plugin.getGuiConfig().isEnabled(job)) return false;

        PlayerData d = plugin.getPlayerData().get(p.getUniqueId());
        if (d == null || !d.isActive(job)) return false;

        double money = roll(s, "money");
        double xp = roll(s, "xp");

        int level = d.job(job).level;
        money *= 1 + cfg.getDouble("settings.level-money-multiplier", 0.0) * (level - 1);
        double cap = cfg.getDouble("settings.max-money-per-action", 0);
        if (cap > 0) money = Math.min(money, cap);
        money = Math.round(money * 100.0) / 100.0;

        plugin.getJobManager().reward(p, job, money, xp);
        d.job(job).addStat(key.toLowerCase(), 1);
        plugin.getQuestManager().record(p, job, key);
        return true;
    }
}
