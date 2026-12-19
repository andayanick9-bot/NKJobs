package com.nk.jobs.gui;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.leaderboard.LeaderboardManager;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class LeaderboardMenu implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private static class LbHolder implements InventoryHolder {
        private final String category; // null = listahan ng categories
        private Inventory inventory;

        LbHolder(String category) {
            this.category = category;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final NKJobs plugin;

    public LeaderboardMenu(NKJobs plugin) {
        this.plugin = plugin;
    }

    // ---------- Text helpers (ginagamit din ng /jobs top) ----------

    public String label(String cat) {
        JobType t = JobType.fromString(cat);
        if (t != null) return "Highest " + plugin.getGuiConfig().name(t) + " Level";
        if (cat.equals("xp")) return "Most Job XP";
        return "Highest Total Job Earnings";
    }

    public String formatValue(String cat, double v) {
        if (JobType.fromString(cat) != null) return "Level " + (int) v;
        if (cat.equals("earnings")) return "$" + String.format(Locale.US, "%.1f", v);
        return String.format(Locale.US, "%.0f", v) + " XP";
    }

    public String name(UUID uuid) {
        String n = Bukkit.getOfflinePlayer(uuid).getName();
        return n == null ? "Unknown" : n;
    }

    // ---------- Item helpers ----------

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

    private Material icon(String cat) {
        JobType t = JobType.fromString(cat);
        if (t != null) return plugin.getGuiConfig().icon(t);
        return cat.equals("xp") ? Material.EXPERIENCE_BOTTLE : Material.GOLD_INGOT;
    }

    // ---------- Menus ----------

    public void openCategories(Player p) {
        LbHolder h = new LbHolder(null);
        Inventory inv = Bukkit.createInventory(h, 27,
                MM.deserialize(plugin.getGuiConfig().title("leaderboards")));
        h.inventory = inv;
        fill(inv);
        List<String> cats = LeaderboardManager.CATEGORIES;
        for (int i = 0; i < cats.size(); i++) {
            String c = cats.get(i);
            inv.setItem(9 + i, item(icon(c), "<gold>" + label(c),
                    List.of("<yellow>Click para makita ang Top 10")));
        }
        inv.setItem(22, back());
        p.openInventory(inv);
    }

    public void openTop(Player p, String cat) {
        plugin.getLeaderboardManager().top(cat).thenAccept(list ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!p.isOnline()) return;
                    LbHolder h = new LbHolder(cat);
                    Inventory inv = Bukkit.createInventory(h, 27,
                            MM.deserialize("<dark_gray>Top 10 - " + label(cat)));
                    h.inventory = inv;
                    fill(inv);

                    if (list.isEmpty()) {
                        inv.setItem(13, item(Material.BARRIER, "<red>Wala pang laman",
                                List.of("<gray>Wala pang nakapag-rank dito.")));
                    }
                    for (int i = 0; i < list.size() && i < 10; i++) {
                        LeaderboardManager.Entry en = list.get(i);
                        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                        SkullMeta sm = (SkullMeta) head.getItemMeta();
                        sm.setOwningPlayer(Bukkit.getOfflinePlayer(en.uuid()));
                        sm.displayName(MM.deserialize("<!italic><gold>#" + (i + 1)
                                + " <white>" + name(en.uuid())));
                        sm.lore(List.of(MM.deserialize("<!italic><yellow>"
                                + formatValue(cat, en.value()))));
                        head.setItemMeta(sm);
                        inv.setItem(9 + i, head);
                    }
                    inv.setItem(22, back());
                    p.openInventory(inv);
                }));
    }

    // ---------- Events ----------

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof LbHolder h)) return;
        e.setCancelled(true); // bawal kumuha ng items
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory clicked = e.getClickedInventory();
        if (clicked == null || !clicked.equals(e.getView().getTopInventory())) return;
        int slot = e.getSlot();

        if (h.category == null) {
            if (slot == 22) {
                plugin.getMenuManager().openMain(p);
                return;
            }
            int idx = slot - 9;
            if (idx >= 0 && idx < LeaderboardManager.CATEGORIES.size()) {
                openTop(p, LeaderboardManager.CATEGORIES.get(idx));
            }
        } else if (slot == 22) {
            openCategories(p);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof LbHolder) {
            e.setCancelled(true);
        }
    }
}
