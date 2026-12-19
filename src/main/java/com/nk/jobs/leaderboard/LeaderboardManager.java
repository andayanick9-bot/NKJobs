package com.nk.jobs.leaderboard;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class LeaderboardManager {

    public record Entry(UUID uuid, double value) { }

    public static final List<String> CATEGORIES = List.of(
            "miner", "farmer", "lumberjack", "fisherman", "hunter", "builder", "explorer",
            "xp", "earnings");

    private final NKJobs plugin;

    public LeaderboardManager(NKJobs plugin) {
        this.plugin = plugin;
    }

    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Top 10 ng isang category. Tumatakbo ang query sa DB thread, hindi sa main thread. */
    public CompletableFuture<List<Entry>> top(String category) {
        // I-save muna ang mga online players para updated ang resulta
        plugin.getPlayerData().autosave();

        final double a = plugin.getConfig().getDouble("xp-formula.a", 25);
        final double b = plugin.getConfig().getDouble("xp-formula.b", 75);
        final double c = plugin.getConfig().getDouble("xp-formula.c", 0);
        final JobType job = JobType.fromString(category);

        return plugin.getDatabase().supplyAsync(conn -> {
            List<Entry> out = new ArrayList<>();

            if (job != null) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT uuid, level FROM player_jobs WHERE job = ? AND (level > 1 OR xp > 0) "
                                + "ORDER BY level DESC, xp DESC LIMIT 10")) {
                    ps.setString(1, job.key());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            UUID id = uuid(rs.getString(1));
                            if (id != null) out.add(new Entry(id, rs.getInt(2)));
                        }
                    }
                }
            } else if (category.equals("earnings")) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT uuid, SUM(earned) AS total FROM player_jobs GROUP BY uuid "
                                + "ORDER BY total DESC LIMIT 10");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID id = uuid(rs.getString(1));
                        if (id != null && rs.getDouble(2) > 0) out.add(new Entry(id, rs.getDouble(2)));
                    }
                }
            } else if (category.equals("xp")) {
                Map<UUID, Double> totals = new HashMap<>();
                try (PreparedStatement ps = conn.prepareStatement("SELECT uuid, level, xp FROM player_jobs");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID id = uuid(rs.getString(1));
                        if (id == null) continue;
                        int level = rs.getInt(2);
                        double t = rs.getDouble(3);
                        for (int l = 1; l < level; l++) {
                            t += Math.max(1, a * l * l + b * l + c);
                        }
                        totals.merge(id, t, Double::sum);
                    }
                }
                totals.entrySet().stream()
                        .filter(en -> en.getValue() > 0)
                        .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed())
                        .limit(10)
                        .forEach(en -> out.add(new Entry(en.getKey(), en.getValue())));
            }
            return out;
        }, new ArrayList<>());
    }
}
