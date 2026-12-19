package com.nk.jobs.data;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerDataManager implements Listener {

    private record JobRow(String job, int level, double xp, double earned) { }
    private record StatRow(String job, String stat, long value) { }

    private final NKJobs plugin;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();

    public PlayerDataManager(NKJobs plugin) {
        this.plugin = plugin;
        // Autosave kada 5 minuto
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::autosave, 6000L, 6000L);
        // Para gumana kahit nag-reload habang may online
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            load(p.getUniqueId());
        }
    }

    /** Ibabalik ay null kung hindi pa tapos ma-load ang data ng player. */
    public PlayerData get(UUID uuid) {
        return cache.get(uuid);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        load(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        PlayerData d = cache.remove(e.getPlayer().getUniqueId());
        if (d != null) save(d);
    }

    private void autosave() {
        for (PlayerData d : cache.values()) {
            if (d.isDirty()) save(d);
        }
    }

    public void saveAll() {
        for (PlayerData d : cache.values()) save(d);
    }

    private void load(UUID uuid) {
        plugin.getDatabase().supplyAsync(c -> {
            PlayerData d = new PlayerData(uuid);
            String id = uuid.toString();

            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT job, level, xp, earned FROM player_jobs WHERE uuid = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        JobType t = JobType.fromString(rs.getString("job"));
                        if (t == null) continue;
                        JobData j = d.job(t);
                        j.level = rs.getInt("level");
                        j.xp = rs.getDouble("xp");
                        j.earned = rs.getDouble("earned");
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT job, stat, stat_value FROM job_stats WHERE uuid = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        JobType t = JobType.fromString(rs.getString("job"));
                        if (t == null) continue;
                        d.job(t).stats.put(rs.getString("stat"), rs.getLong("stat_value"));
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT job FROM active_jobs WHERE uuid = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        JobType t = JobType.fromString(rs.getString("job"));
                        if (t != null) d.active().add(t);
                    }
                }
            }
            return d;
        }, null).thenAccept(d -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (d == null) {
                plugin.getLogger().severe("Hindi na-load ang data ni " + uuid + ". Walang rewards hanggang mag-rejoin.");
                return;
            }
            // Kung umalis na ang player bago matapos ang load, huwag i-cache.
            if (plugin.getServer().getPlayer(uuid) != null) {
                cache.put(uuid, d);
            }
        }));
    }

    public void save(PlayerData d) {
        // Kinukuha ang snapshot dito (main thread) para hindi magbanggaan ang threads.
        final String id = d.uuid().toString();
        final List<JobRow> jobRows = new ArrayList<>();
        final List<StatRow> statRows = new ArrayList<>();
        for (Map.Entry<JobType, JobData> en : d.allJobs().entrySet()) {
            JobData j = en.getValue();
            String key = en.getKey().key();
            jobRows.add(new JobRow(key, j.level, j.xp, j.earned));
            for (Map.Entry<String, Long> st : j.stats.entrySet()) {
                statRows.add(new StatRow(key, st.getKey(), st.getValue()));
            }
        }
        final List<String> actives = new ArrayList<>();
        for (JobType t : d.active()) actives.add(t.key());
        d.setDirty(false);

        plugin.getDatabase().runAsync(c -> {
            boolean oldAuto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement(
                        "REPLACE INTO player_jobs (uuid, job, level, xp, earned) VALUES (?,?,?,?,?)")) {
                    for (JobRow r : jobRows) {
                        ps.setString(1, id);
                        ps.setString(2, r.job());
                        ps.setInt(3, r.level());
                        ps.setDouble(4, r.xp());
                        ps.setDouble(5, r.earned());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "REPLACE INTO job_stats (uuid, job, stat, stat_value) VALUES (?,?,?,?)")) {
                    for (StatRow r : statRows) {
                        ps.setString(1, id);
                        ps.setString(2, r.job());
                        ps.setString(3, r.stat());
                        ps.setLong(4, r.value());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "DELETE FROM active_jobs WHERE uuid = ?")) {
                    ps.setString(1, id);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO active_jobs (uuid, job) VALUES (?,?)")) {
                    for (String job : actives) {
                        ps.setString(1, id);
                        ps.setString(2, job);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                c.commit();
            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            } finally {
                c.setAutoCommit(oldAuto);
            }
        });
    }
}
