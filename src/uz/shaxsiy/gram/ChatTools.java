package uz.shaxsiy.gram;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.view.View;

import androidx.core.content.FileProvider;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Chat ichidagi ⋮ menyusidagi "Chat vositalari". */
public final class ChatTools {
    public static final int MENU_ID = 9100;

    private ChatTools() {}

    public static void show(BaseFragment f, int account, long did) {
        if (f.getParentActivity() == null) return;
        final boolean locked = GramLock.isLocked(account, did);
        final boolean hidden = GramLock.isHidden(account, did);
        final boolean ghost = GramConfig.isOn(GramConfig.GHOST_MODE);
        final AlertDialog.Builder b = new AlertDialog.Builder(f.getParentActivity());
        b.setTitle("Chat vositalari");
        b.setItems(
            new CharSequence[]{
                "Oʻchirilgan xabarlar",
                "Tahrir tarixi",
                "Chat statistikasi",
                ghost ? "Ghost rejimi: Yoqilgan ✓" : "Ghost rejimi: Oʻchirilgan",
                locked ? "Qulfni olib tashlash" : "Chatni qulflash",
                hidden ? "Yashirishni bekor qilish" : "Chatni yashirish",
                "Chatni eksport qilish"
            },
            new int[]{
                R.drawable.msg_delete,
                R.drawable.msg_edit,
                R.drawable.msg_stats,
                R.drawable.msg_archive_hide,
                R.drawable.msg_secret,
                R.drawable.msg_archive_hide,
                R.drawable.msg_shareout
            },
            (d, which) -> {
                switch (which) {
                    case 0: f.presentFragment(new Page(account, did, Page.MODE_DELETED)); break;
                    case 1: f.presentFragment(new Page(account, did, Page.MODE_EDITS)); break;
                    case 2: f.presentFragment(new Page(account, did, Page.MODE_STATS)); break;
                    case 3:
                        final boolean now = GramConfig.toggle(GramConfig.GHOST_MODE);
                        toast(f, now ? "Ghost rejimi yoqildi (onlayn, «yozyapti» va «oʻqildi» yashirin)" : "Ghost rejimi oʻchirildi");
                        break;
                    case 4: withPassword(f, () -> GramLock.setLocked(account, did, !locked)); break;
                    case 5:
                        withPassword(f, () -> {
                            GramLock.setHidden(account, did, !hidden);
                            if (!hidden) toast(f, "Chat yashirildi. Ochish uchun: chatlar oynasida chapdagi ilova nomini 4 soniya bosib turing.");
                        });
                        break;
                    case 6: export(f, account, did); break;
                }
            });
        f.showDialog(b.create());
    }

    private static void withPassword(BaseFragment f, Runnable action) {
        if (GramLock.hasPassword() && GramLock.isUnlocked()) action.run();
        else f.presentFragment(new GramPasswordActivity(null, action, false));
    }

    private static void toast(BaseFragment f, String text) {
        android.widget.Toast.makeText(ApplicationLoader.applicationContext, text, android.widget.Toast.LENGTH_LONG).show();
    }

    private static TLRPC.Message read(SQLiteCursor cursor, int column) throws Exception {
        final NativeByteBuffer data = cursor.byteBufferValue(column);
        if (data == null) return null;
        try {
            return TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
        } finally {
            data.reuse();
        }
    }

