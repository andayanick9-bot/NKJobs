package com.nk.jobs.hook;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.data.JobData;
import com.nk.jobs.data.PlayerData;
import com.nk.jobs.job.JobManager;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/*
 * Mga placeholder:
 *  %nkjobs_level_<job>%     %nkjobs_xp_<job>%      %nkjobs_xpneeded_<job>%
 *  %nkjobs_earned_<job>%    %nkjobs_active_<job>%  (true/false)
 *  %nkjobs_total_earned%    %nkjobs_active_count%  %nkjobs_active_jobs%
 */
public class NKJobsExpansion extends PlaceholderExpansion {

    private final NKJobs plugin;

    public NKJobsExpansion(NKJobs plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "nkjobs";
    }

    @Override
    public String getAuthor() {
        return "NK";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (player == null) return "";
        // Cache lang ang ginagamit dito, hindi DB, kaya safe sa main thread.
        PlayerData d = plugin.getPlayerData().get(player.getUniqueId());
        if (d == null) return "0";

        String p = params.toLowerCase(Locale.ROOT);

        if (p.equals("active_count")) return String.valueOf(d.active().size());
        if (p.equals("active_jobs")) {
            if (d.active().isEmpty()) return "None";
            List<String> names = new ArrayList<>();
            for (JobType t : d.active()) names.add(JobManager.display(t));
            return String.join(", ", names);
        }
        if (p.equals("total_earned")) {
            double sum = 0;
            for (JobData j : d.allJobs().values()) sum += j.earned;
            return String.format(Locale.US, "%.2f", sum);
        }

        String[] parts = p.split("_", 2);
        if (parts.length < 2) return null;
        JobType job = JobType.fromString(parts[1]);
        if (job == null) return null;

        JobData j = d.allJobs().get(job);
        int level = j == null ? 1 : j.level;
        double xp = j == null ? 0 : j.xp;
        double earned = j == null ? 0 : j.earned;

        return switch (parts[0]) {
            case "level" -> String.valueOf(level);
            case "xp" -> String.format(Locale.US, "%.1f", xp);
            case "xpneeded" -> String.format(Locale.US, "%.1f", plugin.getLevelCalculator().xpToNext(level));
            case "earned" -> String.format(Locale.US, "%.2f", earned);
            case "active" -> String.valueOf(d.isActive(job));
            default -> null;
        };
    }
}
