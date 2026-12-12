package id.pivo.phone;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PhoneCommand implements CommandExecutor, TabCompleter {
    private final PivoPhone plugin;

    public PhoneCommand(PivoPhone plugin) {
        this.plugin = plugin;
    }

    private void msg(CommandSender s, String text, NamedTextColor color) {
        s.sendMessage(T.t(text, color));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // /hp  -> buka HP
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                msg(sender, "Perintah ini cuma bisa dipakai pemain.", NamedTextColor.RED);
                return true;
            }
            String tier = plugin.items().findTier(p);
            if (tier == null) {
                msg(sender, "[HP] Kamu belum punya HP.", NamedTextColor.RED);
            } else {
                plugin.gui().open(p, tier);
            }
            return true;
        }

        String sub = args[0].toLowerCase();
        if (!sender.hasPermission("pivo.admin")) {
            msg(sender, "Kamu tidak punya izin.", NamedTextColor.RED);
            return true;
        }

        switch (sub) {
            case "give" -> give(sender, args);
            case "uang" -> uang(sender, args);
            case "reload" -> {
                plugin.reload();
                msg(sender, "Config PivoPhone dimuat ulang.", NamedTextColor.GREEN);
            }
            default -> {
                msg(sender, "/hp give <pemain> [tipe]", NamedTextColor.GRAY);
                msg(sender, "/hp uang <give|take|set> <pemain> <jumlah>", NamedTextColor.GRAY);
                msg(sender, "/hp reload", NamedTextColor.GRAY);
            }
        }
        return true;
    }

    private void give(CommandSender sender, String[] args) {
        if (args.length < 2) {
            msg(sender, "Pakai: /hp give <pemain> [tipe]", NamedTextColor.RED);
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            msg(sender, "Pemain tidak online.", NamedTextColor.RED);
            return;
        }
        String tier = args.length >= 3 ? args[2].toLowerCase() : "pivo";
        ItemStack phone = plugin.items().create(tier);
        if (phone == null) {
            msg(sender, "Tipe HP '" + tier + "' tidak ada. Tipe: " + String.join(", ", plugin.items().tierIds()), NamedTextColor.RED);
            return;
        }
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(phone);
        for (ItemStack it : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), it);
        }
        msg(sender, "HP " + tier + " diberikan ke " + target.getName() + ".", NamedTextColor.GREEN);
    }

    private void uang(CommandSender sender, String[] args) {
        if (args.length < 4) {
            msg(sender, "Pakai: /hp uang <give|take|set> <pemain> <jumlah>", NamedTextColor.RED);
            return;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            msg(sender, "Pemain tidak online.", NamedTextColor.RED);
            return;
        }
        long amount;
        try {
            amount = Long.parseLong(args[3]);
        } catch (NumberFormatException e) {
            msg(sender, "Jumlah harus angka.", NamedTextColor.RED);
            return;
        }
        if (amount < 0) {
            msg(sender, "Jumlah tidak boleh negatif.", NamedTextColor.RED);
            return;
        }
        UUID id = target.getUniqueId();
        switch (args[1].toLowerCase()) {
            case "give" -> plugin.store().deposit(id, amount, "Dari admin");
            case "take" -> {
                if (!plugin.store().withdraw(id, amount, "Diambil admin")) {
                    msg(sender, "Saldo pemain tidak cukup.", NamedTextColor.RED);
                    return;
                }
            }
            case "set" -> {
                plugin.store().setBalance(id, amount);
                plugin.store().addHistory(id, "Saldo diatur admin: " + plugin.money(amount));
            }
            default -> {
                msg(sender, "Pilih: give, take, atau set.", NamedTextColor.RED);
                return;
            }
        }
        msg(sender, "Saldo " + target.getName() + " sekarang " + plugin.money(plugin.store().getBalance(id)), NamedTextColor.GREEN);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission("pivo.admin")) {
            return out;
        }
        if (args.length == 1) {
            out.addAll(List.of("give", "uang", "reload"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            out.addAll(plugin.items().tierIds());
        } else if (args.length == 2 && args[0].equalsIgnoreCase("uang")) {
            out.addAll(List.of("give", "take", "set"));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("uang")) {
            Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        }
        String prefix = args[args.length - 1].toLowerCase();
        out.removeIf(s -> !s.toLowerCase().startsWith(prefix));
        return out;
    }
}
