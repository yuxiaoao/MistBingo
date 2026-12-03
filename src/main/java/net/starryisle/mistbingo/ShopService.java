package net.starryisle.mistbingo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantRecipe;

/**
 * Shop state and the one place where a purchase actually happens.
 *
 * <p>Both shop windows (the clickable grid and the vanilla trade UI) end up here,
 * so charging, stock checks and messages cannot drift apart.
 */
public final class ShopService {

    /** Upper bound for a shop price; keeps merchant setup from building huge stacks. */
    public static final int MAX_PRICE = 2304;
    /** Vanilla merchant recipes only reliably show one ingredient stack. */
    private static final int MERCHANT_MAX_PRICE = 64;

    private final MistBingoPlugin plugin;
    private final Map<String, ShopMenu> menus = new LinkedHashMap<>();

    public ShopService(MistBingoPlugin plugin) {
        this.plugin = plugin;
    }

    public Collection<ShopMenu> menuList() {
        ensureDefaultMenu();
        return menus.values();
    }

    public Map<String, ShopMenu> menus() {
        ensureDefaultMenu();
        return menus;
    }

    /** Case-insensitive lookup. */
    public ShopMenu menu(String id) {
        if (id == null) {
            return null;
        }
        ShopMenu direct = menus.get(id);
        if (direct != null) {
            return direct;
        }
        for (ShopMenu menu : menus.values()) {
            if (menu.id().equalsIgnoreCase(id)) {
                return menu;
            }
        }
        return null;
    }

    public ShopMenu defaultMenu() {
        ensureDefaultMenu();
        ShopMenu preferred = menus.get("default");
        if (preferred != null) {
            return preferred;
        }
        return menus.values().iterator().next();
    }

    /** Kept for callers that only deal with the default menu. */
    public List<ShopEntry> offers() {
        return defaultMenu().offers();
    }

    public int totalOffers() {
        int total = 0;
        for (ShopMenu menu : menus.values()) {
            total += menu.offers().size();
        }
        return total;
    }

    public boolean isOpen() {
        return defaultMenu().open();
    }

    public boolean toggle(String menuId) {
        ShopMenu menu = menu(menuId);
        if (menu == null) {
            return false;
        }
        menu.open(!menu.open());
        save();
        return menu.open();
    }

    public void reload() {
        menus.clear();
        menus.putAll(plugin.shopStore().loadMenus());
        ensureDefaultMenu();
    }

    private void ensureDefaultMenu() {
        if (!menus.isEmpty()) {
            return;
        }
        String title = plugin.getConfig().getString("shop.title", "&8商店");
        Material icon = Material.matchMaterial(
                plugin.getConfig().getString("shop.menu-icon", "BRICKS"));
        if (icon == null || icon.isAir()) {
            icon = Material.BRICKS;
        }
        menus.put("default", new ShopMenu("default", title, icon, true));
    }

    public void save() {
        plugin.shopStore().saveMenus(menus.values());
    }

    public void replace(String menuId, List<ShopEntry> entries) {
        ShopMenu menu = menu(menuId);
        if (menu == null) {
            return;
        }
        menu.offers().clear();
        for (ShopEntry entry : entries) {
            menu.offers().add(entry.copy());
        }
        save();
    }

    public void add(String menuId, ShopEntry entry) {
        ShopMenu menu = menu(menuId);
        if (menu == null) {
            menu = defaultMenu();
        }
        menu.offers().add(entry);
        save();
    }

    public ShopEntry remove(String menuId, int index) {
        ShopMenu menu = menu(menuId);
        if (menu == null || index < 0 || index >= menu.offers().size()) {
            return null;
        }
        ShopEntry removed = menu.offers().remove(index);
        save();
        return removed;
    }

    public ShopEntry setSlot(String menuId, int index, int slot) {
        ShopMenu menu = menu(menuId);
        if (menu == null || index < 0 || index >= menu.offers().size()) {
            return null;
        }
        ShopEntry updated = menu.offers().get(index).withSlot(slot);
        menu.offers().set(index, updated);
        save();
        return updated;
    }

