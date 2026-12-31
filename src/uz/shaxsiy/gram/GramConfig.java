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

    public static final String NEW_LATIN = "new_latin";
    public static final String UI_CYRILLIC = "ui_cyrillic";
    public static final String UI_NEW_LATIN = "ui_new_latin";
    public static final String CONVERT_MENU = "convert_menu";
    public static final String CONFIRM_SEND = "confirm_send";
    public static final String CONFIRM_CALL = "confirm_call";
    public static final String HIDE_PHONE = "hide_phone";
    public static final String HIDE_RECENTS = "hide_recents";

    /** Boshida yoqilgan bandlar; qolgani o'chiq. */
    private static final java.util.List<String> DEFAULT_ON = java.util.Arrays.asList(LINK_GUARD, APK_GUARD, EDIT_HISTORY, CONVERT_MENU, CONFIRM_CALL);

    private static volatile SharedPreferences prefs;

    private GramConfig() {}

    static SharedPreferences prefs() {
        if (prefs == null) {
            prefs = ApplicationLoader.applicationContext.getSharedPreferences("shaxsiy_gram", Context.MODE_PRIVATE);
        }
        return prefs;
    }

    public static boolean isOn(String key) {
        return ApplicationLoader.applicationContext != null && prefs().getBoolean(key, DEFAULT_ON.contains(key));
    }

    public static boolean toggle(String key) {
        final boolean value = !isOn(key);
        final SharedPreferences.Editor e = prefs().edit().putBoolean(key, value);
        // ikki yozuv bir vaqtda ishlay olmaydi
        if (value && CYRILLIC.equals(key)) e.putBoolean(NEW_LATIN, false);
        if (value && NEW_LATIN.equals(key)) e.putBoolean(CYRILLIC, false);
        if (value && UI_CYRILLIC.equals(key)) e.putBoolean(UI_NEW_LATIN, false);
        if (value && UI_NEW_LATIN.equals(key)) e.putBoolean(UI_CYRILLIC, false);
        e.apply();
        return value;
    }
}
