package com.nk.jobs.listener;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.data.PlayerData;
import com.nk.jobs.job.RewardManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ExplorerManager implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final NKJobs plugin;
    private final RewardManager rewards;
    private final Map<UUID, Set<String>> found = new ConcurrentHashMap<>();

    public ExplorerManager(NKJobs plugin, RewardManager rewards) {
        this.plugin = plugin;
        this.rewards = rewards;
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            load(p.getUniqueId());
        }
        // Tsine-check ang biome ng bawat player kada 2 segundo
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::scan, 100L, 40L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        load(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        found.remove(e.getPlayer().getUniqueId());
    }

    private void load(UUID uuid) {
        plugin.getDatabase().supplyAsync(c -> {
            Set<String> set = ConcurrentHashMap.newKeySet();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT key_name FROM discoveries WHERE uuid = ? AND kind = 'biome'")) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) set.add(rs.getString(1));
                }
            }
            return set;
        }, null).thenAccept(set -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (set != null && plugin.getServer().getPlayer(uuid) != null) {
                found.put(uuid, set);
            }
        }));
    }

    private void scan() {
        boolean ignoreCreative = plugin.getConfig().getBoolean("anti-abuse.ignore-creative", true);
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            Set<String> set = found.get(p.getUniqueId());
            if (set == null) continue; // hindi pa tapos ma-load
            if (p.getGameMode() == GameMode.SPECTATOR) continue;
            if (ignoreCreative && p.getGameMode() == GameMode.CREATIVE) continue;

            PlayerData d = plugin.getPlayerData().get(p.getUniqueId());
            if (d == null || !d.isActive(JobType.EXPLORER)) continue;

            String biome = p.getLocation().getBlock().getBiome().getKey().getKey().toUpperCase();
            if (set.contains(biome)) continue;

            if (rewards.give(p, JobType.EXPLORER, biome)) {
                set.add(biome);
                final UUID uuid = p.getUniqueId();
                plugin.getDatabase().runAsync(c -> {
                    try (PreparedStatement ps = c.prepareStatement(
                            "REPLACE INTO discoveries (uuid, kind, key_name, found_at) VALUES (?, 'biome', ?, ?)")) {
                        ps.setString(1, uuid.toString());
                        ps.setString(2, biome);
                        ps.setLong(3, System.currentTimeMillis());
                        ps.executeUpdate();
                    }
                });
                p.sendMessage(MM.deserialize("<aqua>Nadiskubre mo ang bagong biome: <yellow>"
                        + biome.toLowerCase().replace('_', ' ')));
            }
        }
    }
}
