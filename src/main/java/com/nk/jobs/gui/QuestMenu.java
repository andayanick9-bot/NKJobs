package com.nk.jobs.gui;

import com.nk.jobs.NKJobs;
import com.nk.jobs.quest.QuestDef;
import com.nk.jobs.quest.QuestManager;
import com.nk.jobs.quest.QuestProgress;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class QuestMenu implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private static class QHolder implements InventoryHolder {
        final List<String> ids = new ArrayList<>();
        Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final NKJobs plugin;

    public QuestMenu(NKJobs plugin) {
        this.plugin = plugin;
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

    private static String bar(double cur, double max) {
        int total = 20;
        int filled = (int) Math.max(0, Math.min(total, Math.round(cur / Math.max(1, max) * total)));
        return "<green>" + "|".repeat(filled) + "<dark_gray>" + "|".repeat(total - filled);
    }

    private static String left(long expires) {
        if (expires <= 0) return "Walang expiration";
        long s = Math.max(0, (expires - System.currentTimeMillis()) / 1000);
        long d = s / 86400, h = (s % 86400) / 3600, m = (s % 3600) / 60;
        if (d > 0) return d + "d " + h + "h";
        if (h > 0) return h + "h " + m + "m";
        return m + "m";
    }

    private ItemStack questItem(QuestDef def, QuestProgress q) {
        Material mat = q.claimed ? Material.GRAY_DYE
                : q.completed ? Material.EMERALD
                : plugin.getGuiConfig().icon(def.job());
        List<String> lore = new ArrayList<>();
        lore.add("<gray>" + def.type().toUpperCase() + " | " + plugin.getGuiConfig().name(def.job()));
        lore.add("");
        lore.add("<yellow>Progress: <white>" + q.progress + "/" + def.amount());
        lore.add(bar(q.progress, def.amount()));
        lore.add("<yellow>Reward: <gold>$" + String.format(Locale.US, "%.0f", def.money())
                + " <gray>+ <aqua>" + String.format(Locale.US, "%.0f", def.xp()) + " XP");
        lore.add("<yellow>Matatapos sa: <white>" + left(q.expires));
        lore.add("");
        if (q.claimed) lore.add("<gray>Na-claim na");
        else if (q.completed) lore.add("<green>Click para i-claim ang reward!");
        else lore.add("<red>Hindi pa tapos");
        String color = q.claimed ? "<gray>" : q.completed ? "<green>" : "<gold>";
        return item(mat, color + def.name(), lore);
    }

    public void open(Player p) {
        QuestManager qm = plugin.getQuestManager();
        qm.refresh(p);
        Map<String, QuestProgress> map = qm.progressOf(p.getUniqueId());
        if (map == null) {
            p.sendMessage(plugin.getMessages().get("quests-loading"));
            return;
        }
        QHolder h = new QHolder();
        Inventory inv = Bukkit.createInventory(h, 54, MM.deserialize(plugin.getGuiConfig().title("quests")));
        h.inventory = inv;

        ItemStack filler = item(plugin.getGuiConfig().filler(), "<gray> ", List.of());
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, filler);

        List<QuestProgress> list = new ArrayList<>();
        for (QuestProgress q : map.values()) {
            if (qm.getDef(q.questId) != null) list.add(q);
        }
        list.sort(Comparator.comparing((QuestProgress q) -> qm.getDef(q.questId).type())
                .thenComparing(q -> q.questId));

        for (int i = 0; i < list.size() && i < 45; i++) {
            QuestProgress q = list.get(i);
            inv.setItem(i, questItem(qm.getDef(q.questId), q));
            h.ids.add(q.questId);
        }
        if (list.isEmpty()) {
            inv.setItem(22, item(Material.BARRIER, "<red>Wala kang quest",
                    List.of("<gray>Sumali sa isang job para makakuha", "<gray>ng daily at weekly quests.")));
        }
        inv.setItem(49, item(Material.ARROW, "<yellow>Bumalik", List.of("<gray>Balik sa main menu.")));
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof QHolder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory clicked = e.getClickedInventory();
        if (clicked == null || !clicked.equals(e.getView().getTopInventory())) return;
        int slot = e.getSlot();

        if (slot == 49) {
            plugin.getMenuManager().openMain(p);
            return;
        }
        if (slot >= 0 && slot < h.ids.size()) {
            if (plugin.getQuestManager().claim(p, h.ids.get(slot))) {
                open(p); // ina-update agad ang GUI
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof QHolder) {
            e.setCancelled(true);
        }
    }
}
