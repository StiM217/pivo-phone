package id.pivo.phone;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Set;

/** Bikin dan kenali item HP. */
public class PhoneItems {
    private final PivoPhone plugin;
    private final NamespacedKey tierKey;

    public PhoneItems(PivoPhone plugin) {
        this.plugin = plugin;
        this.tierKey = new NamespacedKey(plugin, "phone_tier");
    }

    public ItemStack create(String tierId) {
        ConfigurationSection t = plugin.getConfig().getConfigurationSection("tiers." + tierId);
        if (t == null) {
            return null;
        }
        Material mat = Material.matchMaterial(t.getString("material", "PAPER"));
        if (mat == null) {
            mat = Material.PAPER;
        }
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(T.t("HP " + t.getString("name", tierId), NamedTextColor.AQUA));
        meta.lore(List.of(T.t("Klik kanan untuk membuka", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(tierKey, PersistentDataType.STRING, tierId);
        item.setItemMeta(meta);
        return item;
    }

    /** Return id tier kalau item ini HP, selain itu null. */
    public String getTier(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(tierKey, PersistentDataType.STRING);
    }

    public boolean hasPhone(Player p) {
        return findTier(p) != null;
    }

    public String findTier(Player p) {
        String t = getTier(p.getInventory().getItemInMainHand());
        if (t != null) {
            return t;
        }
        for (ItemStack it : p.getInventory().getContents()) {
            String x = getTier(it);
            if (x != null) {
                return x;
            }
        }
        return null;
    }

    public Set<String> tierIds() {
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("tiers");
        return s == null ? Set.of() : s.getKeys(false);
    }
}
