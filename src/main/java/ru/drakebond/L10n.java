package ru.drakebond;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/** Resolve on demand so changing the client language also updates open menus. */
final class L10n {
    private L10n() {}

    static String tr(String key, Object... args) {
        return args.length == 0 ? Language.getInstance().getOrDefault(key)
            : Component.translatable(key, args).getString();
    }
}
