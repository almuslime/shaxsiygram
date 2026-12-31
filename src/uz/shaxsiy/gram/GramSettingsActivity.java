package uz.shaxsiy.gram;

import android.view.View;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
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
    private static final int MAIN = 0, PRIVACY = 1, MESSAGES = 2, LOOK = 3;
    private static final int HIDDEN = 20, PASSWORD = 21, PASSCODE = 22, LAST_SEEN = 23, CLEAR = 24, MONTH = 25, ICON = 26, ANIMATIONS = 27, TOGGLE = 100;

    /** Har bo'limdagi yoqib-o'chiriladigan bandlar: kalit, nom, izoh. */
    private static final String[][][] TOGGLES = {
        {},
        {
            {GramConfig.LINK_GUARD, "Shubhali havoladan ogohlantirish", "Havola ochilishidan oldin tekshiriladi"},
            {GramConfig.APK_GUARD, "APK oʻrnatishni bloklash", "Chatda kelgan ilova fayllari oʻrnatilmaydi"},
            {GramConfig.HIDE_PHONE, "Sozlamalarda raqamni yashirish", "Sozlamalar tepasida raqamingiz koʻrinmaydi"},
            {GramConfig.HIDE_RECENTS, "Soʻnggi ilovalar oynasida yashirish", "Ilovalar roʻyxatida ekran yopiq turadi"},
        }, {
            {GramConfig.EDIT_HISTORY, "Tahrir tarixi", "Tahrirlangan xabarning eski matni 90 kun saqlanadi"},
            {GramConfig.CONFIRM_SEND, "Yuborishdan oldin tasdiq", "Matn va stiker yuborishdan oldin soʻraladi"},
            {GramConfig.CONFIRM_CALL, "Qoʻngʻiroqdan oldin soʻrash", "Tasodifan bosib, qoʻngʻiroq qilib yubormaysiz"},
        }, {
            {GramConfig.UI_CYRILLIC, "Kirill alifbosi (Ўзбекча)", "Oʻzbek tili tanlanganda ilova kirillda"},
            {GramConfig.CYRILLIC, "Lotincha yozsam, kirillda yuborilsin", "Havola, @nom va kod oʻzgarmaydi"},
            {GramConfig.UI_NEW_LATIN, "Yangi alifbo (Ş Ç Ö Ğ)", "Oʻzbek tili tanlanganda ilova yangi alifboda"},
            {GramConfig.NEW_LATIN, "Yangi alifboda yuborilsin", "sh, ch, oʻ, gʻ → ş, ç, ö, ğ boʻlib ketadi"},
            {GramConfig.CONVERT_MENU, "Xabar menyusida kirill ↔ lotin", "Xabarni bosib, boshqa yozuvda oʻqing"},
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
        return page == PRIVACY ? "Maxfiylik va himoya" : page == MESSAGES ? "Xabarlar" : page == LOOK ? "Koʻrinish va til" : GramConfig.APP_NAME + " sozlamalari";
    }

    private static String count(int page) {
        int on = 0;
        for (String[] t : TOGGLES[page]) if (GramConfig.isOn(t[0])) on++;
        return on + "/" + TOGGLES[page].length;
    }

    private void toggles(ArrayList<UItem> items, int from, int to) {
        for (int i = from; i < to; i++) {
            final String[] t = TOGGLES[page][i];
            items.add(UItem.asButtonCheck(TOGGLE + i, t[1], t[2]).setChecked(GramConfig.isOn(t[0])));
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        switch (page) {
            case MAIN:
                items.add(UItem.asHeader("Boʻlimlar"));
                items.add(SettingsActivity.SettingCell.Factory.of(PRIVACY, 0xFF2F7CFF, 0xFF1D5FE0, R.drawable.settings_privacy, "Maxfiylik va himoya", "Yashirin chatlar, parol, havola va APK", count(PRIVACY)));
                items.add(SettingsActivity.SettingCell.Factory.of(MESSAGES, 0xFFFF6B8A, 0xFFE8385F, R.drawable.settings_chat, "Xabarlar", "Tahrir tarixi, yuborish, qoʻngʻiroq", count(MESSAGES)));
                items.add(SettingsActivity.SettingCell.Factory.of(LOOK, 0xFFC56BFF, 0xFF8E3BE8, R.drawable.settings_language, "Koʻrinish va til", "Kirill, yangi alifbo, belgi", count(LOOK)));
                items.add(SettingsActivity.SettingCell.Factory.of(MONTH, 0xFF23C99A, 0xFF10A47A, R.drawable.settings_features, "Oy yakuni", "Oyingiz statistikasi"));
                items.add(UItem.asShadow("Chatdagi vositalar: chatni oching → ⋮ → Chat vositalari."));
                break;
            case PRIVACY:
                items.add(UItem.asHeader("Yashirin chatlar"));
                items.add(UItem.asButton(HIDDEN, R.drawable.msg_archive_hide, "Yashirin chatlar"));
                items.add(UItem.asButton(PASSWORD, R.drawable.msg_secret, GramLock.hasPassword() ? "Chat parolini almashtirish" : "Chat paroli qoʻyish"));
                items.add(UItem.asShadow("Tez ochish: chatlar oynasida chap tepadagi ilova nomini 4 soniya bosib turing. Ilova 30 soniyadan koʻp yopiq tursa, parol qayta soʻraladi."));
                items.add(UItem.asHeader("Himoya"));
                toggles(items, 0, 2);
                items.add(UItem.asShadow("Ogohlantirish chiqmagani havola xavfsiz degani emas."));
                items.add(UItem.asHeader("Telefoningizda"));
                toggles(items, 2, 4);
                items.add(UItem.asButton(PASSCODE, "Butun ilovaga PIN kod"));
                items.add(UItem.asButton(LAST_SEEN, "Oxirgi faollikni yashirish"));
                items.add(UItem.asShadow(null));
                break;
            case MESSAGES:
                toggles(items, 0, 1);
                items.add(UItem.asButton(CLEAR, "Saqlangan eski matnlarni tozalash"));
                items.add(UItem.asShadow("Koʻrish: xabarni bosib «Avvalgi matni» yoki ⋮ → Chat vositalari → Tahrir tarixi."));
                toggles(items, 1, 3);
                items.add(UItem.asShadow(null));
                break;
            case LOOK:
                items.add(UItem.asHeader("Til"));
                toggles(items, 0, 5);
                items.add(UItem.asShadow("Rasm ostidagi izohlar hozircha oʻgirilmaydi."));
                items.add(UItem.asHeader("Koʻrinish"));
                items.add(UItem.asButton(ICON, "Ilova belgisini tanlash"));
                items.add(UItem.asButton(ANIMATIONS, "Animatsiyalarni sozlash"));
                items.add(UItem.asShadow(null));
                break;
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= TOGGLE && item.id < TOGGLE + TOGGLES[page].length) {
            final String key = TOGGLES[page][item.id - TOGGLE][0];
            GramConfig.toggle(key);
            listView.adapter.update(true);
            if (GramConfig.UI_CYRILLIC.equals(key) || GramConfig.UI_NEW_LATIN.equals(key)) {
                LocaleController.getInstance().recreateFormatters();
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.reloadInterface);
            } else if (GramConfig.HIDE_RECENTS.equals(key) && getParentActivity() != null) {
                GramHooks.onActivityResume(getParentActivity());
            }
            return;
        }
        switch (item.id) {
            case PRIVACY: case MESSAGES: case LOOK: presentFragment(new GramSettingsActivity(item.id)); break;
            case MONTH: presentFragment(new MonthStatsActivity()); break;
            case HIDDEN: HiddenChatsActivity.open(this); break;
            case PASSWORD: presentFragment(new GramPasswordActivity(null, null, true)); break;
            case PASSCODE: presentFragment(PasscodeActivity.determineOpenFragment()); break;
            case LAST_SEEN: presentFragment(new PrivacySettingsActivity()); break;
            case ANIMATIONS: presentFragment(new LiteModeSettingsActivity()); break;
            case ICON: {
                final LauncherIconController.LauncherIcon[] icons = LauncherIconController.LauncherIcon.values();
                final CharSequence[] names = {"Koʻk", "Oltin", "Zangori", "Binafsha", "Neon", "Qora"};
                final AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
                b.setTitle("Ilova belgisi");
                b.setItems(names, (d, w) -> LauncherIconController.setIcon(icons[w]));
                showDialog(b.create());
                break;
            }
            case CLEAR: {
                final AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
                b.setTitle("Tozalash");
                b.setMessage("Saqlangan eski matnlarning hammasi oʻchirilsinmi?");
                b.setPositiveButton("Oʻchirish", (d, w) -> EditHistory.clear());
                b.setNegativeButton("Bekor qilish", null);
                showDialog(b.create());
                break;
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null) listView.adapter.update(false);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
