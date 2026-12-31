package uz.shaxsiy.gram;

import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** Yashirin chatlar: ilova nomini 4 soniya bosib, parol bilan ochiladi. */
public class HiddenChatsActivity extends UniversalFragment {
    private static final int CHANGE = 1, LOCK = 2;
    private static final long HOLD_MS = 4000;

    public static void open(BaseFragment from) {
        final HiddenChatsActivity screen = new HiddenChatsActivity();
        from.presentFragment(GramLock.hasPassword() && GramLock.isUnlocked() ? screen : new GramPasswordActivity(screen));
    }

    private static Runnable hold;
    private static float downX, downY;

    /** Chatlar oynasidagi har bir teginish shu yerdan o'tadi: chap tepadagi nom 4 soniya bosilsa, ro'yxat ochiladi. */
    public static void onTouch(BaseFragment fragment, View content, MotionEvent ev, boolean allowed) {
        final int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            cancel();
            final int top = AndroidUtilities.statusBarHeight, bottom = top + ActionBar.getCurrentActionBarHeight() + AndroidUtilities.dp(8);
            if (!allowed || ev.getY() < top || ev.getY() > bottom || ev.getX() > content.getWidth() * 0.55f) return;
            downX = ev.getX();
            downY = ev.getY();
            hold = () -> {
                hold = null;
                if (fragment.getParentActivity() == null) return;
                content.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
                final MotionEvent c = MotionEvent.obtain(0, 0, MotionEvent.ACTION_CANCEL, 0, 0, 0);
                content.dispatchTouchEvent(c);
                c.recycle();
                open(fragment);
            };
            AndroidUtilities.runOnUIThread(hold, HOLD_MS);
        } else if (hold != null && (action != MotionEvent.ACTION_MOVE || Math.hypot(ev.getX() - downX, ev.getY() - downY) > AndroidUtilities.dp(24))) {
            cancel();
        }
    }

    private static void cancel() {
        if (hold != null) AndroidUtilities.cancelRunOnUIThread(hold);
        hold = null;
    }

    @Override
    protected CharSequence getTitle() {
        return "Yashirin chatlar";
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final ArrayList<Long> ids = new ArrayList<>(GramLock.hidden(currentAccount));
        for (long did : ids) items.add(UItem.asFilterChat(true, did));
        items.add(UItem.asShadow(ids.isEmpty()
            ? "Hali yashirin chat yoʻq. Chatni oching → ⋮ → Chat vositalari → Chatni yashirish."
            : "Ochish uchun bosing. Roʻyxatdan chiqarish uchun bosib turing. Bu chatlardan bildirishnoma kelmaydi."));
        items.add(UItem.asButton(CHANGE, "Parolni almashtirish"));
        items.add(UItem.asButton(LOCK, "Hozir qulflash"));
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == CHANGE) {
            GramLock.lockNow();
            presentFragment(new GramPasswordActivity(null, null, true));
        } else if (item.id == LOCK) {
            GramLock.lockNow();
            finishFragment();
        } else if (item.dialogId != 0) {
            final Bundle args = new Bundle();
            if (DialogObject.isEncryptedDialog(item.dialogId)) args.putInt("enc_id", DialogObject.getEncryptedChatId(item.dialogId));
            else if (item.dialogId > 0) args.putLong("user_id", item.dialogId);
            else args.putLong("chat_id", -item.dialogId);
            presentFragment(new ChatActivity(args));
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.dialogId == 0) return false;
        final long did = item.dialogId;
        final AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
        b.setTitle(DialogObject.getName(currentAccount, did));
        b.setMessage("Chat yana umumiy roʻyxatda koʻrinsinmi?");
        b.setPositiveButton("Koʻrsatish", (d, w) -> {
            GramLock.setHidden(currentAccount, did, false);
            listView.adapter.update(true);
        });
        b.setNegativeButton("Bekor qilish", null);
        showDialog(b.create());
        return true;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!GramLock.isUnlocked()) {
            if (fragmentView != null) fragmentView.setVisibility(View.INVISIBLE);
            AndroidUtilities.runOnUIThread(() -> finishFragment(false));
        } else if (listView != null) {
            listView.adapter.update(false);
        }
    }
}
