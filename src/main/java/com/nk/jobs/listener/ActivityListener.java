package com.nk.jobs.listener;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.job.RewardManager;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Fisherman, Hunter at Builder. */
public class ActivityListener implements Listener {

    private static class BuilderState {
        final Map<Long, Long> positions = new HashMap<>();
        long windowStart = 0;
        int count = 0;
    }

    private final NKJobs plugin;
    private final RewardManager rewards;
    private final Map<UUID, BuilderState> builder = new HashMap<>();

    public ActivityListener(NKJobs plugin, RewardManager rewards) {
        this.plugin = plugin;
        this.rewards = rewards;
    }

    private boolean skipCreative(Player p) {
        return plugin.getConfig().getBoolean("anti-abuse.ignore-creative", true)
                && p.getGameMode() == GameMode.CREATIVE;
    }

    // ---------- FISHERMAN ----------
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Player p = e.getPlayer();
        if (skipCreative(p)) return;
        if (!(e.getCaught() instanceof Item item)) return;
        rewards.give(p, JobType.FISHERMAN, item.getItemStack().getType().name());
    }

    // ---------- HUNTER ----------
    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(EntityDeathEvent e) {
        LivingEntity victim = e.getEntity();
        Player p = victim.getKiller();
        if (p == null) return;
        if (victim instanceof Player) return;
        if (victim.getUniqueId().equals(p.getUniqueId())) return;
        if (skipCreative(p)) return;
        if (plugin.getConfig().getBoolean("anti-abuse.hunter-ignore-spawner", true)
                && victim.getEntitySpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER) return;
        String key = victim.getType().getKey().getKey().toUpperCase();
        rewards.give(p, JobType.HUNTER, key);
    }

    // ---------- BUILDER ----------
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (skipCreative(p)) return;

        FileConfiguration cfg = plugin.getConfig();
        long cooldown = cfg.getLong("anti-abuse.builder-cooldown-seconds", 300) * 1000L;
        int perMinute = cfg.getInt("anti-abuse.builder-max-per-minute", 30);

        Block b = e.getBlockPlaced();
        long now = System.currentTimeMillis();
        BuilderState st = builder.computeIfAbsent(p.getUniqueId(), k -> new BuilderState());

        if (now - st.windowStart > 60000L) {
            st.windowStart = now;
            st.count = 0;
        }
        if (st.count >= perMinute) return;
        if (st.positions.size() > 5000) st.positions.clear();

        Long last = st.positions.get(b.getBlockKey());
        if (last != null && now - last < cooldown) return; // place-break-place exploit

        if (rewards.give(p, JobType.BUILDER, b.getType().name())) {
            st.count++;
            st.positions.put(b.getBlockKey(), now);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        builder.remove(e.getPlayer().getUniqueId());
    }
}
