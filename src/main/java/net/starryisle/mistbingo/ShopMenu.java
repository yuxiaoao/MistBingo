package net.starryisle.mistbingo;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;

/** One shop category shown as a button in the main shop menu. */
public final class ShopMenu {

    private final String id;
    private String title;
    private Material icon;
    private boolean open;
    private int slot = -1;
    private final List<ShopEntry> offers = new ArrayList<>();

    public ShopMenu(String id, String title, Material icon, boolean open) {
        this.id = id;
        this.title = title;
        this.icon = icon;
        this.open = open;
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public void title(String title) {
        this.title = title;
    }

    public Material icon() {
        return icon;
    }

    public void icon(Material icon) {
        this.icon = icon;
    }

    public boolean open() {
        return open;
    }

    public void open(boolean open) {
        this.open = open;
    }

    /** Main-menu slot, or -1 to place after the other categories. */
    public int slot() {
        return slot;
    }

    public void slot(int slot) {
        this.slot = slot;
    }

    public List<ShopEntry> offers() {
        return offers;
    }

    public int offerCount() {
        return offers.size();
    }
}
