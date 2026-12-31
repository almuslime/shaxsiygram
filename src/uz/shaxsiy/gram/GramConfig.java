package uz.shaxsiy.gram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/** Shaxsiy funksiyalarning yoqish/o'chirish sozlamalari. */
public final class GramConfig {
    public static final String APP_NAME = "@APP_NAME@";

    public static final String LINK_GUARD = "link_guard";
    public static final String APK_GUARD = "apk_guard";
    public static final String CYRILLIC = "cyrillic";
    public static final String EDIT_HISTORY = "edit_history";

    private GramConfig() {}

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("shaxsiy_gram", Context.MODE_PRIVATE);
    }

    public static boolean isOn(String key) {
        // Kirillga o'girish xabarni o'zgartiradi, shuning uchun boshida o'chiq.
        return prefs().getBoolean(key, !CYRILLIC.equals(key));
    }

    public static boolean toggle(String key) {
        final boolean value = !isOn(key);
        prefs().edit().putBoolean(key, value).apply();
        return value;
    }
}
