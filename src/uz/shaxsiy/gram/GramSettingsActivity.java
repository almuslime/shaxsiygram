package uz.shaxsiy.gram;

import android.view.View;

import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class GramSettingsActivity extends UniversalFragment {
    private static final int LINK = 1, APK = 2, CYRILLIC = 3, EDITS = 4, CLEAR = 5, MONTH = 6;

    @Override
    protected CharSequence getTitle() {
        return GramConfig.APP_NAME;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader("Himoya"));
        items.add(UItem.asCheck(LINK, "Shubhali havoladan ogohlantirish").setChecked(GramConfig.isOn(GramConfig.LINK_GUARD)));
        items.add(UItem.asCheck(APK, "APK oʻrnatishni bloklash").setChecked(GramConfig.isOn(GramConfig.APK_GUARD)));
        items.add(UItem.asShadow("Tekshiruv telefonning oʻzida ishlaydi. Ogohlantirish chiqmagani havola xavfsiz degani emas."));

        items.add(UItem.asHeader("Yozish"));
        items.add(UItem.asCheck(CYRILLIC, "Lotincha yozsam, kirillda ketsin").setChecked(GramConfig.isOn(GramConfig.CYRILLIC)));
        items.add(UItem.asShadow("Havola, @nom, #teg, kod va inglizcha soʻzlar oʻzgarmaydi. Rasm ostidagi izohlar hozircha oʻgirilmaydi."));

        items.add(UItem.asHeader("Xabarlar"));
        items.add(UItem.asCheck(EDITS, "Tahrirlangan xabarning avvalgi matni").setChecked(GramConfig.isOn(GramConfig.EDIT_HISTORY)));
        items.add(UItem.asButton(CLEAR, "Saqlangan matnlarni tozalash"));
        items.add(UItem.asShadow("Xabarni bosib «Avvalgi matni»ni tanlang. Faqat shu telefonda, 90 kun saqlanadi."));

        items.add(UItem.asButton(MONTH, "Oy yakuni"));
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case LINK: toggle(GramConfig.LINK_GUARD); break;
            case APK: toggle(GramConfig.APK_GUARD); break;
            case CYRILLIC: toggle(GramConfig.CYRILLIC); break;
            case EDITS: toggle(GramConfig.EDIT_HISTORY); break;
            case CLEAR: {
                final AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
                b.setTitle("Tozalash");
                b.setMessage("Saqlangan avvalgi matnlarning hammasi oʻchirilsinmi?");
                b.setPositiveButton("Oʻchirish", (d, w) -> EditHistory.clear());
                b.setNegativeButton("Bekor qilish", null);
                showDialog(b.create());
                break;
            }
            case MONTH: presentFragment(new MonthStatsActivity()); break;
        }
    }

    private void toggle(String key) {
        GramConfig.toggle(key);
        listView.adapter.update(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
