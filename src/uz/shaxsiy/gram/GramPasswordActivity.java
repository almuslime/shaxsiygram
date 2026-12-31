package uz.shaxsiy.gram;

import android.content.Context;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

/** Parolni so'raydi yoki yangi parol qo'yadi, keyin kerakli oynani ochadi. */
public class GramPasswordActivity extends BaseFragment {
    private final BaseFragment next;
    private final Runnable done;
    private final boolean change;

    private boolean creating, busy;
    private String first;
    private TextView titleView, hintView;
    private EditTextBoldCursor field;

    /** next ochiladi; parol hali yo'q bo'lsa, avval qo'yiladi. */
    public GramPasswordActivity(BaseFragment next) {
        this(next, null, false);
    }

    public GramPasswordActivity(BaseFragment next, Runnable done, boolean change) {
        this.next = next;
        this.done = done;
        this.change = change;
    }

    @Override
    public View createView(Context context) {
        creating = !GramLock.hasPassword();
        actionBar.setBackButtonDrawable(new BackDrawable(false));
        actionBar.setTitle(creating ? "Parol qoʻyish" : "Parol");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) finishFragment();
            }
        });

        final LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_HORIZONTAL);
        layout.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        layout.setPadding(AndroidUtilities.dp(32), AndroidUtilities.dp(72), AndroidUtilities.dp(32), 0);
        layout.setOnClickListener(v -> {});

        titleView = text(context, 20, Theme.key_windowBackgroundWhiteBlackText);
        titleView.setTypeface(AndroidUtilities.bold());
        layout.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        hintView = text(context, 15, Theme.key_windowBackgroundWhiteGrayText);
        layout.addView(hintView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 24));

        field = new EditTextBoldCursor(context);
        field.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
        field.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        field.setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        field.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(12), Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), 0.08f)));
        field.setPadding(AndroidUtilities.dp(16), 0, AndroidUtilities.dp(16), 0);
        field.setGravity(Gravity.CENTER);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE);
        field.setOnEditorActionListener((v, action, event) -> {
            submit();
            return true;
        });
        layout.addView(field, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 52));

        final TextView button = text(context, 16, Theme.key_featuredStickers_buttonText);
        button.setTypeface(AndroidUtilities.bold());
        button.setText("Davom etish");
        button.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(12), Theme.getColor(Theme.key_featuredStickers_addButton)));
        button.setOnClickListener(v -> submit());
        layout.addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50, 0, 16, 0, 0));

        labels();
        return fragmentView = layout;
    }

    private static TextView text(Context context, int size, int color) {
        final TextView v = new TextView(context);
        v.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        v.setTextColor(Theme.getColor(color));
        v.setGravity(Gravity.CENTER);
        return v;
    }

    private void labels() {
        titleView.setText(!creating ? "🔒 Parolni kiriting" : first == null ? "Yangi parol oʻylab toping" : "Parolni yana bir marta kiriting");
        hintView.setText(!creating ? "Bu chatlar parol bilan himoyalangan." : "Kamida 4 ta belgi. Parolni unutsangiz, uni tiklab boʻlmaydi: ilovani oʻchirib, qayta kirishga toʻgʻri keladi.");
    }

    private void error(String text) {
        busy = false;
        hintView.setText(text);
        field.setText("");
        AndroidUtilities.shakeViewSpring(field, 4);
    }

    private void submit() {
        if (busy) return;
        final String value = field.getText().toString();
        if (creating) {
            if (value.length() < 4) {
                error("Parol kamida 4 ta belgidan iborat boʻlsin.");
            } else if (first == null) {
                first = value;
                field.setText("");
                labels();
            } else if (!first.equals(value)) {
                first = null;
                labels();
                error("Parollar mos kelmadi. Boshidan kiriting.");
            } else {
                run(() -> {
                    GramLock.setPassword(value);
                    return true;
                });
            }
            return;
        }
        if (value.isEmpty()) return;
        final int wait = GramLock.waitSeconds();
        if (wait > 0) {
            error("Koʻp xato kiritildi. " + wait + " soniyadan keyin urinib koʻring.");
            return;
        }
        run(() -> GramLock.check(value));
    }

    private interface Task {
        boolean run();
    }

    private void run(Task task) {
        busy = true;
        hintView.setText("Tekshirilmoqda…");
        Utilities.globalQueue.postRunnable(() -> {
            final boolean ok = task.run();
            AndroidUtilities.runOnUIThread(() -> {
                if (getParentLayout() == null) return;
                if (!ok) {
                    error("Parol notoʻgʻri.");
                    return;
                }
                if (change && !creating) { // eski parol to'g'ri: endi yangisi
                    busy = false;
                    creating = true;
                    field.setText("");
                    labels();
                    return;
                }
                AndroidUtilities.hideKeyboard(field);
                if (done != null) done.run();
                if (next != null) presentFragment(next, true); else finishFragment();
            });
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (field != null) {
            field.requestFocus();
            AndroidUtilities.runOnUIThread(() -> AndroidUtilities.showKeyboard(field), 200);
        }
    }
}
