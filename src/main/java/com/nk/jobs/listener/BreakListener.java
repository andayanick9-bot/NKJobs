package com.nk.jobs.listener;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.job.BlockTracker;
import com.nk.jobs.job.RewardManager;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;

public class BreakListener implements Listener {

    private final NKJobs plugin;
    private final BlockTracker tracker;
    private final RewardManager rewards;

    public BreakListener(NKJobs plugin, BlockTracker tracker, RewardManager rewards) {
        this.plugin = plugin;
        this.tracker = tracker;
        this.rewards = rewards;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        Block b = e.getBlock();
        boolean placed = tracker.consume(b);

        FileConfiguration cfg = plugin.getConfig();
        if (cfg.getBoolean("anti-abuse.ignore-creative", true) && p.getGameMode() == GameMode.CREATIVE) return;
        boolean anti = cfg.getBoolean("anti-abuse.enabled", true);

        Material m = b.getType();
        String key = m.name();

        if (Tag.LOGS.isTagged(m)) {
            if (anti && placed) return;
            rewards.give(p, JobType.LUMBERJACK, key);
        } else if (b.getBlockData() instanceof Ageable crop) {
            // Mature crops lang
            if (crop.getAge() < crop.getMaximumAge()) return;
            rewards.give(p, JobType.FARMER, key);
        } else if (m == Material.PUMPKIN || m == Material.MELON) {
            if (anti && placed) return;
            rewards.give(p, JobType.FARMER, key);
        } else {
            if (anti && placed) return;
            rewards.give(p, JobType.MINER, key);
        }
    }
}
