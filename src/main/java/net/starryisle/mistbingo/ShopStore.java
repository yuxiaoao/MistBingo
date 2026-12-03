package net.starryisle.mistbingo;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.block.ShulkerBox;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.plugin.java.JavaPlugin;

/** Persists the shop menus and their offers in shops.yml. */
public final class ShopStore {

    private final JavaPlugin plugin;
    private final File file;
    private YamlConfiguration data = new YamlConfiguration();

    public ShopStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "shops.yml");
    }

    /**
     * Loads the menu structure. The old flat {@code offers:} layout is migrated
     * into a single {@code default} menu on read.
     */
    public Map<String, ShopMenu> loadMenus() {
        data = YamlConfiguration.loadConfiguration(file);
        Map<String, ShopMenu> menus = new LinkedHashMap<>();
        ConfigurationSection menuSection = data.getConfigurationSection("menus");
        if (menuSection != null) {
            for (String id : menuSection.getKeys(false)) {
                String title = menuSection.getString(id + ".title", id);
                Material icon = Material.matchMaterial(
                        menuSection.getString(id + ".icon", "BRICKS"));
                if (icon == null || icon.isAir()) {
                    icon = Material.BRICKS;
                }
                boolean open = menuSection.getBoolean(id + ".open", true);
                ShopMenu menu = new ShopMenu(id, title, icon, open);
                menu.slot(menuSection.getInt(id + ".slot", -1));
                ConfigurationSection offers = menuSection.getConfigurationSection(id + ".offers");
                menu.offers().addAll(readOffers(offers));
                menus.put(id, menu);
            }
        }
        if (menus.isEmpty()) {
            String title = plugin.getConfig().getString("shop.title", "&8商店");
            Material icon = Material.matchMaterial(
                    plugin.getConfig().getString("shop.menu-icon", "BRICKS"));
            if (icon == null || icon.isAir()) {
                icon = Material.BRICKS;
            }
            ShopMenu fallback = new ShopMenu("default", title, icon,
                    data.getBoolean("open", true));
            fallback.offers().addAll(readOffers(data.getConfigurationSection("offers")));
            menus.put(fallback.id(), fallback);
        }
        return menus;
    }

    private List<ShopEntry> readOffers(ConfigurationSection section) {
        List<ShopEntry> entries = new ArrayList<>();
        if (section == null) {
            return entries;
        }
        for (String key : section.getKeys(false)) {
            String encoded = section.getString(key + ".item");
            boolean hasCostItems = section.isList(key + ".cost-items");
            boolean hasAmount = section.isInt(key + ".amount");
            int requestedAmount = Math.max(1, section.getInt(key + ".amount", 1));
            int price = section.getInt(key + ".price", hasCostItems ? 0 : 1);
            List<ItemCost> costs = new ArrayList<>();
            for (Map<?, ?> raw : section.getMapList(key + ".cost-items")) {
                String materialName = String.valueOf(raw.get("material"));
                Object amountValue = raw.get("amount");
                int amount = amountValue instanceof Number number ? number.intValue() : -1;
                Material material = Material.matchMaterial(materialName);
                if (material == null || material.isAir() || amount <= 0) {
                    plugin.getLogger().warning("商品 " + key + " 的物品成本无效，已忽略: "
                            + materialName + " x" + amount);
                    continue;
                }
                costs.add(new ItemCost(material, Math.min(ShopService.MAX_PRICE, amount)));
            }
            ItemStack item;
            try {
                item = ItemCodec.decode(encoded);
            } catch (RuntimeException exception) {
                // Allow hand-written shops.yml entries such as `item: POTATO`
                // instead of forcing admins to paste base64 item data.
                Material material = Material.matchMaterial(String.valueOf(encoded));
                if (material == null || material.isAir()) {
                    plugin.getLogger().warning("商品 " + key + " 的物品数据无法读取，已跳过: "
                            + exception.getMessage());
                    continue;
                }
                int amount = Math.min(ShopService.MAX_PRICE,
                        requestedAmount);
                item = new ItemStack(material, Math.min(material.getMaxStackSize(), amount));
            }
            if (item != null) {
                ConfigurationSection fill = section.getConfigurationSection(key + ".fill");
                applyFill(item, fill);
                int safePrice = Math.min(ShopService.MAX_PRICE, Math.max(0, price));
                if (safePrice <= 0 && costs.isEmpty()) {
                    plugin.getLogger().warning("商品 " + key + " 没有兑换券价格也没有物品成本，已跳过");
                    continue;
                }
                int slot = section.getInt(key + ".slot", -1);
                if (slot < 9 || slot > 44) {
                    slot = -1;
                }
                int quantity = fill != null ? item.getAmount()
                        : (hasAmount ? requestedAmount : item.getAmount());
                int limit = Math.max(-1, section.getInt(key + ".limit", -1));
                entries.add(new ShopEntry(item, safePrice, costs, slot, quantity, limit));
            }
        }
        return entries;
    }

    /** Fills a shulker-box offer with 27 equal stacks, e.g. a full box of oak logs. */
    private void applyFill(ItemStack item, ConfigurationSection fill) {
        if (fill == null || item == null || !item.getType().name().endsWith("SHULKER_BOX")) {
            return;
        }
        Material material = Material.matchMaterial(fill.getString("material", ""));
        if (material == null || material.isAir()) {
            plugin.getLogger().warning("潜影盒商品填充材料无效: " + fill.getString("material"));
            return;
        }
        int amount = Math.min(material.getMaxStackSize(),
                Math.max(1, fill.getInt("amount", 64)));
        if (!(item.getItemMeta() instanceof BlockStateMeta meta)) {
            return;
        }
        BlockState state = meta.getBlockState();
        if (!(state instanceof ShulkerBox box)) {
            return;
        }
        ItemStack content = new ItemStack(material, amount);
        for (int slot = 0; slot < box.getInventory().getSize(); slot++) {
            box.getInventory().setItem(slot, content.clone());
        }
        meta.setBlockState(box);
        item.setItemMeta(meta);
    }

    public void saveMenus(Collection<ShopMenu> menus) {
        data.set("offers", null);
        data.set("menus", null);
        boolean first = true;
        for (ShopMenu menu : menus) {
            String base = "menus." + menu.id();
            data.set(base + ".title", menu.title());
            data.set(base + ".icon", menu.icon().name().toLowerCase(Locale.ROOT));
            data.set(base + ".open", menu.open());
            if (menu.slot() >= 0) {
                data.set(base + ".slot", menu.slot());
            } else {
                data.set(base + ".slot", null);
            }
            int index = 0;
            for (ShopEntry entry : menu.offers()) {
                String path = base + ".offers." + index++;
                data.set(path + ".item", ItemCodec.encode(entry.item()));
                data.set(path + ".price", entry.price());
                if (entry.hasFixedSlot()) {
                    data.set(path + ".slot", entry.slot());
                } else {
                    data.set(path + ".slot", null);
                }
                if (entry.quantity() != entry.item().getAmount()) {
                    data.set(path + ".amount", entry.quantity());
                } else {
                    data.set(path + ".amount", null);
                }
                if (entry.hasLimit()) {
                    data.set(path + ".limit", entry.limit());
                } else {
                    data.set(path + ".limit", null);
                }
                if (entry.hasItemCosts()) {
                    List<Map<String, Object>> costs = new ArrayList<>();
                    for (ItemCost cost : entry.itemCosts()) {
                        costs.add(Map.of("material", cost.material().name(),
                                "amount", cost.amount()));
                    }
                    data.set(path + ".cost-items", costs);
                } else {
                    data.set(path + ".cost-items", null);
                }
            }
            if (first) {
                data.set("open", menu.open());
                first = false;
            }
        }
        flush();
    }

    private void flush() {
        Path target = file.toPath();
        Path temp = target.resolveSibling(file.getName() + ".tmp");
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                plugin.getLogger().warning("无法创建数据目录");
                return;
            }
            Files.writeString(temp, data.saveToString(), StandardCharsets.UTF_8);
            try {
                Files.move(temp, target,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            plugin.getLogger().info("shops.yml 已保存: " + target
                    + " (" + Files.size(target) + " 字节)");
        } catch (Exception exception) {
            try {
                Files.deleteIfExists(temp);
            } catch (Exception ignored) {
                // Best effort cleanup; the original file is still intact.
            }
            plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "保存 shops.yml 失败: " + exception.getMessage(), exception);
        }
    }
}
