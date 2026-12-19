package com.nk.jobs;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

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
        InputStream in = plugin.getResource("messages.yml");
        if (in != null) {
            cfg.setDefaults(YamlConfiguration.loadConfiguration(
                    new InputStreamReader(in, StandardCharsets.UTF_8)));
        }
    }

    private String str(String key, String fallback) {
        String s = cfg.getString(key);
        return s == null ? fallback : s;
    }

    /** pairs ay: pangalan ng placeholder, halaga, pangalan, halaga... */
    public Component get(String key, String... pairs) {
        String raw = str(key, "<red>Missing message: " + key);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            raw = raw.replace("{" + pairs[i] + "}", pairs[i + 1]);
        }
        return MM.deserialize(str("prefix", "") + raw);
    }

    /** Walang prefix (para sa mga linya ng usage). */
    public Component raw(String key) {
        return MM.deserialize(str(key, "<red>Missing message: " + key));
    }
}
