package id.pivo.phone;

import java.util.UUID;

/** Status "pemain lagi ngetik di chat" untuk kirim pesan atau transfer. */
public final class Prompt {
    public enum Type { CHAT, TRANSFER }

    public final Type type;
    public final UUID target;
    private volatile long expiresAt;

    public Prompt(Type type, UUID target, long millis) {
        this.type = type;
        this.target = target;
        this.expiresAt = System.currentTimeMillis() + millis;
    }

    public boolean expired() {
        return System.currentTimeMillis() > expiresAt;
    }

    public void extend(long millis) {
        this.expiresAt = System.currentTimeMillis() + millis;
    }
}
