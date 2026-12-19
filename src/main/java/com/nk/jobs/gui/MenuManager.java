package com.nk.jobs.gui;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.data.JobData;
import com.nk.jobs.data.PlayerData;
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
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MenuManager implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int[] JOB_SLOTS = {10, 11, 12, 13, 14, 15, 16};

    private final NKJobs plugin;

    public MenuManager(NKJobs plugin) {
        this.plugin = plugin;
    }

    // ---------- Helpers ----------

    private PlayerData data(Player p) {
        PlayerData d = plugin.getPlayerData().get(p.getUniqueId());
        if (d == null) {
            p.sendMessage(MM.deserialize("<red>Naglo-load pa ang data mo, subukan ulit mamaya."));
        }
        return d;
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private static String bar(double cur, double max) {
        int total = 20;
        int filled = (int) Math.max(0, Math.min(total, Math.round(cur / Math.max(1, max) * total)));
        return "<green>" + "|".repeat(filled) + "<dark_gray>" + "|".repeat(total - filled);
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

    private void fill(Inventory inv) {
        ItemStack f = item(plugin.getGuiConfig().filler(), "<gray> ", List.of());
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, f);
    }

    private ItemStack back() {
        return item(Material.ARROW, "<yellow>Bumalik", List.of("<gray>Balik sa nakaraang menu."));
    }

    private JobData view(PlayerData d, JobType t) {
        JobData j = d.allJobs().get(t);
        return j == null ? new JobData() : j;
    }

    private long totalActions(JobData j) {
        long sum = 0;
        for (long v : j.stats.values()) sum += v;
        return sum;
    }

    private ItemStack jobIcon(PlayerData d, JobType t, boolean extended, List<String> footer) {
        GuiConfig g = plugin.getGuiConfig();
        JobData j = view(d, t);
        double need = plugin.getLevelCalculator().xpToNext(j.level);

        List<String> lore = new ArrayList<>();
        lore.add("<gray>" + g.description(t));
        lore.add("");
        lore.add("<yellow>Level: <white>" + j.level);
        lore.add("<yellow>XP: <white>" + fmt(j.xp) + "/" + fmt(need));
        lore.add(bar(j.xp, need));
        lore.add("<yellow>Kinita: <gold>$" + fmt(j.earned));
        lore.add("<yellow>Total actions: <white>" + totalActions(j));
        if (extended && !j.stats.isEmpty()) {
            lore.add("");
            lore.add("<yellow>Top stats:");
            j.stats.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .limit(5)
                    .forEach(en -> lore.add("<gray> - " + en.getKey().replace('_', ' ')
                            + ": <white>" + en.getValue()));
        }
        lore.add("");
        lore.add(d.isActive(t) ? "<green>ACTIVE" : "<red>Hindi ka sumasali");
        lore.addAll(footer);
        return item(g.icon(t), "<gold>" + g.name(t), lore);
    }

    private JobType jobAt(List<JobType> list, int slot) {
        for (int i = 0; i < list.size() && i < JOB_SLOTS.length; i++) {
            if (JOB_SLOTS[i] == slot) return list.get(i);
        }
        return null;
    }

    private Inventory create(MenuHolder h, String titleKey) {
        Inventory inv = Bukkit.createInventory(h, 27, MM.deserialize(plugin.getGuiConfig().title(titleKey)));
        h.setInventory(inv);
        fill(inv);
        return inv;
    }

    // ---------- Menus ----------

    public void openMain(Player p) {
        if (data(p) == null) return;
        Inventory inv = create(new MenuHolder(MenuHolder.Type.MAIN, null, false), "main");
        inv.setItem(11, item(Material.BOOK, "<gold>All Jobs",
                List.of("<gray>Tingnan at sumali sa mga jobs.")));
        inv.setItem(13, item(Material.CHEST, "<gold>My Active Jobs",
                List.of("<gray>Ang mga job na sinalihan mo.")));
        inv.setItem(15, item(Material.WRITABLE_BOOK, "<gold>Job Statistics",
                List.of("<gray>Level, kita, at stats mo.")));
                inv.setItem(22, item(Material.GOLD_BLOCK, "<gold>Leaderboards",
                List.of("<gray>Ang pinakamataas na players.")));
                inv.setItem(20, item(Material.WRITABLE_BOOK, "<gold>Job Quests",
                List.of("<gray>Daily at weekly quests.")));
        p.openInventory(inv);
    }

    public void openAllJobs(Player p) {
        PlayerData d = data(p);
        if (d == null) return;
        Inventory inv = create(new MenuHolder(MenuHolder.Type.ALL_JOBS, null, false), "all-jobs");
        List<JobType> list = plugin.getGuiConfig().enabledJobs();
        for (int i = 0; i < list.size() && i < JOB_SLOTS.length; i++) {
            JobType t = list.get(i);
            String action = d.isActive(t)
                    ? "<yellow>Click: umalis <gray>| <yellow>Right-click: info"
                    : "<yellow>Click: sumali <gray>| <yellow>Right-click: info";
            inv.setItem(JOB_SLOTS[i], jobIcon(d, t, false, List.of(action)));
        }
        inv.setItem(22, back());
        p.openInventory(inv);
    }

    public void openActive(Player p) {
        PlayerData d = data(p);
        if (d == null) return;
        Inventory inv = create(new MenuHolder(MenuHolder.Type.ACTIVE_JOBS, null, false), "active-jobs");
        List<JobType> list = new ArrayList<>(d.active());
        if (list.isEmpty()) {
            inv.setItem(13, item(Material.BARRIER, "<red>Wala kang active job",
                    List.of("<gray>Pumunta sa All Jobs para sumali.")));
        }
        for (int i = 0; i < list.size() && i < JOB_SLOTS.length; i++) {
            inv.setItem(JOB_SLOTS[i], jobIcon(d, list.get(i), false, List.of("<yellow>Click: tingnan ang info")));
        }
        inv.setItem(22, back());
        p.openInventory(inv);
    }

    public void openStats(Player p) {
        PlayerData d = data(p);
        if (d == null) return;
        Inventory inv = create(new MenuHolder(MenuHolder.Type.STATS, null, false), "stats");

        double earned = 0;
        long actions = 0;
        for (JobData j : d.allJobs().values()) {
            earned += j.earned;
            actions += totalActions(j);
        }
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) head.getItemMeta();
        sm.setOwningPlayer(p);
        sm.displayName(MM.deserialize("<!italic><gold>" + p.getName()));
        sm.lore(List.of(
                MM.deserialize("<!italic><yellow>Kabuuang kita: <gold>$" + fmt(earned)),
                MM.deserialize("<!italic><yellow>Kabuuang actions: <white>" + actions),
                MM.deserialize("<!italic><yellow>Active jobs: <white>" + d.active().size()
                        + "/" + plugin.getConfig().getInt("max-active-jobs", 2))));
        head.setItemMeta(sm);
        inv.setItem(4, head);

        List<JobType> list = plugin.getGuiConfig().enabledJobs();
        for (int i = 0; i < list.size() && i < JOB_SLOTS.length; i++) {
            inv.setItem(JOB_SLOTS[i], jobIcon(d, list.get(i), true, List.of()));
        }
        inv.setItem(22, back());
        p.openInventory(inv);
    }

    public void openJobInfo(Player p, JobType t) {
        PlayerData d = data(p);
        if (d == null) return;
        if (!plugin.getGuiConfig().isEnabled(t)) {
            p.sendMessage(MM.deserialize("<red>Naka-disable ang job na ito."));
            return;
        }
        Inventory inv = create(new MenuHolder(MenuHolder.Type.JOB_INFO, t, false), "job-info");
        inv.setItem(13, jobIcon(d, t, true, List.of()));
        if (d.isActive(t)) {
            inv.setItem(15, item(Material.RED_CONCRETE, "<red>Umalis sa job", List.of("<gray>Mase-save ang progress mo.")));
        } else {
            inv.setItem(15, item(Material.LIME_CONCRETE, "<green>Sumali sa job", List.of("<gray>May kumpirmasyon bago sumali.")));
        }
        inv.setItem(22, back());
        p.openInventory(inv);
    }

    public void openConfirm(Player p, JobType t, boolean joining) {
        PlayerData d = data(p);
        if (d == null) return;
        Inventory inv = create(new MenuHolder(MenuHolder.Type.CONFIRM, t, joining), "confirm");
        String name = plugin.getGuiConfig().name(t);
        inv.setItem(11, item(Material.LIME_CONCRETE, "<green>Kumpirmahin",
                List.of(joining ? "<gray>Sasali ka bilang <yellow>" + name : "<gray>Aalis ka sa <yellow>" + name)));
        inv.setItem(13, jobIcon(d, t, false, List.of()));
        inv.setItem(15, item(Material.RED_CONCRETE, "<red>Kanselahin", List.of("<gray>Walang mababago.")));
        p.openInventory(inv);
    }

    // ---------- Events ----------

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MenuHolder h)) return;
        e.setCancelled(true); // bawal kumuha o maglipat ng items
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory clicked = e.getClickedInventory();
        if (clicked == null || !clicked.equals(e.getView().getTopInventory())) return;
        int slot = e.getSlot();

        switch (h.type()) {
            case MAIN -> {
                if (slot == 11) openAllJobs(p);
                else if (slot == 13) openActive(p);
                else if (slot == 15) openStats(p);
                else if (slot == 22) plugin.getLeaderboardMenu().openCategories(p);
                else if (slot == 20) plugin.getQuestMenu().open(p);
            }
            case ALL_JOBS -> {
                if (slot == 22) {
                    openMain(p);
                    return;
                }
                JobType t = jobAt(plugin.getGuiConfig().enabledJobs(), slot);
                if (t == null) return;
                PlayerData d = data(p);
                if (d == null) return;
                if (e.isRightClick()) openJobInfo(p, t);
                else openConfirm(p, t, !d.isActive(t));
            }
            case ACTIVE_JOBS -> {
                if (slot == 22) {
                    openMain(p);
                    return;
                }
                PlayerData d = data(p);
                if (d == null) return;
                JobType t = jobAt(new ArrayList<>(d.active()), slot);
                if (t != null) openJobInfo(p, t);
            }
            case STATS -> {
                if (slot == 22) openMain(p);
            }
            case JOB_INFO -> {
                if (slot == 22) {
                    openAllJobs(p);
                } else if (slot == 15) {
                    PlayerData d = data(p);
                    if (d != null) openConfirm(p, h.job(), !d.isActive(h.job()));
                }
            }
            case CONFIRM -> {
                if (slot == 11) {
                    if (h.joining()) plugin.getJobManager().join(p, h.job());
                    else plugin.getJobManager().leave(p, h.job());
                    openAllJobs(p); // ina-update agad ang GUI
                } else if (slot == 15) {
                    openAllJobs(p);
                }
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            e.setCancelled(true);
        }
    }
}
