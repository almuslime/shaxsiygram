package uz.shaxsiy.gram;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.LauncherIconController;
import org.telegram.ui.LiteModeSettingsActivity;
import org.telegram.ui.PasscodeActivity;
import org.telegram.ui.PrivacySettingsActivity;
import org.telegram.ui.SettingsActivity;

import java.util.ArrayList;

public class GramSettingsActivity extends UniversalFragment {
    private static final int MAIN = 0, PRIVACY = 1, MESSAGES = 2, UNLIMITED = 3, LOOK = 4;
    private static final int HIDDEN = 20, PASSWORD = 21, PASSCODE = 22, LAST_SEEN = 23, CLEAR = 24, MONTH = 25, ICON = 26, ANIMATIONS = 27;
    private static final int HERO_CARD = 50, QUICK_ROW = 51, TOGGLE = 100;

    /** Har bo'limdagi yoqib-o'chiriladigan bandlar: kalit, nom, izoh. */
    private static final String[][][] TOGGLES = {
        {},
        { // PRIVACY (Maxfiylik va Ghost)
            {GramConfig.GHOST_MODE, "Ghost rejimi (toʻliq)", "Onlayn, «yozyapti» va «oʻqildi» yashiriladi"},
            {GramConfig.ANON_STORY, "Hikoyalarni anonim koʻrish", "Story koʻrsangiz ham roʻyxatda koʻrinmaysiz"},
            {GramConfig.HIDE_READ, "Oʻqildi belgisini yubormaslik", "Xabarni oʻqisangiz ham ✓✓ ketmaydi"},
            {GramConfig.HIDE_TYPING, "«Yozyapti...» holatini yashirish", "Matn, ovoz va video yozayotganingiz koʻrinmaydi"},
            {GramConfig.HIDE_ONLINE, "Onlayn holatni yashirish", "Ilova ochiq boʻlsa ham onlayn boʻlib koʻrinmaysiz"},
            {GramConfig.LINK_GUARD, "Shubhali havoladan ogohlantirish", "Havola ochilishidan oldin tekshiriladi"},
            {GramConfig.APK_GUARD, "APK oʻrnatishni bloklash", "Chatda kelgan ilova fayllari oʻrnatilmaydi"},
            {GramConfig.HIDE_PHONE, "Sozlamalarda raqamni yashirish", "Sozlamalar tepasida raqamingiz koʻrinmaydi"},
            {GramConfig.HIDE_RECENTS, "Soʻnggi ilovalar oynasida yashirish", "Ilovalar roʻyxatida ekran yopiq turadi"},
        },
        { // MESSAGES (Xabarlar)
            {GramConfig.SAVE_DELETED, "Oʻchirilgan xabarlarni saqlash", "Suhbatdosh oʻchirsa ham chatda 🗑 belgisi bilan qoladi"},
            {GramConfig.EDIT_HISTORY, "Tahrir tarixi", "Tahrirlangan xabarning eski matni 90 kun saqlanadi"},
            {GramConfig.CONFIRM_SEND, "Yuborishdan oldin tasdiq", "Matn va stiker yuborishdan oldin soʻraladi"},
            {GramConfig.CONFIRM_CALL, "Qoʻngʻiroqdan oldin soʻrash", "Tasodifan bosib, qoʻngʻiroq qilib yubormaysiz"},
        },
        { // UNLIMITED (Cheklovlarsiz)
            {GramConfig.NO_FORWARDS_BYPASS, "Cheklovlarsiz saqlash / nusxalash", "Saqlash yopilgan chat, kanal va guruhlardan ham olish"},
            {GramConfig.KEEP_ONCE_MEDIA, "Bir martalik media oʻchmasin", "Bir martalik rasm, video va ovoz chatda qoladi"},
            {GramConfig.ALLOW_SCREENSHOT, "Skrinshotga ruxsat", "Yopiq chat va bir martalik mediada ham skrinshot olish"},
            {GramConfig.FORWARD_NO_AUTHOR, "Forward — muallifsiz", "Forward qilinganda muallif nomi koʻrsatilmaydi"},
            {GramConfig.FORWARD_NO_CAPTION, "Forward — izohsiz", "Media forward qilinganda ostidagi matn olib tashlanadi"},
            {GramConfig.BLOCK_ADS, "Reklama va «Homiylik»ni yashirish", "Kanal, bot va qidiruvdagi Telegram reklamalari koʻrinmaydi"},
        },
        { // LOOK (Ko'rinish va til)
            {GramConfig.UI_CYRILLIC, "Kirill alifbosi (Ўзбекча)", "Oʻzbek tili tanlanganda ilova kirillda"},
            {GramConfig.CYRILLIC, "Lotincha yozsam, kirillda yuborilsin", "Havola, @nom va kod oʻzgarmaydi"},
            {GramConfig.UI_NEW_LATIN, "Yangi alifbo (Ş Ç Ö Ğ)", "Oʻzbek tili tanlanganda ilova yangi alifboda"},
            {GramConfig.NEW_LATIN, "Yangi alifboda yuborilsin", "sh, ch, oʻ, gʻ → ş, ç, ö, ğ boʻlib ketadi"},
            {GramConfig.CONVERT_MENU, "Xabar menyusida kirill ↔ lotin", "Xabarni bosib, boshqa yozuvda oʻqing"},
            {GramConfig.DISABLE_ANIMATIONS, "Barcha animatsiyalarni oʻchirish", "Ilova tezroq, animatsiyalarsiz ishlaydi"},
        },
    };

