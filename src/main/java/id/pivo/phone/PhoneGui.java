package id.pivo.phone;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.kyori.adventure.text.format.NamedTextColor.AQUA;
import static net.kyori.adventure.text.format.NamedTextColor.GOLD;
import static net.kyori.adventure.text.format.NamedTextColor.GRAY;
import static net.kyori.adventure.text.format.NamedTextColor.GREEN;
import static net.kyori.adventure.text.format.NamedTextColor.RED;
import static net.kyori.adventure.text.format.NamedTextColor.WHITE;
import static net.kyori.adventure.text.format.NamedTextColor.YELLOW;

/** Semua layar HP (home, kalkulator, kontak, bank) dan logika kliknya. */
public class PhoneGui {
    private static final int[] APP_SLOTS = {10, 11, 12, 13, 14, 15, 16};

    // tombol kalkulator: slot dan id-nya
    private static final int[] CALC_SLOTS = {11, 12, 13, 14, 20, 21, 22, 23, 29, 30, 31, 32, 38, 39, 40, 41, 42};
    private static final String[] CALC_KEYS = {"7", "8", "9", "/", "4", "5", "6", "*", "1", "2", "3", "-", "C", "0", ".", "+", "="};

    private final PivoPhone plugin;
    private final Map<UUID, Calc> calcs = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private final Set<UUID> opening = new HashSet<>();

    public PhoneGui(PivoPhone plugin) {
        this.plugin = plugin;
    }

    // =====================================================================
    // Helper
    // =====================================================================

    private ItemStack item(Material m, Component name, List<Component> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(name);
        if (lore != null && !lore.isEmpty()) {
            meta.lore(lore);
        }
        it.setItemMeta(meta);
        return it;
    }

