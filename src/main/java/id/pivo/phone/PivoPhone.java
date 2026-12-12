package id.pivo.phone;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PivoPhone extends JavaPlugin {
    private DataStore store;
    private PhoneItems items;
    private PhoneGui gui;
    private BukkitTask salaryTask;
    private final Map<UUID, Prompt> prompts = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastActive = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        store = new DataStore(this);
        items = new PhoneItems(this);
        gui = new PhoneGui(this);

        getServer().getPluginManager().registerEvents(new PhoneListener(this), this);

        PhoneCommand cmd = new PhoneCommand(this);
        PluginCommand hp = getCommand("hp");
        if (hp != null) {
            hp.setExecutor(cmd);
            hp.setTabCompleter(cmd);
        }

        // simpan data tiap 30 detik kalau ada perubahan
        getServer().getScheduler().runTaskTimer(this, () -> store.saveIfDirty(), 600L, 600L);

        // kalau plugin di-reload saat ada pemain online
        for (Player p : Bukkit.getOnlinePlayers()) {
            store.registerPlayer(p.getUniqueId(), p.getName());
            touch(p.getUniqueId());
        }

        startSalary();
        getLogger().info("PivoPhone aktif.");
    }

    @Override
    public void onDisable() {
        if (salaryTask != null) {
            salaryTask.cancel();
        }
        if (store != null) {
            store.save();
        }
    }

    public void reload() {
        reloadConfig();
        startSalary();
    }

    // ---------- akses ----------

    public DataStore store() {
        return store;
    }

    public PhoneItems items() {
        return items;
    }

    public PhoneGui gui() {
        return gui;
    }

    public Map<UUID, Prompt> prompts() {
        return prompts;
    }

    public String money(long value) {
        String symbol = getConfig().getString("currency-symbol", "$");
        return symbol + String.format(Locale.of("id", "ID"), "%,d", value);
    }

    // ---------- aktivitas (anti AFK) ----------

    public void touch(UUID id) {
        lastActive.put(id, System.currentTimeMillis());
    }

    public boolean isActive(UUID id) {
        long timeoutMin = getConfig().getLong("salary.afk-timeout-minutes", 5L);
        if (timeoutMin <= 0) {
            return true;
        }
        Long last = lastActive.get(id);
        return last != null && System.currentTimeMillis() - last <= timeoutMin * 60_000L;
    }

    // ---------- gaji ----------

    private void startSalary() {
        if (salaryTask != null) {
            salaryTask.cancel();
            salaryTask = null;
        }
        if (!getConfig().getBoolean("salary.enabled", true)) {
            return;
        }
        long minutes = Math.max(1L, getConfig().getLong("salary.interval-minutes", 60L));
        long ticks = minutes * 60L * 20L;
        salaryTask = getServer().getScheduler().runTaskTimer(this, this::paySalary, ticks, ticks);
    }

    private void paySalary() {
        long amount = getConfig().getLong("salary.amount", 1000L);
        boolean needPhone = getConfig().getBoolean("salary.require-phone", false);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (needPhone && !items.hasPhone(p)) {
                continue;
            }
            if (!isActive(p.getUniqueId())) {
                p.sendActionBar(T.t("Kamu AFK, gaji dilewati.", NamedTextColor.GRAY));
                continue;
            }
            store.deposit(p.getUniqueId(), amount, "Gaji");
            p.sendMessage(T.t("[Bank] Gaji masuk: +" + money(amount), NamedTextColor.GREEN));
            p.sendActionBar(T.t("Gaji masuk +" + money(amount), NamedTextColor.GREEN));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.2f);
        }
    }
}
