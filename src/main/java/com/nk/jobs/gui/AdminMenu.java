package com.nk.jobs.gui;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.data.JobData;
import com.nk.jobs.data.PlayerData;
import com.nk.jobs.quest.QuestDef;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class AdminMenu implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int[] JOB_SLOTS = {10, 11, 12, 13, 14, 15, 16};

    private enum Type { MAIN, PLAYERS, PLAYER, JOB, JOBS, QUESTS, STATS }

    private static class AHolder implements InventoryHolder {
        final Type type;
        final UUID target;
        final JobType job;
        int page = 0;
        int pages = 1;
        final List<String> ids = new ArrayList<>();
        Inventory inventory;

        AHolder(Type type, UUID target, JobType job) {
            this.type = type;
            this.target = target;
            this.job = job;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final NKJobs plugin;

    public AdminMenu(NKJobs plugin) {
        this.plugin = plugin;
    }

    // ---------- Helpers ----------

    private static String fmt(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private boolean allowed(Player p) {
        if (p.hasPermission("nkjobs.admin")) return true;
        p.closeInventory();
        p.sendMessage(plugin.getMessages().get("no-permission"));
        return false;
    }

    private void audit(Player admin, String action, String target, String details) {
        plugin.getDatabase().audit(admin.getName(), action, target, details);
        plugin.getLogger().info("[AUDIT] " + admin.getName() + " " + action + " " + target + " " + details);
    }

    private ItemStack item(Material m, String name, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(MM.deserialize("<!italic>" + name));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(MM.deserialize("<!italic>" + s));
        meta.lore(l);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        it.setItemMeta(meta);
        return it;
    }

    private Inventory create(AHolder h, int size, String title) {
        Inventory inv = Bukkit.createInventory(h, size, MM.deserialize(title));
        h.inventory = inv;
        ItemStack f = item(plugin.getGuiConfig().filler(), "<gray> ", List.of());
        for (int i = 0; i < size; i++) inv.setItem(i, f);
        return inv;
    }

    private ItemStack back() {
        return item(Material.ARROW, "<yellow>Bumalik", List.of("<gray>Balik sa nakaraang menu."));
    }

    private ItemStack head(Player t, String name, List<String> lore) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) head.getItemMeta();
        sm.setOwningPlayer(t);
        sm.displayName(MM.deserialize("<!italic>" + name));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(MM.deserialize("<!italic>" + s));
        sm.lore(l);
        head.setItemMeta(sm);
        return head;
    }

    private ItemStack jobItem(JobType t, PlayerData d, String footer) {
        JobData j = d.allJobs().get(t);
        int level = j == null ? 1 : j.level;
        double xp = j == null ? 0 : j.xp;
        double earned = j == null ? 0 : j.earned;
        List<String> lore = new ArrayList<>();
        lore.add("<yellow>Level: <white>" + level);
        lore.add("<yellow>XP: <white>" + fmt(xp) + "/" + fmt(plugin.getLevelCalculator().xpToNext(level)));
        lore.add("<yellow>Kinita: <gold>$" + fmt(earned));
        lore.add(d.isActive(t) ? "<green>ACTIVE" : "<red>Hindi active");
        if (!plugin.getGuiConfig().isEnabled(t)) lore.add("<red>Naka-disable ang job");
        if (footer != null) {
            lore.add("");
            lore.add(footer);
        }
        return item(plugin.getGuiConfig().icon(t), "<gold>" + plugin.getGuiConfig().name(t), lore);
    }

    /** Ibinabalik ang online na target. Kung offline na, babalik sa listahan ng players. */
    private Player online(Player admin, UUID uuid) {
        Player t = plugin.getServer().getPlayer(uuid);
        if (t == null) {
            admin.sendMessage(MM.deserialize("<red>Offline na ang player na iyon."));
            openPlayers(admin, 0);
        }
        return t;
    }

    // ---------- Menus ----------

    public void openMain(Player p) {
        if (!allowed(p)) return;
        AHolder h = new AHolder(Type.MAIN, null, null);
        Inventory inv = create(h, 27, "<dark_red>NKJobs Admin");
        inv.setItem(11, item(Material.PLAYER_HEAD, "<gold>Mga Player",
                List.of("<gray>I-edit ang job data ng", "<gray>mga online na player.")));
        inv.setItem(13, item(Material.REDSTONE_TORCH, "<gold>Enable / Disable Jobs",
                List.of("<gray>Buksan o isara ang mga job.")));
        inv.setItem(15, item(Material.BOOK, "<gold>Activity Statistics",
                List.of("<gray>Buod ng aktibidad ng bawat job.")));
        inv.setItem(22, item(Material.BARRIER, "<red>Isara", List.of()));
        p.openInventory(inv);
    }

    public void openPlayers(Player admin, int page) {
        if (!allowed(admin)) return;
        List<Player> online = new ArrayList<>(plugin.getServer().getOnlinePlayers());
        online.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        int per = 45;
        int pages = Math.max(1, (online.size() + per - 1) / per);
        page = Math.max(0, Math.min(page, pages - 1));

        AHolder h = new AHolder(Type.PLAYERS, null, null);
        h.page = page;
        h.pages = pages;
        Inventory inv = create(h, 54, "<dark_red>Mga Player (" + (page + 1) + "/" + pages + ")");

        for (int i = 0; i < per; i++) {
            int idx = page * per + i;
            if (idx >= online.size()) break;
            Player t = online.get(idx);
            PlayerData d = plugin.getPlayerData().get(t.getUniqueId());
            String active = d == null ? "Naglo-load pa" : String.valueOf(d.active().size());
            inv.setItem(i, head(t, "<gold>" + t.getName(),
                    List.of("<yellow>Active jobs: <white>" + active, "", "<yellow>Click para i-edit")));
            h.ids.add(t.getUniqueId().toString());
        }
        if (page > 0) inv.setItem(45, item(Material.ARROW, "<yellow>Nakaraang page", List.of()));
        inv.setItem(49, back());
        if (page < pages - 1) inv.setItem(53, item(Material.ARROW, "<yellow>Susunod na page", List.of()));
        admin.openInventory(inv);
    }

    public void openPlayer(Player admin, UUID uuid) {
        if (!allowed(admin)) return;
        Player t = online(admin, uuid);
        if (t == null) return;
        PlayerData d = plugin.getPlayerData().get(uuid);
        if (d == null) {
            admin.sendMessage(plugin.getMessages().get("data-not-loaded", "player", t.getName()));
            return;
        }
        AHolder h = new AHolder(Type.PLAYER, uuid, null);
        Inventory inv = create(h, 27, "<dark_red>Admin - " + t.getName());

        double total = 0;
        for (JobData j : d.allJobs().values()) total += j.earned;
        inv.setItem(4, head(t, "<gold>" + t.getName(), List.of(
                "<yellow>Active jobs: <white>" + d.active().size(),
                "<yellow>Kabuuang kita: <gold>$" + fmt(total))));

        JobType[] all = JobType.values();
        for (int i = 0; i < all.length && i < JOB_SLOTS.length; i++) {
            inv.setItem(JOB_SLOTS[i], jobItem(all[i], d, "<yellow>Click para i-edit"));
        }
        inv.setItem(22, back());
        inv.setItem(26, item(Material.WRITABLE_BOOK, "<gold>Magbigay ng Quest",
                List.of("<gray>Pumili ng quest para sa player.")));
        admin.openInventory(inv);
    }

    public void openJob(Player admin, UUID uuid, JobType job) {
        if (!allowed(admin)) return;
        Player t = online(admin, uuid);
        if (t == null) return;
        PlayerData d = plugin.getPlayerData().get(uuid);
        if (d == null) {
            admin.sendMessage(plugin.getMessages().get("data-not-loaded", "player", t.getName()));
            return;
        }
        AHolder h = new AHolder(Type.JOB, uuid, job);
        Inventory inv = create(h, 36, "<dark_red>" + t.getName() + " - " + plugin.getGuiConfig().name(job));

        inv.setItem(4, jobItem(job, d, null));
        inv.setItem(10, item(Material.RED_CONCRETE, "<red>-10 Level", List.of("<gray>Ire-reset ang XP sa 0.")));
        inv.setItem(11, item(Material.ORANGE_CONCRETE, "<gold>-1 Level", List.of("<gray>Ire-reset ang XP sa 0.")));
        inv.setItem(12, item(Material.LIME_CONCRETE, "<green>+1 Level", List.of("<gray>Ire-reset ang XP sa 0.")));
        inv.setItem(13, item(Material.GREEN_CONCRETE, "<dark_green>+10 Level", List.of("<gray>Ire-reset ang XP sa 0.")));
        inv.setItem(19, item(Material.RED_STAINED_GLASS_PANE, "<red>-100 XP", List.of()));
        inv.setItem(20, item(Material.LIME_STAINED_GLASS_PANE, "<green>+100 XP", List.of()));
        inv.setItem(21, item(Material.GREEN_STAINED_GLASS_PANE, "<dark_green>+1000 XP",
                List.of("<gray>Puwedeng magbigay ng level reward.")));
        inv.setItem(15, item(Material.OAK_DOOR, "<yellow>Alisin sa job",
                List.of("<gray>Hindi buburahin ang progress.")));
        inv.setItem(16, item(Material.TNT, "<red>RESET ang job",
                List.of("<gray>Level, XP, kita at stats = 0.", "<red>Shift+Click para i-confirm.")));
        inv.setItem(31, back());
        admin.openInventory(inv);
    }

    public void openJobs(Player admin) {
        if (!allowed(admin)) return;
        AHolder h = new AHolder(Type.JOBS, null, null);
        Inventory inv = create(h, 27, "<dark_red>Enable / Disable Jobs");
        JobType[] all = JobType.values();
        for (int i = 0; i < all.length && i < JOB_SLOTS.length; i++) {
            JobType t = all[i];
            boolean on = plugin.getGuiConfig().isEnabled(t);
            inv.setItem(JOB_SLOTS[i], item(plugin.getGuiConfig().icon(t),
                    (on ? "<green>" : "<red>") + plugin.getGuiConfig().name(t),
                    List.of(on ? "<green>ENABLED" : "<red>DISABLED", "", "<yellow>Click para palitan")));
        }
        inv.setItem(22, back());
        admin.openInventory(inv);
    }

    public void openQuests(Player admin, UUID uuid) {
        if (!allowed(admin)) return;
        Player t = online(admin, uuid);
        if (t == null) return;
        AHolder h = new AHolder(Type.QUESTS, uuid, null);
        Inventory inv = create(h, 54, "<dark_red>Quests para kay " + t.getName());
        int i = 0;
        for (QuestDef def : plugin.getQuestManager().allDefs()) {
            if (i >= 45) break;
            inv.setItem(i, item(plugin.getGuiConfig().icon(def.job()), "<gold>" + def.id(), List.of(
                    "<gray>" + def.name(),
                    "<yellow>Type: <white>" + def.type() + " <gray>| <white>" + plugin.getGuiConfig().name(def.job()),
                    "<yellow>Amount: <white>" + def.amount(),
                    "<yellow>Reward: <gold>$" + fmt(def.money()) + " <gray>+ <aqua>" + fmt(def.xp()) + " XP",
                    "",
                    "<yellow>Click para ibigay")));
            h.ids.add(def.id());
            i++;
        }
        inv.setItem(49, back());
        admin.openInventory(inv);
    }

    public void openStats(Player admin) {
        if (!allowed(admin)) return;
        plugin.getPlayerData().autosave(); // i-save muna ang mga online para updated ang resulta
        plugin.getDatabase().supplyAsync(c -> {
            // a[0]=players na may record, a[1]=kabuuang kita, a[2]=kabuuang actions, a[3]=active ngayon
            Map<JobType, double[]> map = new EnumMap<>(JobType.class);
            for (JobType t : JobType.values()) map.put(t, new double[4]);
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT job, COUNT(*), SUM(earned) FROM player_jobs GROUP BY job");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    JobType t = JobType.fromString(rs.getString(1));
                    if (t == null) continue;
                    map.get(t)[0] = rs.getLong(2);
                    map.get(t)[1] = rs.getDouble(3);
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT job, SUM(stat_value) FROM job_stats GROUP BY job");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    JobType t = JobType.fromString(rs.getString(1));
                    if (t == null) continue;
                    map.get(t)[2] = rs.getDouble(2);
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT job, COUNT(*) FROM active_jobs GROUP BY job");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    JobType t = JobType.fromString(rs.getString(1));
                    if (t == null) continue;
                    map.get(t)[3] = rs.getLong(2);
                }
            }
            return map;
        }, null).thenAccept(map -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!admin.isOnline()) return;
            if (map == null) {
                admin.sendMessage(MM.deserialize("<red>May error sa database, tingnan ang console."));
                return;
            }
            AHolder h = new AHolder(Type.STATS, null, null);
            Inventory inv = create(h, 27, "<dark_red>Activity Statistics");
            JobType[] all = JobType.values();
            for (int i = 0; i < all.length && i < JOB_SLOTS.length; i++) {
                double[] a = map.get(all[i]);
                inv.setItem(JOB_SLOTS[i], item(plugin.getGuiConfig().icon(all[i]),
                        "<gold>" + plugin.getGuiConfig().name(all[i]), List.of(
                                "<yellow>Active ngayon: <white>" + (long) a[3],
                                "<yellow>Players na may record: <white>" + (long) a[0],
                                "<yellow>Kabuuang kita: <gold>$" + fmt(a[1]),
                                "<yellow>Kabuuang actions: <white>" + (long) a[2])));
            }
            inv.setItem(22, back());
            admin.openInventory(inv);
        }));
    }

    // ---------- Actions ----------

    private void changeLevel(Player admin, Player t, PlayerData d, JobType job, int delta) {
        JobData j = d.job(job);
        int lvl = Math.max(1, Math.min(plugin.getLevelCalculator().maxLevel(), j.level + delta));
        j.level = lvl;
        j.xp = 0;
        d.setDirty(true);
        audit(admin, "gui-setlevel", t.getName(), job.key() + " " + lvl);
    }

    private void changeXp(Player admin, Player t, JobType job, double delta) {
        plugin.getJobManager().addXp(t, job, delta);
        audit(admin, "gui-addxp", t.getName(), job.key() + " " + fmt(delta));
    }

    private void deactivate(Player admin, Player t, PlayerData d, JobType job) {
        d.active().remove(job);
        d.setDirty(true);
        audit(admin, "gui-removejob", t.getName(), job.key());
    }

    private void resetJob(Player admin, Player t, PlayerData d, JobType job) {
        JobData j = d.job(job);
        j.level = 1;
        j.xp = 0;
        j.earned = 0;
        j.stats.clear();
        final String id = t.getUniqueId().toString();
        plugin.getDatabase().runAsync(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM job_stats WHERE uuid = ? AND job = ?")) {
                ps.setString(1, id);
                ps.setString(2, job.key());
                ps.executeUpdate();
            }
        });
        d.setDirty(true);
        plugin.getPlayerData().save(d);
        audit(admin, "gui-reset", t.getName(), job.key());
    }

    // ---------- Events ----------

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof AHolder h)) return;
        e.setCancelled(true); // bawal kumuha o maglipat ng items
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory clicked = e.getClickedInventory();
        if (clicked == null || !clicked.equals(e.getView().getTopInventory())) return;
        if (!allowed(p)) return; // permission check sa bawat click
        int slot = e.getSlot();

        switch (h.type) {
            case MAIN -> {
                if (slot == 11) openPlayers(p, 0);
                else if (slot == 13) openJobs(p);
                else if (slot == 15) openStats(p);
                else if (slot == 22) p.closeInventory();
            }
            case PLAYERS -> {
                if (slot == 49) openMain(p);
                else if (slot == 45 && h.page > 0) openPlayers(p, h.page - 1);
                else if (slot == 53 && h.page < h.pages - 1) openPlayers(p, h.page + 1);
                else if (slot >= 0 && slot < 45 && slot < h.ids.size()) {
                    try {
                        openPlayer(p, UUID.fromString(h.ids.get(slot)));
                    } catch (IllegalArgumentException ignored) { }
                }
            }
            case PLAYER -> {
                if (slot == 22) {
                    openPlayers(p, 0);
                } else if (slot == 26) {
                    openQuests(p, h.target);
                } else {
                    for (int i = 0; i < JOB_SLOTS.length && i < JobType.values().length; i++) {
                        if (JOB_SLOTS[i] == slot) {
                            openJob(p, h.target, JobType.values()[i]);
                            break;
                        }
                    }
                }
            }
            case JOB -> {
                Player t = online(p, h.target);
                if (t == null) return;
                PlayerData d = plugin.getPlayerData().get(t.getUniqueId());
                if (d == null) {
                    p.sendMessage(plugin.getMessages().get("data-not-loaded", "player", t.getName()));
                    return;
                }
                JobType job = h.job;
                switch (slot) {
                    case 10 -> changeLevel(p, t, d, job, -10);
                    case 11 -> changeLevel(p, t, d, job, -1);
                    case 12 -> changeLevel(p, t, d, job, 1);
                    case 13 -> changeLevel(p, t, d, job, 10);
                    case 19 -> changeXp(p, t, job, -100);
                    case 20 -> changeXp(p, t, job, 100);
                    case 21 -> changeXp(p, t, job, 1000);
                    case 15 -> {
                        if (d.isActive(job)) deactivate(p, t, d, job);
                    }
                    case 16 -> {
                        if (!e.isShiftClick()) {
                                                        p.sendMessage(MM.deserialize("<red>Shift+Click para i-confirm ang reset."));
                            return;
                        }
                        resetJob(p, t, d, job);
                    }
                    case 31 -> {
                        openPlayer(p, h.target);
                        return;
                    }
                    default -> {
                        return;
                    }
                }
                openJob(p, h.target, job); // ina-update agad ang GUI
            }
            case JOBS -> {
                if (slot == 22) {
                    openMain(p);
                    return;
                }
                for (int i = 0; i < JOB_SLOTS.length && i < JobType.values().length; i++) {
                    if (JOB_SLOTS[i] == slot) {
                        JobType t = JobType.values()[i];
                        boolean now = !plugin.getGuiConfig().isEnabled(t);
                        if (plugin.getGuiConfig().setEnabled(t, now)) {
                            audit(p, "gui-" + (now ? "enablejob" : "disablejob"), "-", t.key());
                        } else {
                            p.sendMessage(MM.deserialize("<red>Hindi na-save ang jobs.yml, tingnan ang console."));
                        }
                        openJobs(p);
                        break;
                    }
                }
            }
            case QUESTS -> {
                if (slot == 49) {
                    openPlayer(p, h.target);
                    return;
                }
                if (slot >= 0 && slot < 45 && slot < h.ids.size()) {
                    Player t = online(p, h.target);
                    if (t == null) return;
                    QuestDef def = plugin.getQuestManager().getDef(h.ids.get(slot));
                    if (def == null) return;
                    if (plugin.getQuestManager().give(t, def)) {
                        audit(p, "gui-givequest", t.getName(), def.id());
                        p.sendMessage(plugin.getMessages().get("quest-given", "quest", def.id(), "player", t.getName()));
                    } else {
                        p.sendMessage(plugin.getMessages().get("quest-give-failed", "player", t.getName(), "quest", def.id()));
                    }
                }
            }
            case STATS -> {
                if (slot == 22) openMain(p);
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof AHolder) {
            e.setCancelled(true);
        }
    }
}