    private static void export(BaseFragment f, int account, long did) {
        final MessagesController mc = MessagesController.getInstance(account);
        final boolean bypass = GramConfig.isOn(GramConfig.NO_FORWARDS_BYPASS);
        if (!bypass && (DialogObject.isEncryptedDialog(did) || mc.isPeerNoForwards(did))) {
            toast(f, "Bu chatdan nusxa olish taqiqlangan, eksport qilib boʻlmaydi.");
            return;
        }
        final Activity activity = f.getParentActivity();
        toast(f, "Tayyorlanmoqda…");
        final String title = DialogObject.getName(account, did);
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            final File dir = AndroidUtilities.getSharingDirectory();
            dir.mkdirs();
            final File file = new File(dir, "chat_" + System.currentTimeMillis() / 1000 + ".txt");
            int count = 0;
            SQLiteCursor cursor = null;
            try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
                final SimpleDateFormat time = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
                w.write(title + "\nShu telefonda saqlangan xabarlar\n\n");
                cursor = storage.getDatabase().queryFinalized("SELECT data, date FROM messages_v2 WHERE uid = " + did + " ORDER BY date, mid");
                while (cursor.next()) {
                    final TLRPC.Message m = read(cursor, 0);
                    if (m == null || m.action != null) continue;
                    if (!bypass && (m.noforwards || m.ttl_period != 0)) continue;
                    final long from = m.from_id == null ? did : DialogObject.getPeerDialogId(m.from_id);
                    final String text = TextUtils.isEmpty(m.message) ? "[media]" : m.message;
                    w.write("[" + time.format(new Date(cursor.intValue(1) * 1000L)) + "] " + DialogObject.getName(account, from) + ": " + text + "\n");
                    count++;
                }
            } catch (Exception e) {
                FileLog.e(e);
                count = -1;
            } finally {
                if (cursor != null) cursor.dispose();
            }
            final int fCount = count;
            AndroidUtilities.runOnUIThread(() -> {
                if (activity == null || activity.isFinishing()) return;
                if (fCount <= 0) {
                    toast(f, fCount == 0 ? "Saqlangan xabar topilmadi." : "Eksport qilib boʻlmadi.");
                    return;
                }
                try {
                    final Uri uri = FileProvider.getUriForFile(activity, ApplicationLoader.getApplicationId() + ".provider", file);
                    final Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    activity.startActivity(Intent.createChooser(i, fCount + " ta xabar"));
                } catch (Exception e) {
                    FileLog.e(e);
                    toast(f, "Eksport qilib boʻlmadi.");
                }
            });
        });
    }

    /** O'chirilgan xabarlar, tahrir tarixi yoki statistika sahifasi. */
    public static class Page extends UniversalFragment {
        static final int MODE_EDITS = 0, MODE_STATS = 1, MODE_DELETED = 2;

        private final int account;
        private final long did;
        private final int mode;
        private boolean loading = true;
        private final ArrayList<String[]> rows = new ArrayList<>();

        Page(int account, long did, int mode) {
            this.account = account;
            this.did = did;
            this.mode = mode;
        }

        @Override
        public boolean onFragmentCreate() {
            final MessagesStorage storage = MessagesStorage.getInstance(account);
            storage.getStorageQueue().postRunnable(() -> {
                final ArrayList<String[]> out = mode == MODE_STATS
                    ? count(storage)
                    : mode == MODE_DELETED
                        ? EditHistory.deletedForDialog(account, did)
                        : EditHistory.forDialog(account, did);
                AndroidUtilities.runOnUIThread(() -> {
                    rows.addAll(out);
                    loading = false;
                    if (listView != null) listView.adapter.update(true);
                });
            });
            return super.onFragmentCreate();
        }

        private ArrayList<String[]> count(MessagesStorage storage) {
            final ArrayList<String[]> out = new ArrayList<>();
            int mine = 0, theirs = 0, media = 0, first = 0, hour = 0;
            final int[] hours = new int[24];
            final java.util.HashSet<Integer> days = new java.util.HashSet<>();
            SQLiteCursor cursor = null;
            try {
                cursor = storage.getDatabase().queryFinalized("SELECT date, out, media FROM messages_v2 WHERE uid = " + did + " ORDER BY date");
                final Calendar c = Calendar.getInstance();
                while (cursor.next()) {
                    final int date = cursor.intValue(0);
                    if (first == 0) first = date;
                    if (cursor.intValue(1) == 1) mine++; else theirs++;
                    if (cursor.intValue(2) >= 0) media++;
                    c.setTimeInMillis(date * 1000L);
                    hours[c.get(Calendar.HOUR_OF_DAY)]++;
                    days.add(c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR));
                }
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (cursor != null) cursor.dispose();
            }
            if (mine + theirs == 0) return out;
            for (int i = 1; i < 24; i++) if (hours[i] > hours[hour]) hour = i;
            out.add(new String[]{"Jami xabar", String.valueOf(mine + theirs)});
            out.add(new String[]{"Siz yozgansiz", String.valueOf(mine)});
            out.add(new String[]{"Sizga kelgan", String.valueOf(theirs)});
            out.add(new String[]{"Shundan media", String.valueOf(media)});
            out.add(new String[]{"Yozishilgan kunlar", String.valueOf(days.size())});
            out.add(new String[]{"Eng faol soat", String.format(Locale.US, "%02d:00", hour)});
            out.add(new String[]{"Eng eski xabar", new SimpleDateFormat("dd.MM.yyyy", Locale.US).format(new Date(first * 1000L))});
            return out;
        }

        @Override
        protected CharSequence getTitle() {
            return mode == MODE_STATS ? "Chat statistikasi" : mode == MODE_DELETED ? "Oʻchirilgan xabarlar" : "Tahrir tarixi";
        }

        @Override
        protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
            items.add(UItem.asHeader(DialogObject.getName(account, did)));
            if (loading || rows.isEmpty()) {
                final String empty = mode == MODE_STATS
                    ? "Saqlangan xabar topilmadi"
                    : mode == MODE_DELETED
                        ? "Bu chatda oʻchirilgan xabar yoʻq"
                        : "Bu chatda tahrirlangan xabar yoʻq";
                items.add(UItem.asButton(1, loading ? "Yuklanmoqda…" : empty));
            }
            for (int i = 0; i < rows.size(); i++) {
                final String[] r = rows.get(i);
                if (mode == MODE_STATS) {
                    items.add(UItem.asButton(100 + i, r[0], r[1]));
                } else {
                    items.add(UItem.asButton(100 + i, r[1].replace('\n', ' '), r[0]));
                }
            }
            items.add(UItem.asShadow(mode == MODE_STATS
                ? "Faqat shu telefonda saqlangan xabarlar sanaladi."
                : "Toʻliq matnni koʻrish yoki nusxalash uchun bosing."));
        }

        @Override
        protected void onClick(UItem item, View view, int position, float x, float y) {
            final int i = item.id - 100;
            if (mode == MODE_STATS || i < 0 || i >= rows.size()) return;
            final String text = rows.get(i)[1];
            final AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
            b.setTitle(mode == MODE_DELETED ? rows.get(i)[0] : rows.get(i)[0] + " gacha");
            b.setMessage(text);
            b.setPositiveButton("Yopish", null);
            b.setNegativeButton("Nusxalash", (d, w) -> AndroidUtilities.addToClipboard(text));
            showDialog(b.create());
        }

        @Override
        protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
            return false;
        }
    }
}
