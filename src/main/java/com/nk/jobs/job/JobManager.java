package com.nk.jobs.job;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.data.JobData;
import com.nk.jobs.data.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class JobManager {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final NKJobs plugin;

    public JobManager(NKJobs plugin) {
        this.plugin = plugin;
    }

    public static String display(JobType t) {
        return t.name().charAt(0) + t.name().substring(1).toLowerCase();
    }

    public boolean join(Player p, JobType type) {
        PlayerData d = plugin.getPlayerData().get(p.getUniqueId());
        if (d == null) {
            p.sendMessage(MM.deserialize("<red>Naglo-load pa ang data mo, subukan ulit mamaya."));
            return false;
        }
        if (!plugin.getGuiConfig().isEnabled(type)) {
            p.sendMessage(MM.deserialize("<red>Naka-disable ang job na ito."));
            return false;
        }
        if (d.isActive(type)) {
            p.sendMessage(MM.deserialize("<red>Nasa job na ito ka na."));
            return false;
        }
        int max = plugin.getConfig().getInt("max-active-jobs", 2);
        if (d.active().size() >= max) {
            p.sendMessage(MM.deserialize("<red>Umabot ka na sa limit na <yellow>" + max + "</yellow> active jobs."));
            return false;
        }
        d.active().add(type);
        d.job(type); // gumawa ng entry kung wala pa
        d.setDirty(true);
        p.sendMessage(MM.deserialize("<green>Sumali ka bilang <yellow>" + display(type) + "</yellow>!"));
        return true;
    }

    public boolean leave(Player p, JobType type) {
        PlayerData d = plugin.getPlayerData().get(p.getUniqueId());
        if (d == null || !d.isActive(type)) {
            p.sendMessage(MM.deserialize("<red>Wala ka sa job na ito."));
            return false;
        }
        d.active().remove(type);
        d.setDirty(true);
        p.sendMessage(MM.deserialize("<yellow>Umalis ka na sa " + display(type) + ". Mase-save ang progress mo."));
        return true;
    }

    /** Ito ang tatawagin ng lahat ng listeners kapag may nagawang trabaho. */
    public void reward(Player p, JobType type, double money, double xp) {
        PlayerData d = plugin.getPlayerData().get(p.getUniqueId());
        if (d == null || !d.isActive(type)) return;

        JobData j = d.job(type);
        j.earned += money;
        j.xp += xp;

        LevelCalculator calc = plugin.getLevelCalculator();
        while (j.level < calc.maxLevel() && j.xp >= calc.xpToNext(j.level)) {
            j.xp -= calc.xpToNext(j.level);
            j.level++;
            levelUp(p, type, j.level);
        }
        d.setDirty(true);
        plugin.getEconomy().deposit(p, money);
    }

    /** Para sa admin at quests: dagdag o bawas na XP kahit hindi active ang job. Walang pera. */
    public void addXp(Player p, JobType type, double xp) {
        PlayerData d = plugin.getPlayerData().get(p.getUniqueId());
        if (d == null) return;
        JobData j = d.job(type);
        j.xp += xp;
        LevelCalculator calc = plugin.getLevelCalculator();
        while (j.level < calc.maxLevel() && j.xp >= calc.xpToNext(j.level)) {
            j.xp -= calc.xpToNext(j.level);
            j.level++;
            levelUp(p, type, j.level);
        }
        if (j.xp < 0) j.xp = 0;
        d.setDirty(true);
    }

    private void levelUp(Player p, JobType type, int newLevel) {
        String name = display(type);
        p.sendMessage(MM.deserialize("<gold>Level up! <yellow>" + name + "</yellow> ay Level <green>" + newLevel + "</green> na!"));
        if (plugin.getConfig().getBoolean("level-up.title", true)) {
            Component title = MM.deserialize("<gold><bold>LEVEL UP!</bold>");
            Component sub = MM.deserialize("<yellow>" + name + " Level " + newLevel);
            p.showTitle(Title.title(title, sub));
        }
        String sound = plugin.getConfig().getString("level-up.sound", "");
        if (sound != null && !sound.isEmpty()) {
            p.playSound(p.getLocation(), sound.toLowerCase().replace('_', '.'), 1f, 1f);
        }
        giveLevelRewards(p, type, newLevel);
    }

    private void giveLevelRewards(Player p, JobType type, int level) {
        ConfigurationSection base = plugin.getConfig().getConfigurationSection("level-up.rewards");
        if (base == null) return;

        double money = base.getDouble("every-level.money-per-level", 0) * level;
        List<String> commands = new ArrayList<>(base.getStringList("every-level.commands"));

        ConfigurationSection special = base.getConfigurationSection("levels." + level);
        if (special != null) {
            money += special.getDouble("money", 0);
            commands.addAll(special.getStringList("commands"));
        }

        if (money > 0) {
            plugin.getEconomy().deposit(p, money);
            p.sendMessage(MM.deserialize("<green>Level reward: <gold>$"
                    + String.format(Locale.US, "%.0f", money) + "</gold>"));
        }
        for (String c : commands) {
            String cmd = c.replace("{player}", p.getName())
                    .replace("{job}", type.key())
                    .replace("{level}", String.valueOf(level));
            if (cmd.startsWith("/")) cmd = cmd.substring(1);
            if (cmd.isBlank()) continue;
            plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), cmd);
        }
    }
}
