package net.starryisle.mistbingo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Click-to-buy shop window: the whole shop on pages of 45 items, each showing its
 * price and whether the player can afford it.
 */
public final class ShopGui implements Listener {

    /** Items start on the second row, like the reference layout. */
    private static final int FIRST_SLOT = 9;
    private static final int ENTRY_SLOTS = 36;
    private static final int PREV_SLOT = 45;
    private static final int BALANCE_SLOT = 49;
    private static final int NEXT_SLOT = 50;
    private static final int CLOSE_SLOT = 53;
    private static final long PURCHASE_COOLDOWN_MS = 300L;

    private final MistBingoPlugin plugin;
    private final Map<UUID, Long> lastPurchase = new HashMap<>();

    public ShopGui(MistBingoPlugin plugin) {
        this.plugin = plugin;
    }

    public static final class Holder implements InventoryHolder {
        private int page;
        private String menuId;
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public void open(Player player) {
        open(player, plugin.shop().defaultMenu().id());
    }

    public void open(Player player, String menuId) {
        ShopMenu menu = plugin.shop().menu(menuId);
        if (menu == null) {
            return;
        }
        open(player, menu, 0);
    }

    private void open(Player player, ShopMenu menu, int page) {
        Holder holder = new Holder();
        holder.menuId = menu.id();
        holder.page = Math.max(0, Math.min(page, pages(menu) - 1));

        Inventory inventory = Bukkit.createInventory(holder, 54,
                LegacyComponentSerializer.legacySection().deserialize(
                        ChatColor.translateAlternateColorCodes('&', menu.title())));
        holder.inventory = inventory;
        render(player, inventory, holder);
        player.openInventory(inventory);
    }

    /**
     * Builds the page grid. Fixed slots are honoured on the first page; any
     * offer without a free fixed slot falls back to the next free position.
     */
    private static List<ShopEntry[]> layout(ShopMenu menu) {
        List<ShopEntry[]> pages = new ArrayList<>();
        ShopEntry[] first = new ShopEntry[ENTRY_SLOTS];
        pages.add(first);
        List<ShopEntry> pending = new ArrayList<>();
        for (ShopEntry entry : menu.offers()) {
            if (entry.hasFixedSlot()) {
                int local = entry.slot() - FIRST_SLOT;
                if (local >= 0 && local < ENTRY_SLOTS && first[local] == null) {
                    first[local] = entry;
                    continue;
                }
            }
            pending.add(entry);
        }
        for (ShopEntry entry : pending) {
            boolean placed = false;
            for (ShopEntry[] page : pages) {
                for (int index = 0; index < page.length; index++) {
                    if (page[index] == null) {
                        page[index] = entry;
                        placed = true;
                        break;
                    }
                }
                if (placed) {
                    break;
                }
            }
            if (!placed) {
                ShopEntry[] page = new ShopEntry[ENTRY_SLOTS];
                page[0] = entry;
                pages.add(page);
            }
        }
        return pages;
    }

    private static int pages(ShopMenu menu) {
        return layout(menu).size();
    }

    private void render(Player player, Inventory inventory, Holder holder) {
        ShopMenu menu = plugin.shop().menu(holder.menuId);
        if (menu == null) {
            return;
        }
        List<ShopEntry[]> pages = layout(menu);
        ShopEntry[] entries = pages.get(Math.min(holder.page, pages.size() - 1));
        int balance = plugin.shop().countVouchers(player);

        for (int slot = 0; slot < 54; slot++) {
            inventory.setItem(slot, null);
        }

        for (int index = 0; index < ENTRY_SLOTS; index++) {
            ShopEntry entry = entries[index];
            if (entry == null) {
                continue;
            }
            ItemStack display = entry.item().clone();
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                List<String> lore = new ArrayList<>();
                if (entry.price() > 0) {
                    lore.add("§7价格：§e" + entry.price() + " §7张兑换券");
                }
                if (entry.quantity() != entry.item().getAmount()) {
                    lore.add("§7数量：§f" + entry.quantity());
                }
                for (ItemCost cost : entry.itemCosts()) {
                    int owned = plugin.shop().countMaterial(player, cost.material());
                    lore.add("§7材料：§f" + plugin.names().of(cost.material())
                            + " ×" + cost.amount()
                            + (owned < cost.amount() ? " §c(有 ×" + owned + ")" : ""));
                }
                boolean canVoucher = entry.price() <= 0 || balance >= entry.price();
                boolean canItems = plugin.shop().hasItemCosts(player, entry.itemCosts());
                boolean limitReached = false;
                if (entry.hasLimit()) {
                    int used = plugin.shop().limitUsed(player, menu, entry);
                    lore.add("§7今日限购：§e" + used + "/" + entry.limit());
                    if (used >= entry.limit()) {
                        limitReached = true;
                    }
                }
                if (limitReached) {
                    lore.add("§c今日已售罄");
                } else if (canVoucher && canItems) {
                    lore.add("§a你现在可以兑换");
                } else {
                    if (!canVoucher) {
                        lore.add("§c还差 " + (entry.price() - balance) + " 张券");
                    }
                    if (!canItems) {
                        lore.add("§c材料不足");
                    }
                }
                lore.add("");
                lore.add("§e点击兑换");
                meta.setLore(lore);
                display.setItemMeta(meta);
            }
            inventory.setItem(FIRST_SLOT + index, display);
        }

        int totalPages = pages.size();
        inventory.setItem(BALANCE_SLOT, button(Material.PAPER,
                "§6兑换券：§f" + balance,
                List.of("§7点击商品立即兑换", "§7第 " + (holder.page + 1) + " 页 共 " + totalPages + " 页")));
        inventory.setItem(CLOSE_SLOT, button(Material.BARRIER, "§c关闭商店",
                List.of("§7点击关闭这个界面")));
        if (totalPages > 1) {
            inventory.setItem(PREV_SLOT, button(Material.ARROW, "§6<- 上一页",
                    List.of("§7第 " + (holder.page + 1) + " 页 共 " + totalPages)));
            inventory.setItem(NEXT_SLOT, button(Material.ARROW, "§6下一页 ->",
                    List.of("§7第 " + (holder.page + 1) + " 页 共 " + totalPages)));
        }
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
        if (slot < 0 || slot >= 54) {
            return;
        }
        if (slot == PREV_SLOT) {
            open(player, menu(holder), holder.page - 1);
            return;
        }
        if (slot == NEXT_SLOT) {
            open(player, menu(holder), holder.page + 1);
            return;
        }
        if (slot == CLOSE_SLOT) {
            player.closeInventory();
            return;
        }
        if (slot < FIRST_SLOT || slot >= FIRST_SLOT + ENTRY_SLOTS) {
            return;
        }

        ShopMenu menu = menu(holder);
        if (menu == null) {
            return;
        }
        List<ShopEntry[]> pages = layout(menu);
        if (holder.page < 0 || holder.page >= pages.size()) {
            return;
        }
        ShopEntry entry = pages.get(holder.page)[slot - FIRST_SLOT];
        if (entry == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = lastPurchase.get(player.getUniqueId());
        if (last != null && now - last < PURCHASE_COOLDOWN_MS) {
            return;
        }
        lastPurchase.put(player.getUniqueId(), now);
        if (plugin.shop().purchase(player, menu, entry)) {
            render(player, event.getInventory(), holder);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastPurchase.remove(event.getPlayer().getUniqueId());
    }

    private ShopMenu menu(Holder holder) {
        return plugin.shop().menu(holder.menuId);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    private static ItemStack button(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
