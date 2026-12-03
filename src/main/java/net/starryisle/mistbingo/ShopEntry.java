package net.starryisle.mistbingo;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.inventory.ItemStack;

/**
 * One shop offer: what the player receives, the voucher price, optional
 * physical item costs, an optional fixed slot, total quantity, and an optional
 * daily per-player purchase limit (-1 = unlimited).
 */
public record ShopEntry(ItemStack item, int price, List<ItemCost> itemCosts, int slot, int quantity, int limit) {

    public ShopEntry {
        itemCosts = itemCosts == null ? List.of() : List.copyOf(itemCosts);
        if (quantity <= 0) {
            quantity = Math.max(1, item.getAmount());
        }
        if (limit <= 0) {
            limit = -1;
        }
    }

    public ShopEntry(ItemStack item, int price, List<ItemCost> itemCosts, int slot, int quantity) {
        this(item, price, itemCosts, slot, quantity, -1);
    }

    public ShopEntry(ItemStack item, int price, List<ItemCost> itemCosts, int slot) {
        this(item, price, itemCosts, slot, item.getAmount(), -1);
    }

    public ShopEntry(ItemStack item, int price, List<ItemCost> itemCosts) {
        this(item, price, itemCosts, -1, item.getAmount(), -1);
    }

    public ShopEntry(ItemStack item, int price) {
        this(item, price, List.of(), -1, item.getAmount(), -1);
    }

    public boolean hasItemCosts() {
        return !itemCosts.isEmpty();
    }

    /** Daily per-player limit, or -1 when unlimited. */
    public boolean hasLimit() {
        return limit > 0;
    }

    /** Raw inventory slot 9-44, or -1 for automatic placement. */
    public boolean hasFixedSlot() {
        return slot >= 9 && slot <= 44;
    }

    public ShopEntry withSlot(int newSlot) {
        return new ShopEntry(item.clone(), price, new ArrayList<>(itemCosts), newSlot, quantity, limit);
    }

    public ShopEntry withLimit(int newLimit) {
        return new ShopEntry(item.clone(), price, new ArrayList<>(itemCosts), slot, quantity, newLimit);
    }

    public ShopEntry copy() {
        return new ShopEntry(item.clone(), price, new ArrayList<>(itemCosts), slot, quantity, limit);
    }
}
