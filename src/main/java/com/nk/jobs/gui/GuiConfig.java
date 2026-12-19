package com.nk.jobs.gui;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.job.JobManager;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class GuiConfig {

    private final NKJobs plugin;
    private FileConfiguration jobs;
    private FileConfiguration gui;

    public GuiConfig(NKJobs plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        jobs = load("jobs.yml");
        gui = load("gui.yml");
    }

    private FileConfiguration load(String name) {
        File f = new File(plugin.getDataFolder(), name);
        if (!f.exists()) plugin.saveResource(name, false);
        return YamlConfiguration.loadConfiguration(f);
    }

    public boolean isEnabled(JobType t) {
        return jobs.getBoolean(t.key() + ".enabled", true);
    }

    /** Isinusulat agad sa jobs.yml. False kung hindi na-save. */
    public boolean setEnabled(JobType t, boolean enabled) {
        jobs.set(t.key() + ".enabled", enabled);
        try {
            jobs.save(new File(plugin.getDataFolder(), "jobs.yml"));
            return true;
        } catch (IOException e) {
            plugin.getLogger().severe("Hindi ma-save ang jobs.yml: " + e.getMessage());
            return false;
        }
    }

    public List<JobType> enabledJobs() {
        List<JobType> list = new ArrayList<>();
        for (JobType t : JobType.values()) {
            if (isEnabled(t)) list.add(t);
        }
        return list;
    }

    public Material icon(JobType t) {
        Material m = Material.matchMaterial(jobs.getString(t.key() + ".icon", "STONE"));
        return m == null ? Material.STONE : m;
    }

    public String name(JobType t) {
        return jobs.getString(t.key() + ".name", JobManager.display(t));
    }

    public String description(JobType t) {
        return jobs.getString(t.key() + ".description", "");
    }

    public String title(String key) {
        return gui.getString("titles." + key, "<dark_gray>" + key);
    }

    public Material filler() {
        Material m = Material.matchMaterial(gui.getString("filler", "GRAY_STAINED_GLASS_PANE"));
        return m == null ? Material.GRAY_STAINED_GLASS_PANE : m;
    }
}