    /** Changes one offer to voucher payment or item payment. */
    public ShopEntry setPayment(String menuId, int index, int price, List<ItemCost> costs) {
        ShopMenu menu = menu(menuId);
        if (menu == null || index < 0 || index >= menu.offers().size()) {
            return null;
        }
        ShopEntry old = menu.offers().get(index);
        ShopEntry updated = new ShopEntry(old.item().clone(), price,
                new ArrayList<>(costs), old.slot(), old.quantity(), old.limit());
        menu.offers().set(index, updated);
        save();
        return updated;
    }

    /** Sets the daily per-player limit; 0 or below removes the limit. */
    public ShopEntry setLimit(String menuId, int index, int limit) {
        ShopMenu menu = menu(menuId);
        if (menu == null || index < 0 || index >= menu.offers().size()) {
            return null;
        }
        ShopEntry updated = menu.offers().get(index).withLimit(limit);
        menu.offers().set(index, updated);
        save();
        return updated;
    }

    public ShopMenu createMenu(String id, String title, Material icon) {
        if (menus.containsKey(id) || menu(id) != null) {
            return null;
        }
        ShopMenu menu = new ShopMenu(id, title, icon, true);
        menus.put(id, menu);
        save();
        return menu;
    }

    public boolean deleteMenu(String id) {
        ShopMenu menu = menu(id);
        if (menu == null || menus.size() <= 1) {
            return false;
        }
        menus.remove(menu.id());
        save();
        return true;
    }

    /** Opens the category selector. */
    public void open(Player player) {
        plugin.shopMenuGui().open(player);
    }

    /** Opens one category, used by the selector and by {@code /mistshop <menu>}. */
    public void open(Player player, String menuId) {
        ShopMenu menu = menu(menuId);
        if (menu == null) {
            player.sendMessage("§c找不到商店分类: " + menuId);
            return;
        }
        if (!menu.open()) {
            player.sendMessage("§7这个分类当前已关闭。");
            return;
        }
        if (menu.offers().isEmpty()) {
            player.sendMessage("§7这个分类还没有商品，请管理员上架。");
            return;
        }
        if (plugin.settings().shopStyle().equalsIgnoreCase("merchant")) {
            openMerchant(player, menu);
            return;
        }
        plugin.shopGui().open(player, menu.id());
    }

    private void openMerchant(Player player, ShopMenu menu) {
        Merchant merchant = Bukkit.createMerchant(
                LegacyComponentSerializer.legacySection().deserialize(
                        org.bukkit.ChatColor.translateAlternateColorCodes('&', menu.title())));
        List<MerchantRecipe> recipes = new ArrayList<>();
        int skipped = 0;
        for (ShopEntry entry : menu.offers()) {
            if (entry.hasItemCosts()) {
                skipped++;
                continue;
            }
            if (entry.price() > MERCHANT_MAX_PRICE) {
                skipped++;
                continue;
            }
            MerchantRecipe recipe = new MerchantRecipe(entry.item().clone(), 0, 999_999, false);
            for (ItemStack ingredient : plugin.voucher().createStacks(entry.price())) {
                recipe.addIngredient(ingredient);
            }
            recipes.add(recipe);
        }
        if (skipped > 0) {
            plugin.getLogger().warning("[shop] 商人模式跳过 " + skipped
                    + " 件物品兑换商品或价格超过 " + MERCHANT_MAX_PRICE + " 的商品，请改用 gui 模式");
        }
        merchant.setRecipes(recipes);
        player.openMerchant(merchant, true);
    }

