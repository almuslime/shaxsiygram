package uz.shaxsiy.gram;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.URLSpan;
import android.view.WindowManager;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.FlagSecureReason;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.TextStyleSpan;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/** Telegram kodidan chaqiriladigan nuqtalar. */
public final class GramHooks {
    private GramHooks() {}

    /** true = havola to'xtatildi va ogohlantirish chiqdi. */
    public static boolean interceptUrl(Context context, Uri uri, Runnable open) {
        try {
            if (!GramConfig.isOn(GramConfig.LINK_GUARD)) return false;
            final String reason = LinkGuard.check(uri.toString());
            if (reason == null) return false;
            final Activity activity = AndroidUtilities.findActivity(context);
            if (activity == null || activity.isFinishing()) return false;
            final AlertDialog.Builder b = new AlertDialog.Builder(activity);
            b.setTitle("⚠️ Shubhali havola");
            b.setMessage(uri + "\n\n" + reason);
            b.setPositiveButton("Ochmaslik", null);
            b.setNegativeButton("Baribir ochish", (d, w) -> open.run());
            b.show();
            return true;
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    /** true = APK o'rnatilishi bloklandi. */
    public static boolean blockApk(Activity activity, String fileName) {
        if (activity == null || !GramConfig.isOn(GramConfig.APK_GUARD)) return false;
        final AlertDialog.Builder b = new AlertDialog.Builder(activity);
        b.setTitle("🛡 APK himoyasi ishladi");
        b.setMessage((fileName == null ? "Fayl" : fileName) + " oʻrnatilmadi.\n\nChatda kelgan APK fayllar koʻpincha bank kartasi va Telegram akkauntini oʻgʻirlaydi. Faylga ishonchingiz komil boʻlsa, himoyani Sozlamalar → " + GramConfig.APP_NAME + " boʻlimida oʻchiring.");
        b.setPositiveButton("Tushunarli", null);
        b.show();
        return true;
    }

    /** Yuborilayotgan matnni kirillga o'giradi; qalin, kursiv va emoji belgilari joyida qoladi. */
    public static CharSequence outgoingText(CharSequence text) {
        try {
            final boolean cyrillic = GramConfig.isOn(GramConfig.CYRILLIC);
            if (text == null || text.length() == 0 || !cyrillic && !GramConfig.isOn(GramConfig.NEW_LATIN)) return text;
            final List<UzCyrillic.Edit> edits = UzCyrillic.edits(text, cyrillic ? UzCyrillic.CYRILLIC : UzCyrillic.NEW_LATIN);
            if (edits.isEmpty()) return text;
            final SpannableStringBuilder sb = new SpannableStringBuilder(text);
            for (int i = edits.size() - 1; i >= 0; i--) {
                final UzCyrillic.Edit e = edits.get(i);
                if (!isCodeOrLink(sb, e.start, e.end)) sb.replace(e.start, e.end, e.text);
            }
            return sb;
        } catch (Exception e) {
            FileLog.e(e);
            return text;
        }
    }

    private static final ConcurrentHashMap<String, String> uiCache = new ConcurrentHashMap<>();
    private static volatile int uiCacheMode = -1;

    /** O'zbekcha interfeysni kirill yoki yangi alifboda ko'rsatadi. */
    public static String uiText(String value, LocaleController.LocaleInfo locale) {
        if (value == null || locale == null || ApplicationLoader.applicationContext == null) return value;
        final int mode = GramConfig.isOn(GramConfig.UI_CYRILLIC) ? UzCyrillic.CYRILLIC : GramConfig.isOn(GramConfig.UI_NEW_LATIN) ? UzCyrillic.NEW_LATIN : -1;
        if (mode < 0 || !"uz".equals(locale.pluralLangCode) && (locale.shortName == null || !locale.shortName.startsWith("uz"))) return value;
        if (uiCacheMode != mode) {
            uiCache.clear();
            uiCacheMode = mode;
        }
        String out = uiCache.get(value);
        if (out == null) {
            try {
                out = UzCyrillic.convertUi(value, mode);
            } catch (Exception e) {
                out = value;
            }
            uiCache.put(value, out);
        }
        return out;
    }

    /** true = tasdiq so'raldi, xabar "Yuborish" bosilganda ketadi. */
    public static boolean confirmSend(Context context, CharSequence text, Runnable send) {
        if (!GramConfig.isOn(GramConfig.CONFIRM_SEND)) return false;
        final Activity activity = AndroidUtilities.findActivity(context);
        if (activity == null || activity.isFinishing()) return false;
        final AlertDialog.Builder b = new AlertDialog.Builder(activity);
        b.setTitle("Yuborilsinmi?");
        b.setMessage(text == null || text.length() == 0 ? "Xabar yuboriladi." : text.length() > 300 ? text.subSequence(0, 300) + "…" : text.toString());
        b.setPositiveButton("Yuborish", (d, w) -> send.run());
        b.setNegativeButton("Bekor qilish", null);
        b.show();
        return true;
    }

    public static boolean stickerConfirmed;
    private static boolean callConfirmed;

    /** true = qo'ng'iroqdan oldin so'raldi. */
    public static boolean confirmCall(Activity activity, String name, boolean video, Runnable call) {
        if (callConfirmed || activity == null || activity.isFinishing() || !GramConfig.isOn(GramConfig.CONFIRM_CALL)) return false;
        final AlertDialog.Builder b = new AlertDialog.Builder(activity);
        b.setTitle(video ? "Video qoʻngʻiroq" : "Qoʻngʻiroq");
        b.setMessage(name + " ga qoʻngʻiroq qilinsinmi?");
        b.setPositiveButton("Qoʻngʻiroq qilish", (d, w) -> {
            callConfirmed = true;
            try {
                call.run();
            } finally {
                callConfirmed = false;
            }
        });
        b.setNegativeButton("Bekor qilish", null);
        b.show();
        return true;
    }

    public static void onActivityResume(Activity activity) {
        GramLock.onResume();
        final boolean hide = GramConfig.isOn(GramConfig.HIDE_RECENTS);
        if (Build.VERSION.SDK_INT >= 33) {
            activity.setRecentsScreenshotEnabled(!hide);
        } else if (secured && !FlagSecureReason.isSecuredNow(activity.getWindow())) {
            activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
        secured = false;
    }

    private static boolean secured;

    public static void onActivityPause(Activity activity) {
        GramLock.onPause();
        if (Build.VERSION.SDK_INT < 33 && GramConfig.isOn(GramConfig.HIDE_RECENTS)) {
            secured = true;
            activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    /** APK fayl ostidagi qizil ogohlantirish; null = oddiy ko'rinish. */
    public static CharSequence apkInfo(String fileName, String size) {
        if (!LinkGuard.isInstaller(fileName) || !GramConfig.isOn(GramConfig.APK_GUARD)) return null;
        final SpannableStringBuilder sb = new SpannableStringBuilder("⚠ APK · " + size + " · bloklanadi");
        sb.setSpan(new ForegroundColorSpan(0xFFFF5A52), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    /** Xabar vaqti yoniga o'chirilgan (🗑) va tahrirlangan (✏️) belgisini qo'shadi. */
    public static CharSequence decorateTime(org.telegram.messenger.MessageObject msg, CharSequence time) {
        if (msg == null || msg.messageOwner == null || time == null) return time;
        final boolean del = EditHistory.isDeleted(msg.currentAccount, msg.getDialogId(), msg.getId());
        final boolean ed = GramConfig.isOn(GramConfig.EDIT_HISTORY) && msg.messageOwner.edit_date != 0 && !msg.messageOwner.edit_hide;
        if (!del && !ed) return time;
        final StringBuilder prefix = new StringBuilder();
        if (ed) prefix.append("✏️ ");
        if (del) prefix.append("🗑 ");
        return android.text.TextUtils.concat(prefix.toString(), time);
    }

    private static boolean isCodeOrLink(Spanned text, int start, int end) {
        if (text.getSpans(start, end, URLSpan.class).length > 0) return true;
        for (TextStyleSpan span : text.getSpans(start, end, TextStyleSpan.class)) {
            if (span.isMono()) return true;
        }
        return false;
    }
}
