package net.starryisle.mistbingo;

import java.util.ArrayList;
import java.util.List;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** First shop screen: one button per category. */
public final class ShopMenuGui implements Listener {

    private static final int FIRST_SLOT = 9;
    private static final int MENU_SLOTS = 36;
    private static final int CLOSE_SLOT = 49;

    private final MistBingoPlugin plugin;

    public ShopMenuGui(MistBingoPlugin plugin) {
        this.plugin = plugin;
    }

    public static final class Holder implements InventoryHolder {
        private Inventory inventory;
        private final java.util.Map<Integer, String> slotMenu = new java.util.HashMap<>();

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public void open(Player player) {
        Holder holder = new Holder();
        String configured = color(plugin.getConfig().getString("shop.menu-title", "&8商店"));
        Inventory inventory = Bukkit.createInventory(holder, 54,
                LegacyComponentSerializer.legacySection().deserialize(configured));
        holder.inventory = inventory;

        List<ShopMenu> menus = new ArrayList<>(plugin.shop().menuList());
        java.util.Set<Integer> used = new java.util.HashSet<>();
        used.add(4);
        used.add(CLOSE_SLOT);
        int nextAuto = FIRST_SLOT;
        for (ShopMenu menu : menus) {
            int slot = menu.slot();
            if (slot < 0 || slot >= 54 || used.contains(slot)) {
                while (nextAuto < 54 && used.contains(nextAuto)) {
                    nextAuto++;
                }
                slot = nextAuto < 54 ? nextAuto : -1;
            }
            if (slot < 0) {
                break;
            }
            used.add(slot);
            holder.slotMenu.put(slot, menu.id());
            ItemStack button = new ItemStack(menu.icon());
            ItemMeta meta = button.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(color(menu.title()));
                List<String> lore = new ArrayList<>();
                lore.add("§7商品：§f" + menu.offerCount() + " §7件");
                lore.add(menu.open() ? "§a点击进入" : "§c当前已关闭");
                meta.setLore(lore);
                button.setItemMeta(meta);
            }
            inventory.setItem(slot, button);
        }

        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta closeMeta = close.getItemMeta();
        if (closeMeta != null) {
            closeMeta.setDisplayName("§c关闭商店");
            closeMeta.setLore(List.of("§7点击关闭这个界面"));
            close.setItemMeta(closeMeta);
        }
        inventory.setItem(CLOSE_SLOT, close);

        ItemStack balance = new ItemStack(Material.PAPER);
        ItemMeta balanceMeta = balance.getItemMeta();
        if (balanceMeta != null) {
            balanceMeta.setDisplayName("§6兑换券：§f" + plugin.shop().countVouchers(player));
            balanceMeta.setLore(List.of("§7选择分类后进入商品页"));
            balance.setItemMeta(balanceMeta);
        }
        inventory.setItem(4, balance);

        player.openInventory(inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == CLOSE_SLOT) {
            player.closeInventory();
            return;
        }
        if (slot < 0 || slot >= 54) {
            return;
        }
        String menuId = holder.slotMenu.get(slot);
        if (menuId == null) {
            return;
        }
        plugin.shop().open(player, menuId);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    private static Component text(String legacy) {
        return LegacyComponentSerializer.legacySection().deserialize(color(legacy));
    }

    private static String color(String value) {
        return ChatColor.translateAlternateColorCodes('&', value == null ? "" : value);
    }
}
