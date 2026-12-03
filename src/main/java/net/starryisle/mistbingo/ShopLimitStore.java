package net.starryisle.mistbingo;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Tracks how many times each player bought each limited offer today.
 * Stored separately from shops.yml so editing the shop never touches limits.
 */
public final class ShopLimitStore {

    private final JavaPlugin plugin;
    private final File file;
    private YamlConfiguration data = new YamlConfiguration();

    public ShopLimitStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "shop-limits.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    public int used(UUID playerId, String key) {
        String base = "players." + playerId;
        String today = today();
        String savedDate = data.getString(base + ".date");
        if (savedDate == null || !savedDate.equals(today)) {
            data.set(base + ".date", today);
            data.set(base + ".counts", null);
            save();
            return 0;
        }
        return data.getInt(base + ".counts." + safe(key), 0);
    }

    public void add(UUID playerId, String key) {
        int used = used(playerId, key);
        String path = "players." + playerId + ".counts." + safe(key);
        data.set(path, used + 1);
        save();
    }

    private String today() {
        String zoneName = plugin.getConfig().getString("refresh.zone", "Asia/Shanghai");
        try {
            return LocalDate.now(ZoneId.of(zoneName)).toString();
        } catch (RuntimeException exception) {
            return LocalDate.now().toString();
        }
    }

    private static String safe(String key) {
        return key.replace('.', '_');
    }

    private void save() {
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                plugin.getLogger().warning("无法创建数据目录，限购数据未保存");
                return;
            }
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().severe("保存 shop-limits.yml 失败: " + exception.getMessage());
        }
    }
}
