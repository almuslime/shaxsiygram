package uz.shaxsiy.gram;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.URLSpan;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.TextStyleSpan;

import java.util.List;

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
            if (text == null || text.length() == 0 || !GramConfig.isOn(GramConfig.CYRILLIC)) return text;
            final List<UzCyrillic.Edit> edits = UzCyrillic.edits(text);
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

    private static boolean isCodeOrLink(Spanned text, int start, int end) {
        if (text.getSpans(start, end, URLSpan.class).length > 0) return true;
        for (TextStyleSpan span : text.getSpans(start, end, TextStyleSpan.class)) {
            if (span.isMono()) return true;
        }
        return false;
    }
}