    /**
     * Charges the player and hands over the item.
     *
     * @return true when the trade completed
     */
    public boolean purchase(Player player, ShopMenu menu, ShopEntry entry) {
        if (menu == null || !menu.open()) {
            player.sendMessage("§7商店当前已关闭。");
            return false;
        }
        int price = entry.price();
        if (price < 0 || price > MAX_PRICE) {
            plugin.getLogger().warning("[shop] 商品价格超过上限，已拒绝: "
                    + entry.item().getType() + " 价格=" + price);
            player.sendMessage("§c这件商品价格异常，请联系管理员");
            return false;
        }
        Map<Material, Integer> required = requiredItems(entry.itemCosts());
        if (price <= 0 && required.isEmpty()) {
            plugin.getLogger().warning("[shop] 商品没有设置价格或物品成本，已拒绝: "
                    + entry.item().getType());
            player.sendMessage("§c这件商品没有设置兑换条件，请联系管理员");
            return false;
        }

        int have = countVouchers(player);
        Map<Material, Integer> before = new LinkedHashMap<>();
        for (Map.Entry<Material, Integer> cost : required.entrySet()) {
            before.put(cost.getKey(), countMaterial(player, cost.getKey()));
        }
        plugin.debugLog("[shop] " + player.getName() + " 购买 "
                + entry.item().getType() + "×" + entry.quantity()
                + " 价格=" + price + " 物品成本=" + required + " 持有券=" + have);

        if (price > 0 && have < price) {
            player.sendMessage("§c兑换券不足：需要 §e" + price
                    + " §c张，你有 §e" + have + " §c张");
            return false;
        }
        int offerIndex = indexOf(menu, entry);
        if (entry.hasLimit() && offerIndex >= 0) {
            int used = plugin.shopLimits().used(player.getUniqueId(), limitKey(menu, offerIndex));
            if (used >= entry.limit()) {
                player.sendMessage("§c今日限购 §e" + entry.limit() + " §c次，已经买完了");
                return false;
            }
        }
        for (Map.Entry<Material, Integer> cost : required.entrySet()) {
            int owned = before.get(cost.getKey());
            if (owned < cost.getValue()) {
                player.sendMessage("§c材料不足：需要 §e" + plugin.names().of(cost.getKey())
                        + " ×" + cost.getValue() + " §c，你有 §e×" + owned);
                return false;
            }
        }

        Inventory inventory = player.getInventory();
        if (!hasRoomFor(inventory, entry.item(), entry.quantity())) {
            player.sendMessage("§c背包空间不足，请先清理一下");
            return false;
        }

        if (price > 0) {
            takeVouchers(player, price);
        }
        Map<Material, Integer> removedItems = new LinkedHashMap<>();
        if (!required.isEmpty()) {
            for (Map.Entry<Material, Integer> cost : required.entrySet()) {
                int removed = removeMaterial(player, cost.getKey(), cost.getValue());
                if (removed > 0) {
                    removedItems.put(cost.getKey(), removed);
                }
                if (removed < cost.getValue()) {
                    if (price > 0) {
                        refundVouchers(player, price);
                    }
                    refundItems(player, removedItems);
                    player.sendMessage("§c材料扣除失败，交易已取消（已退回）");
                    return false;
                }
            }
        }

        int after = countVouchers(player);
        boolean paid = price <= 0 || after == have - price;
        if (!paid) {
            // A deduction did not match what the check saw; put the player back
            // where they started instead of handing out a free item.
            plugin.getLogger().severe("[shop] 扣款异常: " + player.getName()
                    + " 券之前=" + have + " 之后=" + after
                    + " 价格=" + price + " 物品成本=" + required
                    + " 实际扣除=" + removedItems + "，已退款并中止交易");
            if (price > 0) {
                refundVouchers(player, price);
            }
            refundItems(player, removedItems);
            player.sendMessage("§c交易异常，已取消（材料/券已退回，请联系管理员）");
            return false;
        }

        giveItems(player, entry.item(), entry.quantity());

        if (entry.hasLimit() && offerIndex >= 0) {
            plugin.shopLimits().add(player.getUniqueId(), limitKey(menu, offerIndex));
        }

        List<String> paidParts = new ArrayList<>();
        if (price > 0) {
            paidParts.add(price + " 券");
        }
        for (Map.Entry<Material, Integer> cost : required.entrySet()) {
            paidParts.add(plugin.names().of(cost.getKey()) + " ×" + cost.getValue());
        }
        player.sendMessage("§a兑换成功：§f" + entry.item().getType() + " ×"
                + entry.quantity() + " §7(-" + String.join(" + ", paidParts) + ")");
        return true;
    }

    /** True when the player carries every item required by this offer. */
    public boolean hasItemCosts(Player player, List<ItemCost> costs) {
        for (Map.Entry<Material, Integer> cost : requiredItems(costs).entrySet()) {
            if (countMaterial(player, cost.getKey()) < cost.getValue()) {
                return false;
            }
        }
        return true;
    }

