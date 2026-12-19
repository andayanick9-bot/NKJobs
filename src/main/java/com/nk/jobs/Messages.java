package com.nk.jobs;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

public class Messages {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final NKJobs plugin;
    private FileConfiguration cfg;

    public Messages(NKJobs plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File f = new File(plugin.getDataFolder(), "messages.yml");
        if (!f.exists()) plugin.saveResource("messages.yml", false);
        cfg = YamlConfiguration.loadConfiguration(f);
    }

    /** pairs ay: pangalan ng placeholder, halaga, pangalan, halaga... */
    public Component get(String key, String... pairs) {
        String raw = cfg.getString(key, "<red>Missing message: " + key);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            raw = raw.replace("{" + pairs[i] + "}", pairs[i + 1]);
        }
        return MM.deserialize(cfg.getString("prefix", "") + raw);
    }

    /** Walang prefix (para sa mga linya ng usage). */
    public Component raw(String key) {
        return MM.deserialize(cfg.getString(key, "<red>Missing message: " + key));
    }
}
