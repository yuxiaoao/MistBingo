package net.starryisle.mistbingo;

import org.bukkit.Material;

/** One physical item required by a shop offer. */
public record ItemCost(Material material, int amount) {

    public ItemCost {
        if (material == null || material.isAir()) {
            throw new IllegalArgumentException("material");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("amount");
        }
    }
}
