package uz.shaxsiy.gram;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.text.TextUtils;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tahrirlangan xabarning avvalgi matni va o'chirilgan xabarlar.
 * Faqat shu telefonda saqlanadi.
 */
public final class EditHistory extends SQLiteOpenHelper {
    public static final int OPTION = 9001, OPTION_CONVERT = 9002;
    private static final int KEEP_SECONDS = 90 * 24 * 3600;
    private static volatile EditHistory instance;
    private static final Set<String> deletedKeys = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static volatile boolean deletedLoaded;

    private EditHistory(Context context) {
        super(context, "shaxsiy_edits.db", null, 2);
    }

    private static EditHistory get() {
        if (instance == null) {
            synchronized (EditHistory.class) {
                if (instance == null) instance = new EditHistory(ApplicationLoader.applicationContext);
            }
        }
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE edits(id INTEGER PRIMARY KEY, account INTEGER, did INTEGER, mid INTEGER, saved INTEGER, text TEXT)");
        db.execSQL("CREATE INDEX edits_idx ON edits(did, mid, account)");
        createDeletedTable(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            createDeletedTable(db);
        }
    }

    private static void createDeletedTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS deleted(id INTEGER PRIMARY KEY, account INTEGER, did INTEGER, mid INTEGER, saved INTEGER, sender TEXT, text TEXT)");
        db.execSQL("CREATE INDEX IF NOT EXISTS deleted_idx ON deleted(did, mid, account)");
    }

    private static void ensureDeletedLoaded() {
        if (deletedLoaded || ApplicationLoader.applicationContext == null) return;
        synchronized (EditHistory.class) {
            if (deletedLoaded) return;
            try (Cursor c = get().getReadableDatabase().rawQuery("SELECT account, did, mid FROM deleted", null)) {
                while (c.moveToNext()) {
                    final int acc = c.getInt(0);
                    final long did = c.getLong(1);
                    final int mid = c.getInt(2);
                    deletedKeys.add(acc + ":" + did + ":" + mid);
                    if (did == 0 || did > 0) deletedKeys.add(acc + ":0:" + mid);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            deletedLoaded = true;
        }
    }

    public static boolean isDeleted(int account, long did, int mid) {
        if (!GramConfig.isOn(GramConfig.SAVE_DELETED)) return false;
        ensureDeletedLoaded();
        return deletedKeys.contains(account + ":" + did + ":" + mid)
            || (did > 0 && deletedKeys.contains(account + ":0:" + mid));
    }

    /** Suhbatdosh yoki kanal xabarni o'chirganda: xabar chatda qoladi va deleted jadvaliga yoziladi. */
    public static void onRemoteDeleted(int account, long did, ArrayList<Integer> mids) {
        if (!GramConfig.isOn(GramConfig.SAVE_DELETED) || mids == null || mids.isEmpty()) return;
        ensureDeletedLoaded();
        final ArrayList<Integer> ids = new ArrayList<>(mids);
        for (int mid : ids) {
            deletedKeys.add(account + ":" + did + ":" + mid);
        }
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            SQLiteCursor cursor = null;
            try {
                final String in = TextUtils.join(",", ids);
                final String sql = did != 0
                    ? "SELECT uid, mid, data FROM messages_v2 WHERE uid = " + did + " AND mid IN (" + in + ")"
                    : "SELECT uid, mid, data FROM messages_v2 WHERE is_channel = 0 AND mid IN (" + in + ")";
                cursor = storage.getDatabase().queryFinalized(sql);
                final int now = (int) (System.currentTimeMillis() / 1000);
                final SQLiteDatabase db = get().getWritableDatabase();
                while (cursor.next()) {
                    final long realDid = cursor.longValue(0);
                    final int mid = cursor.intValue(1);
                    deletedKeys.add(account + ":" + realDid + ":" + mid);
                    String text = "[media]";
                    String sender = DialogObject.getName(account, realDid);
                    final NativeByteBuffer data = cursor.byteBufferValue(2);
                    if (data != null) {
                        try {
                            final TLRPC.Message m = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                            if (m != null) {
                                if (!TextUtils.isEmpty(m.message)) text = m.message;
                                final long from = m.from_id == null ? realDid : DialogObject.getPeerDialogId(m.from_id);
                                sender = DialogObject.getName(account, from);
                            }
                        } finally {
                            data.reuse();
                        }
                    }
                    final ContentValues v = new ContentValues();
                    v.put("account", account);
                    v.put("did", realDid);
                    v.put("mid", mid);
                    v.put("saved", now);
                    v.put("sender", sender);
                    v.put("text", text);
                    db.insert("deleted", null, v);
                }
                AndroidUtilities.runOnUIThread(() ->
                    NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_MESSAGE_TEXT)
                );
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (cursor != null) cursor.dispose();
            }
        });
    }

    /** Yangi matn bazaga yozilishidan oldin navbatga qo'yiladi, shu sabab eski matn hali joyida bo'ladi. */
    public static void onEdit(int account, TLRPC.Message edited) {
        if (!GramConfig.isOn(GramConfig.EDIT_HISTORY) || edited == null) return;
        final boolean bypass = GramConfig.isOn(GramConfig.NO_FORWARDS_BYPASS);
        if (!bypass && (edited.ttl_period != 0 || edited.noforwards)) return;
        final long did = MessageObject.getDialogId(edited);
        final int mid = edited.id;
        final String now = edited.message == null ? "" : edited.message;
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            SQLiteCursor cursor = null;
            NativeByteBuffer data = null;
            try {
                cursor = storage.getDatabase().queryFinalized("SELECT data FROM messages_v2 WHERE mid = " + mid + " AND uid = " + did);
                if (!cursor.next()) return;
                data = cursor.byteBufferValue(0);
                if (data == null) return;
                final TLRPC.Message old = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                if (old == null || TextUtils.isEmpty(old.message) || old.message.equals(now)) return;
                if (!bypass && (old.ttl_period != 0 || old.noforwards)) return;
                final int time = (int) (System.currentTimeMillis() / 1000);
                final ContentValues v = new ContentValues();
                v.put("account", account);
                v.put("did", did);
                v.put("mid", mid);
                v.put("saved", time);
                v.put("text", old.message);
                final SQLiteDatabase db = get().getWritableDatabase();
                db.insert("edits", null, v);
                db.delete("edits", "saved < ?", new String[]{String.valueOf(time - KEEP_SECONDS)});
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (data != null) data.reuse();
                if (cursor != null) cursor.dispose();
            }
        });
    }

    /** did == 0: shaxsiy chat va oddiy guruhlarda xabar raqami akkaunt bo'yicha yagona. */
    public static void onDeleted(int account, long did, ArrayList<Integer> mids) {
        if (mids == null || mids.isEmpty() || GramConfig.isOn(GramConfig.SAVE_DELETED)) return;
        final ArrayList<Integer> ids = new ArrayList<>(mids);
        MessagesStorage.getInstance(account).getStorageQueue().postRunnable(() -> {
            try {
                final String where = "account = " + account + " AND mid IN (" + TextUtils.join(",", ids) + ")" + (did != 0 ? " AND did = " + did : "");
                get().getWritableDatabase().delete("edits", where, null);
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    public static void clear() {
        deletedKeys.clear();
        MessagesStorage.getInstance(org.telegram.messenger.UserConfig.selectedAccount).getStorageQueue().postRunnable(() -> {
            try {
                final SQLiteDatabase db = get().getWritableDatabase();
                db.delete("edits", null, null);
                db.delete("deleted", null, null);
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    private static ArrayList<String> load(MessageObject message) {
        final ArrayList<String> out = new ArrayList<>();
        try (Cursor c = get().getReadableDatabase().rawQuery(
            "SELECT saved, text FROM edits WHERE did = ? AND mid = ? AND account = ? ORDER BY id",
            new String[]{String.valueOf(message.getDialogId()), String.valueOf(message.getId()), String.valueOf(message.currentAccount)})) {
            while (c.moveToNext()) {
                out.add(LocaleController.formatDateTime(c.getInt(0), true) + " gacha:\n" + c.getString(1));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return out;
    }

    public static void addMenu(MessageObject message, ArrayList<Integer> icons, ArrayList<CharSequence> items, ArrayList<Integer> options) {
        if (message == null || message.messageOwner == null) return;
        if (GramConfig.isOn(GramConfig.CONVERT_MENU) && !TextUtils.isEmpty(message.messageOwner.message)) {
            final String text = message.messageOwner.message;
            final boolean cyrillic = UzCyrillic.hasCyrillic(text);
            if (cyrillic || !UzCyrillic.edits(text, UzCyrillic.CYRILLIC).isEmpty()) {
                items.add(cyrillic ? "Lotinga oʻgirish" : "Kirillga oʻgirish");
                options.add(OPTION_CONVERT);
                icons.add(R.drawable.msg_translate);
            }
        }
        if (message.messageOwner.edit_date == 0 || load(message).isEmpty()) return;
        items.add("Avvalgi matni");
        options.add(OPTION);
        icons.add(R.drawable.msg_edit);
    }

    public static void showConverted(Activity activity, MessageObject message, boolean canCopy) {
        if (activity == null || message == null || message.messageOwner == null || message.messageOwner.message == null) return;
        final String text = message.messageOwner.message;
        final boolean cyrillic = UzCyrillic.hasCyrillic(text);
        final String out = UzCyrillic.convert(text, cyrillic ? UzCyrillic.LATIN : UzCyrillic.CYRILLIC);
        final AlertDialog.Builder b = new AlertDialog.Builder(activity);
        b.setTitle(cyrillic ? "Lotincha" : "Kirillcha");
        b.setMessage(out);
        b.setPositiveButton("Yopish", null);
        if (canCopy || GramConfig.isOn(GramConfig.NO_FORWARDS_BYPASS)) {
            b.setNegativeButton("Nusxalash", (d, w) -> AndroidUtilities.addToClipboard(out));
        }
        b.show();
    }

    /** Bitta chatdagi hamma saqlangan eski matnlar, yangisi tepada. */
    static ArrayList<String[]> forDialog(int account, long did) {
        final ArrayList<String[]> out = new ArrayList<>();
        try (Cursor c = get().getReadableDatabase().rawQuery("SELECT saved, text FROM edits WHERE did = ? AND account = ? ORDER BY id DESC LIMIT 300",
            new String[]{String.valueOf(did), String.valueOf(account)})) {
            while (c.moveToNext()) out.add(new String[]{LocaleController.formatDateTime(c.getInt(0), true), c.getString(1)});
        } catch (Exception e) {
            FileLog.e(e);
        }
        return out;
    }

    /** Bitta chatdagi barcha o'chirilgan xabarlar, yangisi tepada. */
    static ArrayList<String[]> deletedForDialog(int account, long did) {
        final ArrayList<String[]> out = new ArrayList<>();
        try (Cursor c = get().getReadableDatabase().rawQuery(
            "SELECT saved, sender, text FROM deleted WHERE did = ? AND account = ? ORDER BY id DESC LIMIT 300",
            new String[]{String.valueOf(did), String.valueOf(account)})) {
            while (c.moveToNext()) {
                final String who = c.getString(1);
                final String when = LocaleController.formatDateTime(c.getInt(0), true);
                out.add(new String[]{(TextUtils.isEmpty(who) ? "" : who + " · ") + when, c.getString(2)});
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return out;
    }

    public static void show(Activity activity, MessageObject message) {
        if (activity == null || message == null) return;
        final AlertDialog.Builder b = new AlertDialog.Builder(activity);
        b.setTitle("Avvalgi matni");
        b.setMessage(TextUtils.join("\n\n", load(message)));
        b.setPositiveButton("Yopish", null);
        b.show();
    }
}
