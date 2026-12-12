package id.pivo.phone;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;

public class PhoneListener implements Listener {
    private final PivoPhone plugin;

    public PhoneListener(PivoPhone plugin) {
        this.plugin = plugin;
    }

    // ---------- klik kanan HP ----------

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        String tier = plugin.items().getTier(e.getItem());
        if (tier == null) {
            return;
        }
        // jangan ganggu kalau lagi buka peti/pintu dsb (kecuali sambil jongkok)
        if (a == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                && e.getClickedBlock().getType().isInteractable() && !e.getPlayer().isSneaking()) {
            return;
        }
        e.setCancelled(true);
        plugin.touch(e.getPlayer().getUniqueId());
        plugin.gui().open(e.getPlayer(), tier);
    }

    // ---------- klik di layar HP ----------

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof PhoneHolder h)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) {
            return;
        }
        Inventory clicked = e.getClickedInventory();
        if (clicked == null || !clicked.equals(top)) {
            return;
        }
        plugin.gui().handleClick(p, h, e.getRawSlot());
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder(false) instanceof PhoneHolder) {
            e.setCancelled(true);
        }
    }

    // ---------- input chat untuk pesan / transfer ----------

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        plugin.touch(p.getUniqueId());
        Prompt pr = plugin.prompts().get(p.getUniqueId());
        if (pr == null) {
            return;
        }
        if (pr.expired()) {
            plugin.prompts().remove(p.getUniqueId());
            return;
        }
        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message());
        Bukkit.getScheduler().runTask(plugin, () -> plugin.gui().handlePrompt(p, text));
    }

    // ---------- join / quit ----------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        plugin.touch(id);
        plugin.store().registerPlayer(id, p.getName());

        String starter = plugin.getConfig().getString("starter-phone", "");
        if (!starter.isEmpty() && !plugin.store().hasStarter(id)) {
            ItemStack phone = plugin.items().create(starter);
            if (phone != null) {
                Map<Integer, ItemStack> leftover = p.getInventory().addItem(phone);
                for (ItemStack it : leftover.values()) {
                    p.getWorld().dropItemNaturally(p.getLocation(), it);
                }
                plugin.store().markStarter(id);
                p.sendMessage(T.t("[HP] Kamu dapat HP. Klik kanan untuk membukanya, atau ketik /hp.", NamedTextColor.GREEN));
            }
        }

        int unread = plugin.store().totalUnread(id);
        if (unread > 0) {
            p.sendMessage(T.t("[HP] Kamu punya " + unread + " pesan belum dibaca.", NamedTextColor.YELLOW));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.prompts().remove(e.getPlayer().getUniqueId());
    }

    // ---------- aktivitas buat anti AFK ----------

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (e.hasChangedBlock()) {
            plugin.touch(e.getPlayer().getUniqueId());
        }
    }
}
