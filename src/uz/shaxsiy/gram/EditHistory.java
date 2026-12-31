package uz.shaxsiy.gram;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.text.TextUtils;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;

import android.app.Activity;

import java.util.ArrayList;

/**
 * Tahrirlangan xabarning avvalgi matni. Faqat telefonda saqlanadi, 90 kundan keyin o'chadi.
 * Xabar o'chirilsa, uning tarixi ham o'chadi; avto-o'chadigan va himoyalangan xabarlar saqlanmaydi.
 */
public final class EditHistory extends SQLiteOpenHelper {
    public static final int OPTION = 9001, OPTION_CONVERT = 9002;
    private static final int KEEP_SECONDS = 90 * 24 * 3600;
    private static volatile EditHistory instance;

    private EditHistory(Context context) {
        super(context, "shaxsiy_edits.db", null, 1);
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
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {}

    /** Yangi matn bazaga yozilishidan oldin navbatga qo'yiladi, shu sabab eski matn hali joyida bo'ladi. */
    public static void onEdit(int account, TLRPC.Message edited) {
        if (!GramConfig.isOn(GramConfig.EDIT_HISTORY) || edited == null || edited.ttl_period != 0 || edited.noforwards) return;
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
                if (old == null || TextUtils.isEmpty(old.message) || old.message.equals(now) || old.ttl_period != 0 || old.noforwards) return;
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
        if (mids == null || mids.isEmpty()) return;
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
        MessagesStorage.getInstance(org.telegram.messenger.UserConfig.selectedAccount).getStorageQueue().postRunnable(() -> {
            try {
                get().getWritableDatabase().delete("edits", null, null);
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
        if (canCopy) b.setNegativeButton("Nusxalash", (d, w) -> org.telegram.messenger.AndroidUtilities.addToClipboard(out));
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

    public static void show(Activity activity, MessageObject message) {
        if (activity == null || message == null) return;
        final AlertDialog.Builder b = new AlertDialog.Builder(activity);
        b.setTitle("Avvalgi matni");
        b.setMessage(TextUtils.join("\n\n", load(message)));
        b.setPositiveButton("Yopish", null);
        b.show();
    }
}
