package uz.shaxsiy.gram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/** Shaxsiy funksiyalarning yoqish/o'chirish sozlamalari. */
public final class GramConfig {
    public static final String APP_NAME = "@APP_NAME@";

    // Maxfiylik va Ghost
    public static final String GHOST_MODE = "ghost_mode";
    public static final String ANON_STORY = "anon_story";
    public static final String HIDE_READ = "hide_read";
    public static final String HIDE_TYPING = "hide_typing";
    public static final String HIDE_ONLINE = "hide_online";
    public static final String LINK_GUARD = "link_guard";
    public static final String APK_GUARD = "apk_guard";
    public static final String HIDE_PHONE = "hide_phone";
    public static final String HIDE_RECENTS = "hide_recents";

    // Xabarlar
    public static final String SAVE_DELETED = "save_deleted";
    public static final String EDIT_HISTORY = "edit_history";
    public static final String CONFIRM_SEND = "confirm_send";
    public static final String CONFIRM_CALL = "confirm_call";

    // Cheklovlarsiz
    public static final String NO_FORWARDS_BYPASS = "no_forwards_bypass";
    public static final String KEEP_ONCE_MEDIA = "keep_once_media";
    public static final String ALLOW_SCREENSHOT = "allow_screenshot";
    public static final String FORWARD_NO_AUTHOR = "forward_no_author";
    public static final String FORWARD_NO_CAPTION = "forward_no_caption";
    public static final String BLOCK_ADS = "block_ads";

    // Ko'rinish va til
    public static final String CYRILLIC = "cyrillic";
    public static final String NEW_LATIN = "new_latin";
    public static final String UI_CYRILLIC = "ui_cyrillic";
    public static final String UI_NEW_LATIN = "ui_new_latin";
    public static final String CONVERT_MENU = "convert_menu";
    public static final String DISABLE_ANIMATIONS = "disable_animations";

    /** Boshida yoqilgan bandlar; qolgani o'chiq. */
    private static final java.util.List<String> DEFAULT_ON = java.util.Arrays.asList(
        ANON_STORY,
        LINK_GUARD,
        APK_GUARD,
        SAVE_DELETED,
        EDIT_HISTORY,
        CONVERT_MENU,
        CONFIRM_CALL,
        NO_FORWARDS_BYPASS,
        KEEP_ONCE_MEDIA,
        ALLOW_SCREENSHOT,
        BLOCK_ADS
    );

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

    public static boolean noOnline() {
        return isOn(GHOST_MODE) || isOn(HIDE_ONLINE);
    }

    public static boolean noTyping() {
        return isOn(GHOST_MODE) || isOn(HIDE_TYPING);
    }

    public static boolean noRead() {
        return isOn(GHOST_MODE) || isOn(HIDE_READ);
    }

    public static boolean noStoryView() {
        return isOn(GHOST_MODE) || isOn(ANON_STORY);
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
        if (DISABLE_ANIMATIONS.equals(key)) {
            org.telegram.messenger.MessagesController.getGlobalMainSettings()
                .edit().putBoolean("view_animations", !value).apply();
        }
        return value;
    }
}
