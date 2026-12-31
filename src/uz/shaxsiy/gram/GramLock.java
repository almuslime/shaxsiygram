package uz.shaxsiy.gram;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Base64;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.MediaActivity;
import org.telegram.ui.ProfileActivity;
import org.telegram.ui.TopicsFragment;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Yashirin va qulflangan chatlar. Ro'yxat faqat shu telefonda turadi; parolning o'zi emas, xeshi saqlanadi.
 * Ilova 30 soniyadan ko'p yopiq tursa, qulf qayta tushadi.
 */
public final class GramLock {
    private static final int ITERATIONS = 100000, MAX_TRIES = 5;
    private static final long RELOCK_MS = 30000, WAIT_MS = 30000;

    private static final class Lists {
        final long uid;
        final Set<Long> hidden, locked;
        Lists(long uid, Set<Long> hidden, Set<Long> locked) { this.uid = uid; this.hidden = hidden; this.locked = locked; }
    }

    private static final Lists[] cache = new Lists[Math.max(32, UserConfig.MAX_ACCOUNT_COUNT)];
    private static volatile boolean unlocked;
    private static long pausedAt;

    private GramLock() {}

    private static Lists lists(int account) {
        final long uid = UserConfig.getInstance(account).clientUserId;
        Lists l = cache[account];
        if (l == null || l.uid != uid) {
            l = new Lists(uid, read("hidden_" + uid), read("locked_" + uid));
            cache[account] = l;
        }
        return l;
    }

    private static Set<Long> read(String key) {
        final HashSet<Long> out = new HashSet<>();
        for (String s : GramConfig.prefs().getStringSet(key, Collections.emptySet())) {
            try {
                out.add(Long.parseLong(s));
            } catch (NumberFormatException ignore) {}
        }
        return out;
    }

    public static boolean isHidden(int account, long did) {
        final Set<Long> s = lists(account).hidden;
        return !s.isEmpty() && s.contains(did);
    }

    public static boolean isLocked(int account, long did) {
        final Set<Long> s = lists(account).locked;
        return !s.isEmpty() && s.contains(did);
    }

    /** Bildirishnoma va chatlar ro'yxatida matn ko'rsatilmaydigan chat. */
    public static boolean hideContent(int account, long did) {
        return isLocked(account, did) || isHidden(account, did);
    }

    public static boolean isSearchHidden(int account, Object obj) {
        long did = 0;
        if (obj instanceof org.telegram.tgnet.TLRPC.EncryptedChat) did = DialogObject.makeEncryptedDialogId(((org.telegram.tgnet.TLRPC.EncryptedChat) obj).id);
        else if (obj instanceof org.telegram.tgnet.TLObject) did = dialogIdOf(obj);
        return did != 0 && isHidden(account, did);
    }

    private static long dialogIdOf(Object obj) {
        try {
            return DialogObject.getDialogId((org.telegram.tgnet.TLObject) obj);
        } catch (Exception e) {
            return 0;
        }
    }

    static Set<Long> hidden(int account) {
        return lists(account).hidden;
    }

    static void setHidden(int account, long did, boolean value) {
        set(account, did, value, true);
        if (value) {
            if (did > 0 && DialogObject.isUserDialog(did)) MediaDataController.getInstance(account).removePeer(did);
            org.telegram.messenger.NotificationsController.getInstance(account).removeNotificationsForDialog(did);
        }
        MessagesController.getInstance(account).sortDialogs(null);
        MessagesStorage.getInstance(account).resetAllUnreadCounters(false);
        refresh(account);
    }

    static void setLocked(int account, long did, boolean value) {
        set(account, did, value, false);
        refresh(account);
    }

    private static void set(int account, long did, boolean value, boolean hidden) {
        final Lists old = lists(account);
        final HashSet<Long> copy = new HashSet<>(hidden ? old.hidden : old.locked);
        if (value) copy.add(did); else copy.remove(did);
        final HashSet<String> save = new HashSet<>();
        for (long id : copy) save.add(String.valueOf(id));
        GramConfig.prefs().edit().putStringSet((hidden ? "hidden_" : "locked_") + old.uid, save).apply();
        cache[account] = new Lists(old.uid, hidden ? copy : old.hidden, hidden ? old.locked : copy);
    }

