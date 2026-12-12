package id.pivo.phone;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Simpan data: nama pemain, saldo, riwayat, pesan. Semua di plugins/PivoPhone/data.yml */
public class DataStore {
    private final PivoPhone plugin;
    private final File file;
    private final YamlConfiguration data;
    private boolean dirty = false;

    public DataStore(PivoPhone plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "data.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    public void saveIfDirty() {
        if (dirty) {
            save();
        }
    }

    public void save() {
        try {
            data.save(file);
            dirty = false;
        } catch (IOException e) {
            plugin.getLogger().severe("Gagal menyimpan data.yml: " + e.getMessage());
        }
    }

    // ---------- pemain ----------

    public void registerPlayer(UUID id, String name) {
        if (!name.equals(data.getString("players." + id))) {
            data.set("players." + id, name);
            dirty = true;
        }
    }

    public String getName(UUID id) {
        return data.getString("players." + id, "???");
    }

    public List<UUID> knownPlayers() {
        List<UUID> list = new ArrayList<>();
        ConfigurationSection s = data.getConfigurationSection("players");
        if (s == null) {
            return list;
        }
        for (String key : s.getKeys(false)) {
            try {
                list.add(UUID.fromString(key));
            } catch (IllegalArgumentException ignored) {
                // abaikan key yang rusak
            }
        }
        return list;
    }

    public boolean hasStarter(UUID id) {
        return data.getBoolean("starter." + id, false);
    }

    public void markStarter(UUID id) {
        data.set("starter." + id, true);
        dirty = true;
    }

    // ---------- bank ----------

    public long getBalance(UUID id) {
        return data.getLong("balances." + id, plugin.getConfig().getLong("bank.starting-balance", 0L));
    }

    public void setBalance(UUID id, long value) {
        data.set("balances." + id, value);
        dirty = true;
    }

    public void deposit(UUID id, long amount, String reason) {
        setBalance(id, getBalance(id) + amount);
        addHistory(id, "+" + plugin.money(amount) + " " + reason);
    }

    public boolean withdraw(UUID id, long amount, String reason) {
        long balance = getBalance(id);
        if (amount <= 0 || balance < amount) {
            return false;
        }
        setBalance(id, balance - amount);
        addHistory(id, "-" + plugin.money(amount) + " " + reason);
        return true;
    }

    public boolean transfer(UUID from, UUID to, long amount) {
        if (amount <= 0 || from.equals(to)) {
            return false;
        }
        if (!withdraw(from, amount, "Transfer ke " + getName(to))) {
            return false;
        }
        deposit(to, amount, "Transfer dari " + getName(from));
        return true;
    }

    public void addHistory(UUID id, String entry) {
        List<String> list = new ArrayList<>(data.getStringList("history." + id));
        list.add(0, entry);
        while (list.size() > 10) {
            list.remove(list.size() - 1);
        }
        data.set("history." + id, list);
        dirty = true;
    }

    public List<String> getHistory(UUID id) {
        return data.getStringList("history." + id);
    }

    // ---------- pesan ----------

    private String convKey(UUID a, UUID b) {
        String x = a.toString();
        String y = b.toString();
        return x.compareTo(y) < 0 ? x + "_" + y : y + "_" + x;
    }

    public void addMessage(UUID from, UUID to, String text) {
        String key = "messages." + convKey(from, to);
        List<String> list = new ArrayList<>(data.getStringList(key));
        list.add(from + "|" + System.currentTimeMillis() + "|" + text);
        while (list.size() > 30) {
            list.remove(0);
        }
        data.set(key, list);
        dirty = true;
    }

    public List<String> getMessages(UUID a, UUID b) {
        return data.getStringList("messages." + convKey(a, b));
    }

    public int getUnread(UUID to, UUID from) {
        return data.getInt("unread." + to + "." + from, 0);
    }

    public void addUnread(UUID to, UUID from) {
        data.set("unread." + to + "." + from, getUnread(to, from) + 1);
        dirty = true;
    }

    public void clearUnread(UUID to, UUID from) {
        if (getUnread(to, from) > 0) {
            data.set("unread." + to + "." + from, null);
            dirty = true;
        }
    }

    public int totalUnread(UUID to) {
        ConfigurationSection s = data.getConfigurationSection("unread." + to);
        if (s == null) {
            return 0;
        }
        int total = 0;
        for (String key : s.getKeys(false)) {
            total += s.getInt(key, 0);
        }
        return total;
    }
}
