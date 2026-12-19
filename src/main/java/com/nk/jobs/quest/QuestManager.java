package com.nk.jobs.quest;

import com.nk.jobs.JobType;
import com.nk.jobs.NKJobs;
import com.nk.jobs.data.PlayerData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.File;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class QuestManager implements Listener {

    private record Row(String id, int progress, int completed, int claimed, long expires) { }

    private final NKJobs plugin;
    private final Map<String, QuestDef> defs = new LinkedHashMap<>();
    private final Map<UUID, Map<String, QuestProgress>> cache = new ConcurrentHashMap<>();
    private final Set<UUID> dirty = ConcurrentHashMap.newKeySet();
    private FileConfiguration cfg;

    public QuestManager(NKJobs plugin) {
        this.plugin = plugin;
        reload();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            load(p.getUniqueId());
        }
        // Kada 30 segundo: expiration, bagong quests, at pag-save ng pagbabago
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 200L, 600L);
    }

    // ---------- Config ----------

    public void reload() {
        File f = new File(plugin.getDataFolder(), "quests.yml");
        if (!f.exists()) plugin.saveResource("quests.yml", false);
        cfg = YamlConfiguration.loadConfiguration(f);
        defs.clear();
        ConfigurationSection sec = cfg.getConfigurationSection("quests");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection q = sec.getConfigurationSection(id);
            if (q == null) continue;
            JobType job = JobType.fromString(q.getString("job"));
            if (job == null) {
                plugin.getLogger().warning("quests.yml: hindi kilalang job sa quest '" + id + "'");
                continue;
            }
            String type = q.getString("type", "daily").toLowerCase();
            if (!type.equals("daily") && !type.equals("weekly") && !type.equals("custom")) {
                plugin.getLogger().warning("quests.yml: maling type sa quest '" + id + "'");
                continue;
            }
            Set<String> targets = new HashSet<>();
            for (String t : q.getStringList("targets")) targets.add(t.toUpperCase());
            defs.put(id, new QuestDef(id, job, type, q.getString("name", id), targets,
                    Math.max(1, q.getInt("amount", 1)), q.getDouble("money", 0), q.getDouble("xp", 0)));
        }
    }

    public QuestDef getDef(String id) {
        return defs.get(id);
    }
    public java.util.Collection<QuestDef> allDefs() {
        return defs.values();
    }
    public Map<String, QuestProgress> progressOf(UUID uuid) {
        return cache.get(uuid);
    }

    // ---------- Load / Save ----------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        load(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        dirty.remove(id);
        Map<String, QuestProgress> map = cache.remove(id);
        if (map != null) saveMap(id, map);
    }

    private void load(UUID uuid) {
        plugin.getDatabase().supplyAsync(c -> {
            Map<String, QuestProgress> map = new ConcurrentHashMap<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT quest_id, progress, completed, claimed, expires FROM quest_progress WHERE uuid = ?")) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        QuestProgress q = new QuestProgress(rs.getString(1), rs.getLong(5));
                        q.progress = rs.getInt(2);
                        q.completed = rs.getInt(3) != 0;
                        q.claimed = rs.getInt(4) != 0;
                        map.put(q.questId, q);
                    }
                }
            }
            return map;
        }, null).thenAccept(map -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (map == null) {
                plugin.getLogger().severe("Hindi na-load ang quests ni " + uuid + ".");
                return;
            }
            Player p = plugin.getServer().getPlayer(uuid);
            if (p == null) return;
            cache.put(uuid, map);
            refresh(p);
        }));
    }

    private void save(UUID uuid) {
        Map<String, QuestProgress> map = cache.get(uuid);
        if (map != null) saveMap(uuid, map);
    }

    private void saveMap(UUID uuid, Map<String, QuestProgress> map) {
        final String id = uuid.toString();
        final List<Row> rows = new ArrayList<>();
        for (QuestProgress q : map.values()) {
            rows.add(new Row(q.questId, q.progress, q.completed ? 1 : 0, q.claimed ? 1 : 0, q.expires));
        }
        plugin.getDatabase().runAsync(c -> {
            boolean oldAuto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                try (PreparedStatement del = c.prepareStatement("DELETE FROM quest_progress WHERE uuid = ?")) {
                    del.setString(1, id);
                    del.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO quest_progress (uuid, quest_id, progress, completed, claimed, expires) "
                                + "VALUES (?,?,?,?,?,?)")) {
                    for (Row r : rows) {
                        ps.setString(1, id);
                        ps.setString(2, r.id());
                        ps.setInt(3, r.progress());
                        ps.setInt(4, r.completed());
                        ps.setInt(5, r.claimed());
                        ps.setLong(6, r.expires());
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

    public void saveAll() {
        for (Map.Entry<UUID, Map<String, QuestProgress>> en : cache.entrySet()) {
            saveMap(en.getKey(), en.getValue());
        }
        dirty.clear();
    }

    private void tick() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            refresh(p);
        }
        for (UUID id : new ArrayList<>(dirty)) {
            dirty.remove(id);
            save(id);
        }
    }

    // ---------- Assignment / expiration ----------

    private long expiryFor(String type) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        return switch (type) {
            case "daily" -> today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
            case "weekly" -> today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                    .atStartOfDay(zone).toInstant().toEpochMilli();
            default -> {
                long hours = cfg.getLong("settings.custom-expire-hours", 0);
                yield hours <= 0 ? 0 : System.currentTimeMillis() + hours * 3600000L;
            }
        };
    }

    /** Nag-aalis ng expired quests at nagbibigay ng bago kung kulang. Ibinabalik ang bilang ng bago. */
    public int refresh(Player p) {
        Map<String, QuestProgress> map = cache.get(p.getUniqueId());
        PlayerData d = plugin.getPlayerData().get(p.getUniqueId());
        if (map == null || d == null) return 0;

        long now = System.currentTimeMillis();
        boolean changed = map.values().removeIf(q -> q.expires > 0 && now >= q.expires);
        int added = fill(map, d, "daily", cfg.getInt("settings.daily-count", 2))
                + fill(map, d, "weekly", cfg.getInt("settings.weekly-count", 1));

        if (changed || added > 0) dirty.add(p.getUniqueId());
        if (added > 0) {
            p.sendMessage(plugin.getMessages().get("quest-assigned", "count", String.valueOf(added)));
        }
        return added;
    }

    private int fill(Map<String, QuestProgress> map, PlayerData d, String type, int want) {
        int have = 0;
        for (QuestProgress q : map.values()) {
            QuestDef def = defs.get(q.questId);
            if (def != null && def.type().equals(type)) have++;
        }
        if (have >= want) return 0;

        List<QuestDef> pool = new ArrayList<>();
        for (QuestDef def : defs.values()) {
            if (def.type().equals(type) && d.isActive(def.job())
                    && plugin.getGuiConfig().isEnabled(def.job()) && !map.containsKey(def.id())) {
                pool.add(def);
            }
        }
        Collections.shuffle(pool);
        int added = 0;
        for (QuestDef def : pool) {
            if (have + added >= want) break;
            map.put(def.id(), new QuestProgress(def.id(), expiryFor(type)));
            added++;
        }
        return added;
    }

    /** Para sa admin. False kung may hawak na siyang aktibong kopya ng quest na ito. */
    public boolean give(Player p, QuestDef def) {
        Map<String, QuestProgress> map = cache.get(p.getUniqueId());
        if (map == null) return false;
        QuestProgress existing = map.get(def.id());
        long now = System.currentTimeMillis();
        if (existing != null && (existing.expires == 0 || now < existing.expires)) return false;
        map.put(def.id(), new QuestProgress(def.id(), expiryFor(def.type())));
        save(p.getUniqueId());
        p.sendMessage(plugin.getMessages().get("quest-new", "quest", def.name()));
        return true;
    }

    // ---------- Progress / claim ----------

    /** Tinatawag ng RewardManager sa bawat valid na trabaho. */
    public void record(Player p, JobType job, String key) {
        Map<String, QuestProgress> map = cache.get(p.getUniqueId());
        if (map == null) return;
        long now = System.currentTimeMillis();
        for (QuestProgress q : map.values()) {
            if (q.completed || (q.expires > 0 && now >= q.expires)) continue;
            QuestDef def = defs.get(q.questId);
            if (def == null || def.job() != job || !def.matches(key)) continue;
            q.progress++;
            dirty.add(p.getUniqueId());
            if (q.progress >= def.amount()) {
                q.progress = def.amount();
                q.completed = true;
                p.sendMessage(plugin.getMessages().get("quest-completed", "quest", def.name()));
            }
        }
    }

    public boolean claim(Player p, String questId) {
        Map<String, QuestProgress> map = cache.get(p.getUniqueId());
        PlayerData d = plugin.getPlayerData().get(p.getUniqueId());
        if (map == null || d == null) return false;
        QuestProgress q = map.get(questId);
        QuestDef def = defs.get(questId);
        if (q == null || def == null) return false;
        if (q.expires > 0 && System.currentTimeMillis() >= q.expires) {
            p.sendMessage(plugin.getMessages().get("quest-expired", "quest", def.name()));
            return false;
        }
        if (!q.completed || q.claimed) return false;

        q.claimed = true; // una ito para walang double-claim
        d.job(def.job()).earned += def.money();
        d.setDirty(true);
        plugin.getEconomy().deposit(p, def.money());
        plugin.getJobManager().addXp(p, def.job(), def.xp());
        save(p.getUniqueId());
        p.sendMessage(plugin.getMessages().get("quest-claimed", "quest", def.name(),
                "money", String.format(Locale.US, "%.0f", def.money()),
                "xp", String.format(Locale.US, "%.0f", def.xp())));
        return true;
    }
}