    private ItemStack filler() {
        return item(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "), null);
    }

    private ItemStack backItem() {
        return item(Material.ARROW, T.t("Kembali", YELLOW), null);
    }

    private PhoneHolder create(PhoneHolder.Screen screen, String tier, String purpose, int page, int size, String title) {
        PhoneHolder h = new PhoneHolder(screen, tier, purpose, page);
        Inventory inv = Bukkit.createInventory(h, size, Component.text(title));
        h.setInventory(inv);
        for (int i = 0; i < size; i++) {
            inv.setItem(i, filler());
        }
        return h;
    }

    private long timeoutMs() {
        return Math.max(10L, plugin.getConfig().getLong("prompt-timeout-seconds", 60L)) * 1000L;
    }

    // =====================================================================
    // Buka HP
    // =====================================================================

    public void open(Player p, String tier) {
        int delay = plugin.getConfig().getInt("tiers." + tier + ".delay-ticks", 0);
        if (delay <= 0) {
            openHome(p, tier);
            return;
        }
        if (!opening.add(p.getUniqueId())) {
            return; // lagi proses buka
        }
        String name = plugin.getConfig().getString("tiers." + tier + ".name", tier);
        p.sendActionBar(T.t("Membuka " + name + "...", GRAY));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            opening.remove(p.getUniqueId());
            if (p.isOnline()) {
                openHome(p, tier);
            }
        }, delay);
    }

    public void openHome(Player p, String tier) {
        String tierName = plugin.getConfig().getString("tiers." + tier + ".name", tier);
        PhoneHolder h = create(PhoneHolder.Screen.HOME, tier, "", 0, 27, tierName);
        Inventory inv = h.getInventory();

        List<String> apps = plugin.getConfig().getStringList("tiers." + tier + ".apps");
        int i = 0;
        for (String app : apps) {
            if (i >= APP_SLOTS.length) {
                break;
            }
            ItemStack icon = appIcon(p, app);
            if (icon == null) {
                continue;
            }
            inv.setItem(APP_SLOTS[i], icon);
            h.bind(APP_SLOTS[i], "app:" + app);
            i++;
        }

        long bal = plugin.store().getBalance(p.getUniqueId());
        inv.setItem(22, item(Material.CLOCK, T.t(tierName, GRAY),
                List.of(T.t("Saldo: " + plugin.money(bal), YELLOW))));
        p.openInventory(inv);
    }

    private ItemStack appIcon(Player p, String app) {
        switch (app) {
            case "calc":
                return item(Material.COMPARATOR, T.t("Kalkulator", AQUA), List.of(T.t("Hitung-hitungan", GRAY)));
            case "chat": {
                int unread = plugin.store().totalUnread(p.getUniqueId());
                List<Component> lore = new ArrayList<>();
                lore.add(T.t("Kirim pesan ke pemain lain", GRAY));
                if (unread > 0) {
                    lore.add(T.t("Pesan belum dibaca: " + unread, YELLOW));
                }
                return item(Material.WRITABLE_BOOK, T.t("Pesan", GREEN), lore);
            }
            case "bank":
                return item(Material.GOLD_INGOT, T.t("Bank", GOLD), List.of(T.t("Saldo dan transfer", GRAY)));
            case "camera":
                return item(Material.SPYGLASS, T.t("Kamera", WHITE), List.of(T.t("Segera hadir", GRAY)));
            default:
                return null;
        }
    }

    private void openApp(Player p, String tier, String app) {
        switch (app) {
            case "calc" -> openCalc(p, tier);
            case "chat" -> openContacts(p, tier, "chat", 0);
            case "bank" -> openBank(p, tier);
            case "camera" -> {
                p.closeInventory();
                p.sendMessage(T.t("[HP] Kamera belum tersedia di versi ini.", GRAY));
            }
            default -> {
            }
        }
    }

    // =====================================================================
    // Kalkulator
    // =====================================================================

    public void openCalc(Player p, String tier) {
        Calc c = new Calc();
        calcs.put(p.getUniqueId(), c);
        PhoneHolder h = create(PhoneHolder.Screen.CALC, tier, "", 0, 54, "Kalkulator");
        Inventory inv = h.getInventory();
        for (int i = 0; i < CALC_SLOTS.length; i++) {
            inv.setItem(CALC_SLOTS[i], keyItem(CALC_KEYS[i]));
            h.bind(CALC_SLOTS[i], "calc:" + CALC_KEYS[i]);
        }
        inv.setItem(45, backItem());
        h.bind(45, "home");
        inv.setItem(4, calcDisplay(c));
        p.openInventory(inv);
    }

    private ItemStack keyItem(String key) {
        Material m;
        switch (key) {
            case "+", "-", "*", "/" -> m = Material.ORANGE_STAINED_GLASS_PANE;
            case "C" -> m = Material.RED_STAINED_GLASS_PANE;
            case "=" -> m = Material.LIME_STAINED_GLASS_PANE;
            default -> m = Material.STONE_BUTTON;
        }
        return item(m, T.t(Calc.label(key), WHITE).decoration(TextDecoration.BOLD, true), null);
    }

    private ItemStack calcDisplay(Calc c) {
        return item(Material.PAPER, T.t(c.shown(), WHITE), null);
    }

    private void pressCalc(Player p, PhoneHolder h, String key) {
        Calc c = calcs.computeIfAbsent(p.getUniqueId(), k -> new Calc());
        c.press(key);
        h.getInventory().setItem(4, calcDisplay(c));
    }

    // =====================================================================
    // Kontak (dipakai untuk pesan dan transfer)
    // =====================================================================

    private List<UUID> contacts(Player p) {
        List<UUID> list = new ArrayList<>(plugin.store().knownPlayers());
        list.remove(p.getUniqueId());
        list.sort(Comparator
                .comparing((UUID id) -> Bukkit.getPlayer(id) == null ? 1 : 0)
                .thenComparing(id -> plugin.store().getName(id).toLowerCase()));
        return list;
    }

    public void openContacts(Player p, String tier, String purpose, int page) {
        List<UUID> list = contacts(p);
        int perPage = 45;
        int pages = Math.max(1, (list.size() + perPage - 1) / perPage);
        int pg = Math.max(0, Math.min(page, pages - 1));

        String title = purpose.equals("transfer") ? "Transfer ke..." : "Pesan";
        PhoneHolder h = create(PhoneHolder.Screen.CONTACTS, tier, purpose, pg, 54, title);
        Inventory inv = h.getInventory();

        int start = pg * perPage;
        for (int i = 0; i < perPage && start + i < list.size(); i++) {
            UUID id = list.get(start + i);
            inv.setItem(i, head(p, id, purpose));
            h.bind(i, "contact:" + id);
        }
        if (list.isEmpty()) {
            inv.setItem(22, item(Material.BARRIER, T.t("Belum ada pemain lain", RED), null));
        }

        inv.setItem(45, backItem());
        h.bind(45, purpose.equals("transfer") ? "app:bank" : "home");
        if (pg > 0) {
            inv.setItem(48, item(Material.ARROW, T.t("Halaman sebelumnya", YELLOW), null));
            h.bind(48, "page:" + (pg - 1));
        }
        inv.setItem(49, item(Material.PAPER, T.t("Halaman " + (pg + 1) + "/" + pages, GRAY), null));
        if (pg < pages - 1) {
            inv.setItem(50, item(Material.ARROW, T.t("Halaman berikutnya", YELLOW), null));
            h.bind(50, "page:" + (pg + 1));
        }
        p.openInventory(inv);
    }

    private ItemStack head(Player viewer, UUID id, String purpose) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) it.getItemMeta();
        OfflinePlayer op = Bukkit.getOfflinePlayer(id);
        meta.setOwningPlayer(op);
        boolean online = Bukkit.getPlayer(id) != null;
        meta.displayName(T.t(plugin.store().getName(id), online ? GREEN : GRAY));
        List<Component> lore = new ArrayList<>();
        lore.add(T.t(online ? "Online" : "Offline", online ? GREEN : GRAY));
        if (purpose.equals("chat")) {
            int un = plugin.store().getUnread(viewer.getUniqueId(), id);
            if (un > 0) {
                lore.add(T.t("Pesan baru: " + un, YELLOW));
            }
        }
        meta.lore(lore);
        it.setItemMeta(meta);
        return it;
    }

    private void pickContact(Player p, String purpose, UUID target) {
        p.closeInventory();
        String name = plugin.store().getName(target);
        if (purpose.equals("chat")) {
            showConversation(p, target);
            plugin.prompts().put(p.getUniqueId(), new Prompt(Prompt.Type.CHAT, target, timeoutMs()));
            p.sendMessage(T.t("Ketik pesan untuk " + name + " di chat. Ketik 'keluar' untuk berhenti.", YELLOW));
        } else {
            plugin.prompts().put(p.getUniqueId(), new Prompt(Prompt.Type.TRANSFER, target, timeoutMs()));
            p.sendMessage(T.t("Ketik jumlah uang yang mau ditransfer ke " + name
                    + " di chat. Ketik 'batal' untuk membatalkan.", YELLOW));
        }
    }

    private void showConversation(Player p, UUID other) {
        String otherName = plugin.store().getName(other);
        p.sendMessage(T.t("--- Pesan dengan " + otherName + " ---", GOLD));
        List<String> msgs = plugin.store().getMessages(p.getUniqueId(), other);
        if (msgs.isEmpty()) {
            p.sendMessage(T.t("(belum ada pesan)", GRAY));
        }
        int from = Math.max(0, msgs.size() - 8);
        for (int i = from; i < msgs.size(); i++) {
            String[] parts = msgs.get(i).split("\\|", 3);
            if (parts.length < 3) {
                continue;
            }
            boolean mine = parts[0].equals(p.getUniqueId().toString());
            p.sendMessage(T.t(mine ? "Kamu: " : otherName + ": ", mine ? GRAY : AQUA)
                    .append(T.t(parts[2], WHITE)));
        }
        plugin.store().clearUnread(p.getUniqueId(), other);
    }

    // =====================================================================
    // Bank
    // =====================================================================

    public void openBank(Player p, String tier) {
        PhoneHolder h = create(PhoneHolder.Screen.BANK, tier, "", 0, 27, "Bank");
        Inventory inv = h.getInventory();
        UUID id = p.getUniqueId();

        inv.setItem(11, item(Material.GOLD_INGOT, T.t("Saldo", GOLD),
                List.of(T.t(plugin.money(plugin.store().getBalance(id)), WHITE))));

        inv.setItem(13, item(Material.EMERALD, T.t("Transfer", GREEN),
                List.of(T.t("Kirim uang ke pemain lain", GRAY))));
        h.bind(13, "bank:transfer");

        List<Component> hist = new ArrayList<>();
        for (String s : plugin.store().getHistory(id)) {
            hist.add(T.t(s, GRAY));
        }
        if (hist.isEmpty()) {
            hist.add(T.t("Belum ada transaksi", GRAY));
        }
        inv.setItem(15, item(Material.BOOK, T.t("Mutasi", AQUA), hist));

        inv.setItem(22, backItem());
        h.bind(22, "home");
        p.openInventory(inv);
    }

    // =====================================================================
    // Klik
    // =====================================================================

    public void handleClick(Player p, PhoneHolder h, int slot) {
        String action = h.action(slot);
        if (action == null) {
            return;
        }
        String tier = h.tier();

        // simulasi HP lemot: klik yang terlalu cepat diabaikan
        long cd = plugin.getConfig().getLong("tiers." + tier + ".click-delay-ms", 0L);
        long now = System.currentTimeMillis();
        Long last = lastClick.get(p.getUniqueId());
        if (cd > 0 && last != null && now - last < cd) {
            return;
        }
        lastClick.put(p.getUniqueId(), now);
        plugin.touch(p.getUniqueId());
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);

        if (action.equals("home")) {
            openHome(p, tier);
        } else if (action.startsWith("app:")) {
            openApp(p, tier, action.substring(4));
        } else if (action.startsWith("calc:")) {
            pressCalc(p, h, action.substring(5));
        } else if (action.startsWith("page:")) {
            int pg;
            try {
                pg = Integer.parseInt(action.substring(5));
            } catch (NumberFormatException e) {
                pg = 0;
            }
            openContacts(p, tier, h.purpose(), pg);
        } else if (action.startsWith("contact:")) {
            try {
                pickContact(p, h.purpose(), UUID.fromString(action.substring(8)));
            } catch (IllegalArgumentException ignored) {
                // id rusak, abaikan
            }
        } else if (action.equals("bank:transfer")) {
            openContacts(p, tier, "transfer", 0);
        }
    }

    // =====================================================================
    // Input lewat chat (pesan dan transfer). Dipanggil di main thread.
    // =====================================================================

    public void handlePrompt(Player p, String raw) {
        Prompt pr = plugin.prompts().get(p.getUniqueId());
        if (pr == null) {
            return;
        }
        String t = raw.trim();
        if (t.isEmpty()) {
            return;
        }
        if (t.equalsIgnoreCase("keluar") || t.equalsIgnoreCase("batal")) {
            plugin.prompts().remove(p.getUniqueId());
            p.sendMessage(T.t("Oke, selesai.", GRAY));
            return;
        }

        if (pr.type == Prompt.Type.CHAT) {
            sendDm(p, pr.target, t);
            pr.extend(timeoutMs());
            return;
        }

        // transfer
        long amount;
        try {
            amount = Long.parseLong(t.replace(".", "").replace(",", ""));
        } catch (NumberFormatException e) {
            p.sendMessage(T.t("Itu bukan angka. Ketik jumlahnya (contoh: 500) atau 'batal'.", RED));
            pr.extend(timeoutMs());
            return;
        }
        if (amount <= 0 || amount > 1_000_000_000L) {
            p.sendMessage(T.t("Jumlah tidak valid. Coba lagi atau ketik 'batal'.", RED));
            pr.extend(timeoutMs());
            return;
        }
        plugin.prompts().remove(p.getUniqueId());

        if (plugin.store().transfer(p.getUniqueId(), pr.target, amount)) {
            String toName = plugin.store().getName(pr.target);
            p.sendMessage(T.t("[Bank] Transfer " + plugin.money(amount) + " ke " + toName + " berhasil.", GREEN));
            Player to = Bukkit.getPlayer(pr.target);
            if (to != null) {
                to.sendMessage(T.t("[Bank] Kamu menerima " + plugin.money(amount) + " dari " + p.getName() + ".", GREEN));
                to.playSound(to.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
            }
        } else {
            p.sendMessage(T.t("[Bank] Transfer gagal. Saldo kamu: " + plugin.money(plugin.store().getBalance(p.getUniqueId())), RED));
        }
    }

    private void sendDm(Player from, UUID toId, String text) {
        String msg = text.length() > 200 ? text.substring(0, 200) : text;
        plugin.store().addMessage(from.getUniqueId(), toId, msg);
        String toName = plugin.store().getName(toId);
        from.sendMessage(T.t("[Pesan] ke " + toName + ": ", GRAY).append(T.t(msg, WHITE)));

        Player to = Bukkit.getPlayer(toId);
        if (to != null) {
            to.sendMessage(T.t("[Pesan] " + from.getName() + ": ", AQUA).append(T.t(msg, WHITE)));
            to.playSound(to.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        } else {
            plugin.store().addUnread(toId, from.getUniqueId());
        }
    }

    // =====================================================================
    // Logika kalkulator
    // =====================================================================

    static final class Calc {
        String cur = "";
        Double acc = null;
        String op = null;
        boolean done = false;

        static String label(String key) {
            return switch (key) {
                case "*" -> "\u00d7";
                case "/" -> "\u00f7";
                default -> key;
            };
        }

        void press(String k) {
            switch (k) {
                case "C" -> {
                    cur = "";
                    acc = null;
                    op = null;
                    done = false;
                }
                case "." -> {
                    startFresh();
                    if (!cur.contains(".") && cur.length() < 12) {
                        cur = cur.isEmpty() ? "0." : cur + ".";
                    }
                }
                case "+", "-", "*", "/" -> {
                    if (cur.equals("Error")) {
                        cur = "";
                        acc = null;
                        op = null;
                        done = false;
                        return;
                    }
                    done = false;
                    if (!cur.isEmpty()) {
                        double v = parse(cur);
                        if (acc != null && op != null) {
                            double r = apply(acc, op, v);
                            if (!Double.isFinite(r)) {
                                cur = "Error";
                                acc = null;
                                op = null;
                                done = true;
                                return;
                            }
                            acc = r;
                        } else {
                            acc = v;
                        }
                        cur = "";
                    }
                    if (acc != null) {
                        op = k;
                    }
                }
                case "=" -> {
                    if (acc != null && op != null && !cur.isEmpty() && !cur.equals("Error")) {
                        double r = apply(acc, op, parse(cur));
                        acc = null;
                        op = null;
                        done = true;
                        cur = Double.isFinite(r) ? fmt(r) : "Error";
                    }
                }
                default -> {
                    if (k.length() == 1 && Character.isDigit(k.charAt(0))) {
                        startFresh();
                        if (cur.length() < 12) {
                            cur = cur.equals("0") ? k : cur + k;
                        }
                    }
                }
            }
        }

        private void startFresh() {
            if (done || cur.equals("Error")) {
                cur = "";
                acc = null;
                op = null;
                done = false;
            }
        }

        private static double parse(String s) {
            try {
                return Double.parseDouble(s);
            } catch (NumberFormatException e) {
                return 0;
            }
        }

        private static double apply(double a, String op, double b) {
            return switch (op) {
                case "+" -> a + b;
                case "-" -> a - b;
                case "*" -> a * b;
                case "/" -> b == 0 ? Double.NaN : a / b;
                default -> Double.NaN;
            };
        }

        private static String fmt(double v) {
            return BigDecimal.valueOf(v).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        }

        String shown() {
            StringBuilder sb = new StringBuilder();
            if (acc != null) {
                sb.append(fmt(acc));
                if (op != null) {
                    sb.append(' ').append(label(op));
                }
            }
            if (!cur.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(cur);
            }
            return sb.length() == 0 ? "0" : sb.toString();
        }
    }
}
