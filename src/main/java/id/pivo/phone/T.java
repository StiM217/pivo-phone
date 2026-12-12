package id.pivo.phone;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/** Helper kecil buat bikin teks tanpa miring. */
public final class T {
    private T() {
    }

    public static Component t(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    public static Component t(String text) {
        return t(text, NamedTextColor.WHITE);
    }
}
