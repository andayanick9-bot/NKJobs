package com.nk.jobs.command;

import com.nk.jobs.JobType;
import com.nk.jobs.Messages;
import com.nk.jobs.NKJobs;
import com.nk.jobs.data.JobData;
import com.nk.jobs.data.PlayerData;
import com.nk.jobs.quest.QuestDef;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class JobsAdminCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of(
            "reload", "setlevel", "setxp", "addxp", "addmoney", "reset", "removejob", "givequest");

    private final NKJobs plugin;

    public JobsAdminCommand(NKJobs plugin) {
        this.plugin = plugin;
    }

    private void usage(CommandSender s) {
        Messages m = plugin.getMessages();
        s.sendMessage(m.raw("usage-header"));
        for (String sub : SUBS) s.sendMessage(m.raw("usage-" + sub));
    }

    private void audit(CommandSender s, String action, String target, String details) {
        plugin.getDatabase().audit(s.getName(), action, target, details);
        plugin.getLogger().info("[AUDIT] " + s.getName() + " " + action + " " + target + " " + details);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        Messages m = plugin.getMessages();
        if (!sender.hasPermission("nkjobs.admin")) {
            sender.sendMessage(m.get("no-permission"));
            return true;
        }
        if (args.length == 0) {
            if (sender instanceof Player p) {
                plugin.getAdminMenu().openMain(p);
            } else {
                usage(sender);
            }
            return true;
        }
        String sub = args[0].toLowerCase();
        switch (sub) {
            case "reload" -> {
                plugin.reloadConfig();
                plugin.getRewardManager().reload();
                plugin.getGuiConfig().reload();
                plugin.getMessages().reload();
                plugin.getQuestManager().reload();
                audit(sender, "reload", "-", "-");
                sender.sendMessage(plugin.getMessages().get("reloaded"));
            }
            case "setlevel", "setxp", "addxp", "addmoney" -> numeric(sender, sub, args);
            case "givequest" -> giveQuest(sender, args);
            case "reset" -> reset(sender, args);
            case "removejob" -> removeJob(sender, args);
            default -> usage(sender);
        }
        return true;
    }

    private void numeric(CommandSender sender, String sub, String[] args) {
        Messages m = plugin.getMessages();
        if (args.length < 4) {
            sender.sendMessage(m.raw("usage-" + sub));
            return;
        }
        Player target = plugin.getServer().getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(m.get("player-not-found", "player", args[1]));
            return;
        }
        JobType job = JobType.fromString(args[2]);
        if (job == null) {
            sender.sendMessage(m.get("unknown-job", "job", args[2]));
            return;
        }
        double value;
        try {
            value = Double.parseDouble(args[3]);
        } catch (NumberFormatException e) {
            sender.sendMessage(m.get("invalid-number", "value", args[3]));
            return;
        }
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            sender.sendMessage(m.get("invalid-number", "value", args[3]));
            return;
        }
        PlayerData d = plugin.getPlayerData().get(target.getUniqueId());
        if (d == null) {
            sender.sendMessage(m.get("data-not-loaded", "player", target.getName()));
            return;
        }
        JobData j = d.job(job);
        String shown;

        switch (sub) {
            case "setlevel" -> {
                int lvl = (int) Math.max(1, Math.min(plugin.getLevelCalculator().maxLevel(), Math.round(value)));
                j.level = lvl;
                j.xp = 0;
                d.setDirty(true);
                shown = String.valueOf(lvl);
            }
            case "setxp" -> {
                j.xp = Math.max(0, value);
                plugin.getJobManager().addXp(target, job, 0); // i-normalize kung sobra sa level
                shown = String.format(Locale.US, "%.1f", Math.max(0, value));
            }
            case "addxp" -> {
                plugin.getJobManager().addXp(target, job, value);
                shown = String.format(Locale.US, "%+.1f", value);
            }
            default -> { // addmoney
                if (value <= 0) {
                    sender.sendMessage(m.get("invalid-number", "value", args[3]));
                    return;
                }
                j.earned += value;
                plugin.getEconomy().deposit(target, value);
                d.setDirty(true);
                shown = String.format(Locale.US, "$%.1f", value);
            }
        }
        audit(sender, sub, target.getName(), job.key() + " " + shown);
        sender.sendMessage(m.get("admin-done", "action", sub, "job", job.key(),
                "player", target.getName(), "value", shown));
    }

    private void reset(CommandSender sender, String[] args) {
        Messages m = plugin.getMessages();
        if (args.length < 2) {
            sender.sendMessage(m.raw("usage-reset"));
            return;
        }
        Player target = plugin.getServer().getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(m.get("player-not-found", "player", args[1]));
            return;
        }
        PlayerData d = plugin.getPlayerData().get(target.getUniqueId());
        if (d == null) {
            sender.sendMessage(m.get("data-not-loaded", "player", target.getName()));
            return;
        }
        List<JobType> jobs = new ArrayList<>();
        String jobName = "lahat";
        if (args.length >= 3) {
            JobType t = JobType.fromString(args[2]);
            if (t == null) {
                sender.sendMessage(m.get("unknown-job", "job", args[2]));
                return;
            }
            jobs.add(t);
            jobName = t.key();
        } else {
            jobs.addAll(List.of(JobType.values()));
        }
        final String id = target.getUniqueId().toString();
        for (JobType t : jobs) {
            JobData j = d.job(t);
            j.level = 1;
            j.xp = 0;
            j.earned = 0;
            j.stats.clear();
            plugin.getDatabase().runAsync(c -> {
                try (PreparedStatement ps = c.prepareStatement(
                        "DELETE FROM job_stats WHERE uuid = ? AND job = ?")) {
                    ps.setString(1, id);
                    ps.setString(2, t.key());
                    ps.executeUpdate();
                }
            });
        }
        d.setDirty(true);
        plugin.getPlayerData().save(d);
        audit(sender, "reset", target.getName(), jobName);
        sender.sendMessage(m.get("reset-done", "job", jobName, "player", target.getName()));
    }

    private void removeJob(CommandSender sender, String[] args) {
        Messages m = plugin.getMessages();
        if (args.length < 3) {
            sender.sendMessage(m.raw("usage-removejob"));
            return;
        }
        Player target = plugin.getServer().getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(m.get("player-not-found", "player", args[1]));
            return;
        }
        JobType job = JobType.fromString(args[2]);
        if (job == null) {
            sender.sendMessage(m.get("unknown-job", "job", args[2]));
            return;
        }
        PlayerData d = plugin.getPlayerData().get(target.getUniqueId());
        if (d == null) {
            sender.sendMessage(m.get("data-not-loaded", "player", target.getName()));
            return;
        }
        if (!d.isActive(job)) {
            sender.sendMessage(m.get("removejob-not-active", "player", target.getName(), "job", job.key()));
            return;
        }
        d.active().remove(job);
        d.setDirty(true);
        audit(sender, "removejob", target.getName(), job.key());
        sender.sendMessage(m.get("removejob-done", "player", target.getName(), "job", job.key()));
    }

    private void giveQuest(CommandSender sender, String[] args) {
        Messages m = plugin.getMessages();
        if (args.length < 3) {
            sender.sendMessage(m.raw("usage-givequest"));
            return;
        }
        Player target = plugin.getServer().getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(m.get("player-not-found", "player", args[1]));
            return;
        }
        QuestDef def = plugin.getQuestManager().getDef(args[2]);
        if (def == null) {
            sender.sendMessage(m.get("unknown-quest", "quest", args[2]));
            return;
        }
        if (!plugin.getQuestManager().give(target, def)) {
            sender.sendMessage(m.get("quest-give-failed", "player", target.getName(), "quest", def.id()));
            return;
        }
        audit(sender, "givequest", target.getName(), def.id());
        sender.sendMessage(m.get("quest-given", "quest", def.id(), "player", target.getName()));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission("nkjobs.admin")) return out;
        if (args.length == 1) {
            for (String s : SUBS) {
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
            }
        } else if (args.length == 2 && !args[0].equalsIgnoreCase("reload")) {
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) out.add(p.getName());
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("givequest")) {
            for (QuestDef def : plugin.getQuestManager().allDefs()) {
                if (def.id().toLowerCase().startsWith(args[2].toLowerCase())) out.add(def.id());
            }
        } else if (args.length == 3 && !args[0].equalsIgnoreCase("reload")) {
            for (JobType t : JobType.values()) {
                if (t.key().startsWith(args[2].toLowerCase())) out.add(t.key());
            }
        }
        return out;
    }
}
