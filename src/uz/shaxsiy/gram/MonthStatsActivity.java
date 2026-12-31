package uz.shaxsiy.gram;

import android.util.LongSparseArray;
import android.view.View;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesStorage;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

/** Oy yakuni: faqat telefon bazasidagi o'z xabarlaringiz sanaladi, hech qayerga yuborilmaydi. */
public class MonthStatsActivity extends UniversalFragment {
    private static final int SWITCH = 1;
    private static final String[] MONTHS = {"yanvar", "fevral", "mart", "aprel", "may", "iyun", "iyul", "avgust", "sentabr", "oktabr", "noyabr", "dekabr"};

    private int monthsAgo, request;
    private boolean loading = true;
    private int total, bestHour, days;
    private long topDialog;
    private int topCount;

    @Override
    public boolean onFragmentCreate() {
        load();
        return super.onFragmentCreate();
    }

    private Calendar monthStart(int ago) {
        final Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.MONTH, -ago);
        return c;
    }

    private void load() {
        loading = true;
        final int id = ++request;
        final long from = monthStart(monthsAgo).getTimeInMillis() / 1000, to = monthStart(monthsAgo - 1).getTimeInMillis() / 1000;
        final long self = getUserConfig().getClientUserId();
        final MessagesStorage storage = getMessagesStorage();
        storage.getStorageQueue().postRunnable(() -> {
            int count = 0;
            final int[] hours = new int[24];
            final boolean[] active = new boolean[32];
            final LongSparseArray<Integer> people = new LongSparseArray<>();
            SQLiteCursor cursor = null;
            try {
                cursor = storage.getDatabase().queryFinalized("SELECT date, uid FROM messages_v2 WHERE out = 1 AND date >= " + from + " AND date < " + to);
                final Calendar c = Calendar.getInstance();
                while (cursor.next()) {
                    c.setTimeInMillis(cursor.intValue(0) * 1000L);
                    hours[c.get(Calendar.HOUR_OF_DAY)]++;
                    active[c.get(Calendar.DAY_OF_MONTH)] = true;
                    count++;
                    final long did = cursor.longValue(1);
                    if (did != self && DialogObject.isUserDialog(did)) people.put(did, people.get(did, 0) + 1);
                }
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (cursor != null) cursor.dispose();
            }
            int hour = 0, dayCount = 0, best = 0;
            long bestDialog = 0;
            for (int i = 1; i < 24; i++) if (hours[i] > hours[hour]) hour = i;
            for (boolean a : active) if (a) dayCount++;
            for (int i = 0; i < people.size(); i++) {
                if (people.valueAt(i) > best) {
                    best = people.valueAt(i);
                    bestDialog = people.keyAt(i);
                }
            }
            final int fTotal = count, fHour = hour, fDays = dayCount, fBest = best;
            final long fDialog = bestDialog;
            AndroidUtilities.runOnUIThread(() -> {
                if (id != request) return;
                total = fTotal;
                bestHour = fHour;
                days = fDays;
                topCount = fBest;
                topDialog = fDialog;
                loading = false;
                if (listView != null) listView.adapter.update(true);
            });
        });
    }

    @Override
    protected CharSequence getTitle() {
        return "Oy yakuni";
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final Calendar c = monthStart(monthsAgo);
        items.add(UItem.asHeader(MONTHS[c.get(Calendar.MONTH)] + " " + c.get(Calendar.YEAR)));
        if (loading) {
            items.add(UItem.asButton(10, "Hisoblanmoqda…"));
        } else if (total == 0) {
            items.add(UItem.asButton(11, "Bu oy uchun xabar topilmadi"));
        } else {
            items.add(UItem.asButton(12, "Yozgan xabarlaringiz", String.format(Locale.US, "%,d", total).replace(',', ' ')));
            if (topDialog != 0) items.add(UItem.asButton(13, "Eng koʻp yozishganingiz", DialogObject.getName(currentAccount, topDialog) + " × " + topCount));
            items.add(UItem.asButton(14, "Eng faol soatingiz", String.format(Locale.US, "%02d:00", bestHour)));
            items.add(UItem.asButton(15, "Faol kunlar", String.valueOf(days)));
        }
        items.add(UItem.asShadow("Shu telefonda saqlangan xabarlar sanaladi. Kesh tozalansa yoki ilova yangi oʻrnatilgan boʻlsa, son kamroq chiqadi."));
        items.add(UItem.asButton(SWITCH, monthsAgo == 0 ? "Oʻtgan oyni koʻrish" : "Shu oyni koʻrish"));
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == SWITCH) {
            monthsAgo = 1 - monthsAgo;
            load();
            listView.adapter.update(true);
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
