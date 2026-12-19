package com.nk.jobs.job;

import com.nk.jobs.NKJobs;

public class LevelCalculator {

    private final NKJobs plugin;

    public LevelCalculator(NKJobs plugin) {
        this.plugin = plugin;
    }

    /** XP na kailangan para umakyat mula sa `level` papuntang susunod. */
    public double xpToNext(int level) {
        double a = plugin.getConfig().getDouble("xp-formula.a", 25);
        double b = plugin.getConfig().getDouble("xp-formula.b", 75);
        double c = plugin.getConfig().getDouble("xp-formula.c", 0);
        return Math.max(1, a * level * level + b * level + c);
    }

    public int maxLevel() {
        return plugin.getConfig().getInt("max-level", 100);
    }
}
