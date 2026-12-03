package net.starryisle.mistbingo;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.inventory.ItemStack;

/**
 * One shop offer: what the player receives, the voucher price, optional
 * physical item costs, an optional fixed slot, and the total quantity handed
 * out (a full shulker box of logs is 27 x 64 = 1728).
 */
public record ShopEntry(ItemStack item, int price, List<ItemCost> itemCosts, int slot, int quantity) {

    public ShopEntry {
        itemCosts = itemCosts == null ? List.of() : List.copyOf(itemCosts);
        if (quantity <= 0) {
            quantity = Math.max(1, item.getAmount());
        }
    }

    public ShopEntry(ItemStack item, int price, List<ItemCost> itemCosts, int slot) {
        this(item, price, itemCosts, slot, item.getAmount());
    }

    public ShopEntry(ItemStack item, int price, List<ItemCost> itemCosts) {
        this(item, price, itemCosts, -1, item.getAmount());
    }

    public ShopEntry(ItemStack item, int price) {
        this(item, price, List.of(), -1, item.getAmount());
    }

    public boolean hasItemCosts() {
        return !itemCosts.isEmpty();
    }

    /** Raw inventory slot 9-44, or -1 for automatic placement. */
    public boolean hasFixedSlot() {
        return slot >= 9 && slot <= 44;
    }

    public ShopEntry withSlot(int newSlot) {
        return new ShopEntry(item.clone(), price, new ArrayList<>(itemCosts), newSlot, quantity);
    }

    public ShopEntry copy() {
        return new ShopEntry(item.clone(), price, new ArrayList<>(itemCosts), slot, quantity);
    }
}
