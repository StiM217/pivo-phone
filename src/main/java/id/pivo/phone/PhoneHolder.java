package id.pivo.phone;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;

/** Penanda bahwa sebuah inventory adalah layar HP. */
public class PhoneHolder implements InventoryHolder {
    public enum Screen { HOME, CALC, CONTACTS, BANK }

    private final Screen screen;
    private final String tier;
    private final String purpose;
    private final int page;
    private final Map<Integer, String> actions = new HashMap<>();
    private Inventory inventory;

    public PhoneHolder(Screen screen, String tier, String purpose, int page) {
        this.screen = screen;
        this.tier = tier;
        this.purpose = purpose;
        this.page = page;
    }

    public Screen screen() {
        return screen;
    }

    public String tier() {
        return tier;
    }

    public String purpose() {
        return purpose;
    }

    public int page() {
        return page;
    }

    public void bind(int slot, String action) {
        actions.put(slot, action);
    }

    public String action(int slot) {
        return actions.get(slot);
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
