package com.nk.jobs.job;

import com.nk.jobs.NKJobs;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Naaalala ang mga blocks na nilagay ng players (anti-abuse). Nasa memory lang, nawawala kapag nag-restart. */
public class BlockTracker implements Listener {

    private final NKJobs plugin;
    private final Map<UUID, Set<Long>> placed = new HashMap<>();

    public BlockTracker(NKJobs plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!plugin.getConfig().getBoolean("anti-abuse.block-placed-tracking", true)) return;
        Block b = e.getBlockPlaced();
        Set<Long> set = placed.computeIfAbsent(b.getWorld().getUID(), k -> new HashSet<>());
        if (set.size() > 500000) set.clear(); // proteksyon sa memory
        set.add(b.getBlockKey());
    }

    /** True kung nilagay ito ng player. Tinatanggal din sa listahan. */
    public boolean consume(Block b) {
        Set<Long> set = placed.get(b.getWorld().getUID());
        return set != null && set.remove(b.getBlockKey());
    }
}