    private static Map<Material, Integer> requiredItems(List<ItemCost> costs) {
        Map<Material, Integer> required = new LinkedHashMap<>();
        for (ItemCost cost : costs) {
            required.merge(cost.material(), cost.amount(), Integer::sum);
        }
        return required;
    }

    public int limitUsed(Player player, ShopMenu menu, ShopEntry entry) {
        int index = indexOf(menu, entry);
        if (index < 0 || !entry.hasLimit()) {
            return 0;
        }
        return plugin.shopLimits().used(player.getUniqueId(), limitKey(menu, index));
    }

    private static int indexOf(ShopMenu menu, ShopEntry entry) {
        for (int i = 0; i < menu.offers().size(); i++) {
            if (menu.offers().get(i) == entry) {
                return i;
            }
        }
        return menu.offers().indexOf(entry);
    }

    private static String limitKey(ShopMenu menu, int index) {
        return menu.id() + ":" + index;
    }

    public int countMaterial(Player player, Material material) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && stack.getType() == material) {
                count += stack.getAmount();
            }
        }
        return count;
    }

    /** Removes up to amount of one material and returns the amount actually removed. */
    private int removeMaterial(Player player, Material material, int amount) {
        int left = amount;
        int maxStack = Math.max(1, material.getMaxStackSize());
        while (left > 0) {
            int chunk = Math.min(maxStack, left);
            Map<Integer, ItemStack> leftover = player.getInventory()
                    .removeItem(new ItemStack(material, chunk));
            int notRemoved = leftover.values().stream().mapToInt(ItemStack::getAmount).sum();
            int removed = chunk - notRemoved;
            left -= removed;
            if (removed <= 0) {
                break;
            }
        }
        return amount - left;
    }

    private void refundItems(Player player, Map<Material, Integer> required) {
        for (Map.Entry<Material, Integer> cost : required.entrySet()) {
            int remaining = cost.getValue();
            int maxStack = Math.max(1, cost.getKey().getMaxStackSize());
            while (remaining > 0) {
                int amount = Math.min(maxStack, remaining);
                remaining -= amount;
                Map<Integer, ItemStack> leftover = player.getInventory()
                        .addItem(new ItemStack(cost.getKey(), amount));
                for (ItemStack dropped : leftover.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), dropped);
                }
            }
        }
    }

    public int countVouchers(Player player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (plugin.voucher().isVoucher(stack)) {
                count += stack.getAmount();
            }
        }
        return count;
    }

    private void takeVouchers(Player player, int amount) {
        int remaining = amount;
        ItemStack[] contents = player.getInventory().getContents();
        for (int index = 0; index < contents.length && remaining > 0; index++) {
            ItemStack stack = contents[index];
            if (stack == null || !plugin.voucher().isVoucher(stack)) {
                continue;
            }
            int take = Math.min(stack.getAmount(), remaining);
            stack.setAmount(stack.getAmount() - take);
            remaining -= take;
            if (stack.getAmount() <= 0) {
                contents[index] = null;
            }
        }
        player.getInventory().setContents(contents);
    }

    private void refundVouchers(Player player, int amount) {
        for (ItemStack stack : plugin.voucher().createStacks(amount)) {
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(stack);
            for (ItemStack dropped : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), dropped);
            }
        }
    }

    private static void giveItems(Player player, ItemStack item, int quantity) {
        int remaining = quantity;
        int maxStack = Math.max(1, item.getMaxStackSize());
        while (remaining > 0) {
            int amount = Math.min(maxStack, remaining);
            remaining -= amount;
            ItemStack give = item.clone();
            give.setAmount(amount);
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(give);
            for (ItemStack dropped : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), dropped);
            }
        }
    }

    private static boolean hasRoomFor(Inventory inventory, ItemStack item, int quantity) {
        int capacity = 0;
        int maxStack = Math.max(1, item.getMaxStackSize());
        for (ItemStack stack : inventory.getStorageContents()) {
            if (stack == null) {
                capacity += maxStack;
            } else if (stack.isSimilar(item)) {
                capacity += Math.max(0, maxStack - stack.getAmount());
            }
            if (capacity >= quantity) {
                return true;
            }
        }
        return capacity >= quantity;
    }
}
