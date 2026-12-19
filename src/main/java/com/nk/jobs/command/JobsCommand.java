package com.nk.jobs.command;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.data.JobData;
import com.nk.jobs.data.PlayerData;
import com.nk.jobs.job.JobManager;
import com.nk.jobs.leaderboard.LeaderboardManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class JobsCommand implements CommandExecutor, TabCompleter {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final List<String> SUBS = List.of(
            "join", "leave", "stats", "select", "info", "top", "quests", "help");

    private final NKJobs plugin;

    public JobsCommand(NKJobs plugin) {
        this.plugin = plugin;
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Para sa players lang ang command na ito.");
            return true;
        }
        String sub = args.length == 0 ? "menu" : args[0].toLowerCase();
        switch (sub) {
            case "menu" -> plugin.getMenuManager().openMain(p);
            case "select" -> plugin.getMenuManager().openAllJobs(p);
            case "quests" -> plugin.getQuestMenu().open(p);
            case "info" -> {
                JobType t = args.length > 1 ? JobType.fromString(args[1]) : null;
                if (t == null) {
                    p.sendMessage(MM.deserialize("<red>Gamitin: /jobs info <job>"));
                    return true;
                }
                plugin.getMenuManager().openJobInfo(p, t);
            }
            case "join" -> {
                JobType t = args.length > 1 ? JobType.fromString(args[1]) : null;
                if (t == null) {
                    p.sendMessage(MM.deserialize("<red>Gamitin: /jobs join <job>"));
                    return true;
                }
                plugin.getJobManager().join(p, t);
            }
            case "leave" -> {
                JobType t = args.length > 1 ? JobType.fromString(args[1]) : null;
                if (t == null) {
                    p.sendMessage(MM.deserialize("<red>Gamitin: /jobs leave <job>"));
                    return true;
                }
                plugin.getJobManager().leave(p, t);
            }
            case "stats" -> {
                PlayerData d = plugin.getPlayerData().get(p.getUniqueId());
                if (d == null) {
                    p.sendMessage(MM.deserialize("<red>Naglo-load pa ang data mo."));
                    return true;
                }
                if (d.active().isEmpty()) {
                    p.sendMessage(MM.deserialize("<yellow>Wala kang active job. Gamitin: /jobs join <job>"));
                    return true;
                }
                for (JobType t : d.active()) {
                    JobData j = d.job(t);
                    double need = plugin.getLevelCalculator().xpToNext(j.level);
                    p.sendMessage(MM.deserialize("<yellow>" + JobManager.display(t) + "</yellow> Lv <green>" + j.level
                            + "</green> | XP <aqua>" + fmt(j.xp) + "/" + fmt(need)
                            + "</aqua> | Kinita: <gold>$" + fmt(j.earned)));
                }
            }
            case "top" -> {
                if (args.length < 2) {
                    plugin.getLeaderboardMenu().openCategories(p);
                    return true;
                }
                String cat = args[1].toLowerCase();
                if (!LeaderboardManager.CATEGORIES.contains(cat)) {
                    p.sendMessage(MM.deserialize("<red>Hindi kilalang category. Subukan: "
                            + String.join(", ", LeaderboardManager.CATEGORIES)));
                    return true;
                }
                plugin.getLeaderboardManager().top(cat).thenAccept(list ->
                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            if (!p.isOnline()) return;
                            p.sendMessage(MM.deserialize("<gold>Top 10 - <yellow>"
                                    + plugin.getLeaderboardMenu().label(cat)));
                            if (list.isEmpty()) {
                                p.sendMessage(MM.deserialize("<gray>Wala pang laman."));
                                return;
                            }
                            int rank = 1;
                            for (LeaderboardManager.Entry en : list) {
                                p.sendMessage(MM.deserialize("<yellow>#" + rank++ + " <white>"
                                        + plugin.getLeaderboardMenu().name(en.uuid()) + " <gray>- <green>"
                                        + plugin.getLeaderboardMenu().formatValue(cat, en.value())));
                            }
                        }));
            }
            default -> {
                p.sendMessage(MM.deserialize("<gold>NKJobs <gray>- Mga command:"));
                p.sendMessage(MM.deserialize("<yellow>/jobs <gray>- main menu"));
                p.sendMessage(MM.deserialize("<yellow>/jobs join <job> <gray>- sumali"));
                p.sendMessage(MM.deserialize("<yellow>/jobs leave <job> <gray>- umalis"));
                p.sendMessage(MM.deserialize("<yellow>/jobs stats <gray>- level at XP"));
                p.sendMessage(MM.deserialize("<yellow>/jobs quests <gray>- mga quest"));
                p.sendMessage(MM.deserialize("<yellow>/jobs top [category] <gray>- leaderboard"));
                StringBuilder sb = new StringBuilder("<gray>Jobs: ");
                for (JobType t : JobType.values()) sb.append(t.key()).append(" ");
                p.sendMessage(MM.deserialize(sb.toString()));
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : SUBS) {
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("join")
                || args[0].equalsIgnoreCase("leave")
                || args[0].equalsIgnoreCase("info"))) {
            for (JobType t : JobType.values()) {
                if (t.key().startsWith(args[1].toLowerCase())) out.add(t.key());
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("top")) {
            for (String s : LeaderboardManager.CATEGORIES) {
                if (s.startsWith(args[1].toLowerCase())) out.add(s);
            }
        }
        return out;
    }
}