    private static void refresh(int account) {
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_MESSAGE_TEXT);
    }

    // --- parol ---

    public static boolean hasPassword() {
        return GramConfig.prefs().contains("lock_hash");
    }

    static boolean isUnlocked() {
        return unlocked;
    }

    static void lockNow() {
        unlocked = false;
    }

    static void setPassword(String password) {
        final byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        GramConfig.prefs().edit()
            .putString("lock_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("lock_hash", Base64.encodeToString(hash(password, salt), Base64.NO_WRAP))
            .remove("lock_tries").remove("lock_until").commit();
        unlocked = true;
    }

    /** Necha soniya kutish kerak; 0 = hozir kiritsa bo'ladi. */
    static int waitSeconds() {
        final long left = GramConfig.prefs().getLong("lock_until", 0) - System.currentTimeMillis();
        return left <= 0 ? 0 : (int) Math.min(WAIT_MS / 1000, left / 1000 + 1);
    }

    /** Sekin hisob: asosiy oqimdan tashqarida chaqiriladi. */
    static boolean check(String password) {
        final SharedPreferences p = GramConfig.prefs();
        if (waitSeconds() > 0) return false;
        final byte[] salt = Base64.decode(p.getString("lock_salt", ""), Base64.NO_WRAP);
        final byte[] want = Base64.decode(p.getString("lock_hash", ""), Base64.NO_WRAP);
        if (want.length > 0 && MessageDigest.isEqual(want, hash(password, salt))) {
            p.edit().remove("lock_tries").remove("lock_until").commit();
            unlocked = true;
            return true;
        }
        final int tries = p.getInt("lock_tries", 0) + 1;
        final SharedPreferences.Editor e = p.edit().putInt("lock_tries", tries >= MAX_TRIES ? 0 : tries);
        if (tries >= MAX_TRIES) e.putLong("lock_until", System.currentTimeMillis() + WAIT_MS);
        e.commit();
        return false;
    }

    private static byte[] hash(String password, byte[] salt) {
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)).getEncoded();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static void onPause() {
        pausedAt = SystemClock.elapsedRealtime();
    }

    static void onResume() {
        if (pausedAt != 0 && SystemClock.elapsedRealtime() - pausedAt > RELOCK_MS) unlocked = false;
        pausedAt = 0;
    }

    // --- chatni ochish ---

    private static long dialogOf(BaseFragment f) {
        if (!(f instanceof ChatActivity || f instanceof ProfileActivity || f instanceof MediaActivity || f instanceof TopicsFragment)) return 0;
        final Bundle a = f.getArguments();
        if (a == null) return 0;
        if (a.getLong("user_id", 0) != 0) return a.getLong("user_id");
        if (a.getLong("chat_id", 0) != 0) return -a.getLong("chat_id");
        if (a.getInt("enc_id", 0) != 0) return DialogObject.makeEncryptedDialogId(a.getInt("enc_id"));
        return a.getLong("dialog_id", 0);
    }

    private static boolean needsPassword(int account, long did) {
        return did != 0 && !unlocked && hasPassword() && hideContent(account, did);
    }

    /** Qulflangan chat o'rniga parol oynasini ochadi. */
    public static BaseFragment redirect(BaseFragment f) {
        try {
            if (f != null && needsPassword(f.getCurrentAccount(), dialogOf(f))) return new GramPasswordActivity(f);
        } catch (Exception e) {
            FileLog.e(e);
        }
        return f;
    }

    /** Ilova fondan qaytganda ochiq turgan qulflangan chatni yopadi. */
    public static void onFragmentResume(BaseFragment f) {
        if (!needsPassword(f.getCurrentAccount(), dialogOf(f))) return;
        if (f.getFragmentView() != null) f.getFragmentView().setVisibility(android.view.View.INVISIBLE);
        AndroidUtilities.runOnUIThread(() -> {
            if (f.getParentLayout() == null) return;
            if (f instanceof ChatActivity) {
                f.presentFragment(new GramPasswordActivity(new ChatActivity(new Bundle(f.getArguments()))), true, true);
            } else {
                f.finishFragment(false);
            }
        });
    }
}