    private final int page;

    public GramSettingsActivity() {
        this(MAIN);
    }

    private GramSettingsActivity(int page) {
        this.page = page;
    }

    @Override
    protected CharSequence getTitle() {
        switch (page) {
            case PRIVACY: return "Maxfiylik va Ghost";
            case MESSAGES: return "Xabarlar";
            case UNLIMITED: return "Cheklovlarsiz";
            case LOOK: return "Koʻrinish va til";
            default: return GramConfig.APP_NAME + " sozlamalari";
        }
    }

    private static String count(int p) {
        int on = 0;
        for (String[] t : TOGGLES[p]) if (GramConfig.isOn(t[0])) on++;
        return on + "/" + TOGGLES[p].length;
    }

    private void toggles(ArrayList<UItem> items, int from, int to) {
        for (int i = from; i < to; i++) {
            final String[] t = TOGGLES[page][i];
            items.add(UItem.asButtonCheck(TOGGLE + i, t[1], t[2]).setChecked(GramConfig.isOn(t[0])));
        }
    }

    private View buildHeroCard(Context ctx) {
        final LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12), AndroidUtilities.dp(16), AndroidUtilities.dp(6));

        final LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(16), AndroidUtilities.dp(16), AndroidUtilities.dp(16));
        final GradientDrawable bg = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[]{0xFF1A6DFF, 0xFF00B4FF}
        );
        bg.setCornerRadius(AndroidUtilities.dp(18));
        card.setBackground(bg);

        final TextView badge = new TextView(ctx);
        badge.setText("⚡");
        badge.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
        badge.setGravity(Gravity.CENTER);
        final GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(0x33FFFFFF);
        badgeBg.setCornerRadius(AndroidUtilities.dp(14));
        badge.setBackground(badgeBg);
        card.addView(badge, LayoutHelper.createLinear(48, 48, 0, 0, 14, 0));

        final LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        final TextView title = new TextView(ctx);
        title.setText(GramConfig.APP_NAME + " Pro");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(AndroidUtilities.bold());
        texts.addView(title);

        final TextView sub = new TextView(ctx);
        sub.setText("Yashirin funksiyalar · cheklovlarsiz");
        sub.setTextColor(0xDDFFFFFF);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        texts.addView(sub, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));
        card.addView(texts, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));

        final TextView spark = new TextView(ctx);
        spark.setText("✨");
        spark.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
        card.addView(spark, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 8, 0, 0, 0));

        wrap.addView(card, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        return wrap;
    }

    private View buildQuickCard(Context ctx, String emoji, String label, String key, int c1, int c2) {
        final boolean on = GramConfig.isOn(key);
        final LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(14), AndroidUtilities.dp(8), AndroidUtilities.dp(14));

        final GradientDrawable bg = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            on ? new int[]{c1, c2} : new int[]{Theme.getColor(Theme.key_windowBackgroundWhite), Theme.getColor(Theme.key_windowBackgroundWhite)}
        );
        bg.setCornerRadius(AndroidUtilities.dp(16));
        if (!on) {
            bg.setStroke(AndroidUtilities.dp(1), Theme.getColor(Theme.key_divider));
        }
        card.setBackground(bg);

        final TextView ic = new TextView(ctx);
        ic.setText(emoji);
        ic.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
        ic.setGravity(Gravity.CENTER);
        card.addView(ic);

        final TextView title = new TextView(ctx);
        title.setText(label);
        title.setTextColor(on ? Color.WHITE : Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        title.setTypeface(AndroidUtilities.bold());
        title.setGravity(Gravity.CENTER);
        title.setSingleLine(true);
        card.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 6, 0, 0));

        final TextView state = new TextView(ctx);
        state.setText(on ? "Yoqilgan" : "Oʻchirilgan");
        state.setTextColor(on ? 0xDDFFFFFF : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        state.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        state.setGravity(Gravity.CENTER);
        card.addView(state, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));

        card.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            GramConfig.toggle(key);
            if (listView != null) listView.adapter.update(true);
        });
        return card;
    }

    private View buildQuickRow(Context ctx) {
        final LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(4), AndroidUtilities.dp(16), AndroidUtilities.dp(8));

        final View c1 = buildQuickCard(ctx, "👻", "Ghost", GramConfig.GHOST_MODE, 0xFF1F6BFF, 0xFF0A4ED6);
        final View c2 = buildQuickCard(ctx, "👁", "Story", GramConfig.ANON_STORY, 0xFF1485FF, 0xFF00A8E8);
        final View c3 = buildQuickCard(ctx, "🔒", "Oʻqildi", GramConfig.HIDE_READ, 0xFF00A9C6, 0xFF146CE0);

        row.addView(c1, LayoutHelper.createLinear(0, 104, 1f, 0, 0, 5, 0));
        row.addView(c2, LayoutHelper.createLinear(0, 104, 1f, 5, 0, 5, 0));
        row.addView(c3, LayoutHelper.createLinear(0, 104, 1f, 5, 0, 0, 0));
        return row;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final Context ctx = getContext();
        switch (page) {
            case MAIN:
                if (ctx != null) {
                    items.add(UItem.asCustom(HERO_CARD, buildHeroCard(ctx)));
                    items.add(UItem.asHeader("Tezkor"));
                    items.add(UItem.asCustom(QUICK_ROW, buildQuickRow(ctx)));
                    items.add(UItem.asShadow("Ghost — onlayn, «yozyapti» va «oʻqildi» ketmaydi. Story — anonim koʻrish. Oʻqildi — faqat oʻqish tasdigʻi yuborilmaydi."));
                }
                items.add(UItem.asHeader("Boʻlimlar"));
                items.add(SettingsActivity.SettingCell.Factory.of(PRIVACY, 0xFF2F7CFF, 0xFF1D5FE0, R.drawable.settings_privacy, "Maxfiylik va Ghost", "Ghost, anonim story, yashirin chatlar, himoya", count(PRIVACY)));
                items.add(SettingsActivity.SettingCell.Factory.of(MESSAGES, 0xFFFF6B8A, 0xFFE8385F, R.drawable.settings_chat, "Xabarlar", "Oʻchirilgan xabarlar, tahrir tarixi, yuborish", count(MESSAGES)));
                items.add(SettingsActivity.SettingCell.Factory.of(UNLIMITED, 0xFFFF9838, 0xFFE65C00, R.drawable.settings_features, "Cheklovlarsiz", "Saqlash, bir martalik media, skrinshot, reklama", count(UNLIMITED)));
                items.add(SettingsActivity.SettingCell.Factory.of(LOOK, 0xFFC56BFF, 0xFF8E3BE8, R.drawable.settings_language, "Koʻrinish va til", "Kirill, yangi alifbo, belgi, animatsiyalar", count(LOOK)));
                items.add(SettingsActivity.SettingCell.Factory.of(MONTH, 0xFF23C99A, 0xFF10A47A, R.drawable.settings_features, "Oy yakuni", "Oyingiz statistikasi"));
                items.add(UItem.asShadow("Chatdagi vositalar: chatni oching → ⋮ → Chat vositalari. Ghost rejimini Chat sozlamalaridan ham yoqib-oʻchirish mumkin."));
                break;

            case PRIVACY:
                items.add(UItem.asHeader("Ghost va anonimlik"));
                toggles(items, 0, 5);
                items.add(UItem.asShadow("Ghost rejimi yoqilganda onlayn, «yozyapti» va «oʻqildi» avtomatik bloklanadi."));
                items.add(UItem.asHeader("Yashirin chatlar"));
                items.add(UItem.asButton(HIDDEN, R.drawable.msg_archive_hide, "Yashirin chatlar"));
                items.add(UItem.asButton(PASSWORD, R.drawable.msg_secret, GramLock.hasPassword() ? "Chat parolini almashtirish" : "Chat paroli qoʻyish"));
                items.add(UItem.asShadow("Tez ochish: chatlar oynasida chap tepadagi ilova nomini 4 soniya bosib turing."));
                items.add(UItem.asHeader("Himoya"));
                toggles(items, 5, 7);
                items.add(UItem.asHeader("Telefoningizda"));
                toggles(items, 7, 9);
                items.add(UItem.asButton(PASSCODE, "Butun ilovaga PIN kod"));
                items.add(UItem.asButton(LAST_SEEN, "Oxirgi faollikni yashirish"));
                items.add(UItem.asShadow(null));
                break;

            case MESSAGES:
                items.add(UItem.asHeader("Tarix va saqlash"));
                toggles(items, 0, 2);
                items.add(UItem.asButton(CLEAR, "Saqlangan eski va oʻchirilgan matnlarni tozalash"));
                items.add(UItem.asShadow("Oʻchirilgan xabarlar chatda 🗑 belgisi bilan qoladi va ⋮ → Chat vositalari → Oʻchirilgan xabarlar boʻlimida saqlanadi."));
                items.add(UItem.asHeader("Tasdiqlash"));
                toggles(items, 2, 4);
                items.add(UItem.asShadow(null));
                break;

            case UNLIMITED:
                items.add(UItem.asHeader("Saqlash va forward"));
                toggles(items, 0, 5);
                items.add(UItem.asShadow("Telegram’ning standart cheklovlarini olib tashlaydi: yopiq kanal/guruhlardan saqlash va bir martalik rasmlarni saqlab qolish."));
                items.add(UItem.asHeader("Reklama"));
                toggles(items, 5, 6);
                items.add(UItem.asShadow(null));
                break;

            case LOOK:
                items.add(UItem.asHeader("Til"));
                toggles(items, 0, 5);
                items.add(UItem.asShadow("Rasm ostidagi izohlar hozircha oʻgirilmaydi."));
                items.add(UItem.asHeader("Koʻrinish"));
                toggles(items, 5, 6);
                items.add(UItem.asButton(ICON, "Ilova belgisini tanlash"));
                items.add(UItem.asButton(ANIMATIONS, "Animatsiyalarni batafsil sozlash"));
                items.add(UItem.asShadow(null));
                break;
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= TOGGLE && item.id < TOGGLE + TOGGLES[page].length) {
            final String key = TOGGLES[page][item.id - TOGGLE][0];
            GramConfig.toggle(key);
            if (GramConfig.UI_CYRILLIC.equals(key) || GramConfig.UI_NEW_LATIN.equals(key)) {
                LocaleController.getInstance().reloadCurrentRemoteLocale(currentAccount, null, true, null);
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.reloadInterface);
            }
            listView.adapter.update(true);
            return;
        }
        switch (item.id) {
            case PRIVACY: case MESSAGES: case UNLIMITED: case LOOK:
                presentFragment(new GramSettingsActivity(item.id));
                break;
            case HIDDEN:
                HiddenChatsActivity.open(this);
                break;
            case PASSWORD:
                presentFragment(new GramPasswordActivity(null, null, true));
                break;
            case PASSCODE:
                presentFragment(PasscodeActivity.determineOpenFragment());
                break;
            case LAST_SEEN:
                presentFragment(new PrivacySettingsActivity());
                break;
            case MONTH:
                presentFragment(new MonthStatsActivity());
                break;
            case ICON:
                iconDialog();
                break;
            case ANIMATIONS:
                presentFragment(new LiteModeSettingsActivity());
                break;
            case CLEAR:
                EditHistory.clear();
                android.widget.Toast.makeText(getParentActivity(), "Tozalandi", android.widget.Toast.LENGTH_SHORT).show();
                break;
        }
    }

    private void iconDialog() {
        if (getParentActivity() == null) return;
        final LauncherIconController.LauncherIcon[] all = LauncherIconController.LauncherIcon.values();
        final String[] names = {"Koʻk", "Qora", "Binafsha", "Moviy", "Yashil", "Oltin"};
        final CharSequence[] labels = new CharSequence[all.length];
        for (int i = 0; i < all.length; i++) {
            final String n = i < names.length ? names[i] : getContext().getString(all[i].title);
            labels[i] = LauncherIconController.isEnabled(all[i]) ? n + "  ✓" : n;
        }
        final AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
        b.setTitle("Ilova belgisi");
        b.setItems(labels, (d, which) -> {
            LauncherIconController.setIcon(all[which]);
            android.widget.Toast.makeText(getParentActivity(), "Belgi oʻzgardi", android.widget.Toast.LENGTH_SHORT).show();
        });
        showDialog(b.create());
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null) listView.adapter.update(true);
    }
}
