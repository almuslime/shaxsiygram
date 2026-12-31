package uz.shaxsiy.gram;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** O'zbek yozuvlari: lotindan kirillga (CYRILLIC), yangi lotinga (NEW_LATIN) va kirilldan lotinga (LATIN). Havola, @nom, #teg, /buyruq va inglizcha ko'rinishdagi so'zlarga tegmaydi. */
public final class UzCyrillic {
    public static final class Edit {
        public final int start, end;
        public final String text;
        Edit(int start, int end, String text) { this.start = start; this.end = end; this.text = text; }
    }

    public static final int CYRILLIC = 0, NEW_LATIN = 1, LATIN = 2;

    private static final Pattern CYR_WORD = Pattern.compile("[\u0400-\u04FF]+");
    /** Interfeys matnida tegmaslik kerak bo'lgan joylar: %1$s, un1, <b>, qavs ichidagi havola */
    private static final Pattern UI_KEEP = Pattern.compile("%(?:\\d+\\$)?[-,.\\d]*[a-zA-Z%]|\\bun\\d\\b|<[^>]*>|\\]\\([^)]*\\)");
    private static final Pattern DATE_FORMAT = Pattern.compile("(?<![%$\\w])(?:dd?|MMM+|LLL+|yyyy|yy|EEE+|HH?|hh?|mm)(?!\\w)");
    private static final String APOS = "'\u2018\u2019\u02BB\u02BC`\u00B4";
    private static final Pattern CHUNK = Pattern.compile("\\S+");
    private static final Pattern WORD = Pattern.compile("[A-Za-z](?:[A-Za-z]|[" + APOS + "](?=[A-Za-z])|(?<=[oOgG])[" + APOS + "])*");
    private static final Pattern DOMAIN = Pattern.compile("(?i).*[a-z0-9-]\\.[a-z]{2,}(?:[/:?].*|[.,!)]*)?");
    private static final Pattern FOREIGN = Pattern.compile("(?i).*(?:w|c(?!h)).*");

    private UzCyrillic() {}

    public static String convert(String text) {
        return convert(text, CYRILLIC);
    }

    /** Ilova matnini o'giradi: o'rniga qiymat qo'yiladigan belgilar va sana andozalari o'zgarmaydi. */
    public static String convertUi(String text, int mode) {
        if (DATE_FORMAT.matcher(text).find()) return text;
        final Matcher m = UI_KEEP.matcher(text);
        final StringBuilder sb = new StringBuilder();
        int at = 0;
        while (m.find()) {
            sb.append(convert(text.substring(at, m.start()), mode)).append(m.group());
            at = m.end();
        }
        return sb.append(convert(text.substring(at), mode)).toString();
    }

    public static String convert(String text, int mode) {
        final StringBuilder sb = new StringBuilder(text);
        final List<Edit> edits = edits(text, mode);
        for (int i = edits.size() - 1; i >= 0; i--) {
            final Edit e = edits.get(i);
            sb.replace(e.start, e.end, e.text);
        }
        return sb.toString();
    }

    public static boolean hasCyrillic(String text) {
        return CYR_WORD.matcher(text).find();
    }

    public static List<Edit> edits(CharSequence text, int mode) {
        final ArrayList<Edit> out = new ArrayList<>();
        final Matcher chunk = CHUNK.matcher(text);
        while (chunk.find()) {
            final String c = chunk.group();
            if (c.indexOf('@') >= 0 || c.contains("://") || c.startsWith("/") || c.indexOf('#') >= 0 || c.indexOf('_') >= 0 || DOMAIN.matcher(c).matches()) {
                continue;
            }
            final Matcher word = (mode == LATIN ? CYR_WORD : WORD).matcher(c);
            while (word.find()) {
                final String w = word.group();
                if (mode == LATIN) {
                    out.add(new Edit(chunk.start() + word.start(), chunk.start() + word.end(), latin(w)));
                    continue;
                }
                if (FOREIGN.matcher(w).matches()) continue;
                if (word.end() < c.length() && Character.isDigit(c.charAt(word.end()))) continue; // mp3, covid19
                out.add(new Edit(chunk.start() + word.start(), chunk.start() + word.end(), mode == NEW_LATIN ? newLatin(w) : word(w)));
            }
        }
        return out;
    }

    private static boolean apos(String s, int i) {
        return i < s.length() && APOS.indexOf(s.charAt(i)) >= 0;
    }

    private static String newLatin(String w) {
        final StringBuilder sb = new StringBuilder();
        for (int i = 0; i < w.length(); i++) {
            final char c = w.charAt(i), l = Character.toLowerCase(c);
            final char n = i + 1 < w.length() ? Character.toLowerCase(w.charAt(i + 1)) : 0;
            char r = 0;
            if (l == 'o' && apos(w, i + 1)) r = 'ö';
            else if (l == 'g' && apos(w, i + 1)) r = 'ğ';
            else if (l == 's' && n == 'h') r = 'ş';
            else if (l == 'c' && n == 'h') r = 'ç';
            if (r == 0) {
                sb.append(c);
            } else {
                sb.append(Character.isUpperCase(c) ? Character.toUpperCase(r) : r);
                i++;
            }
        }
        return sb.toString();
    }

    private static final String CYR = "абвгдежзийклмнопрстуфхцчшщъыьэюяёўқғҳ";
    private static final String[] LAT = {"a", "b", "v", "g", "d", "e", "j", "z", "i", "y", "k", "l", "m", "n", "o", "p", "r", "s", "t", "u", "f", "x", "ts", "ch", "sh", "sh", "ʼ", "i", "", "e", "yu", "ya", "yo", "oʻ", "q", "gʻ", "h"};

    private static String latin(String w) {
        final StringBuilder sb = new StringBuilder();
        final String l = w.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < w.length(); i++) {
            final char c = l.charAt(i);
            final int k = CYR.indexOf(c);
            String r = k < 0 ? String.valueOf(w.charAt(i)) : LAT[k];
            if (c == 'е' && (i == 0 || "аеиоуэюяёўъь".indexOf(l.charAt(i - 1)) >= 0)) r = "ye";
            else if (c == 'ц' && (i == 0 || i == w.length() - 1)) r = "s";
            if (k >= 0 && Character.isUpperCase(w.charAt(i)) && !r.isEmpty()) {
                final boolean caps = i + 1 < w.length() ? Character.isUpperCase(w.charAt(i + 1)) : i > 0 && Character.isUpperCase(w.charAt(i - 1));
                r = caps ? r.toUpperCase(java.util.Locale.ROOT) : Character.toUpperCase(r.charAt(0)) + r.substring(1);
            }
            sb.append(r);
        }
        return sb.toString();
    }

    private static String word(String w) {
        final StringBuilder sb = new StringBuilder();
        final String l = w.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < w.length(); ) {
            final char c = l.charAt(i);
            final char n = i + 1 < l.length() ? l.charAt(i + 1) : 0;
            String r;
            int used = 1;
            if ((c == 'o' || c == 'g') && apos(w, i + 1)) {
                r = c == 'o' ? "ў" : "ғ";
                used = 2;
            } else if (c == 's' && apos(w, i + 1) && i + 2 < l.length() && l.charAt(i + 2) == 'h') { // Is'hoq
                r = "с";
                used = 2;
            } else if (c == 's' && n == 'h') {
                r = "ш"; used = 2;
            } else if (c == 'c' && n == 'h') {
                r = "ч"; used = 2;
            } else if (c == 'y' && n == 'o' && !apos(w, i + 2)) {
                r = "ё"; used = 2;
            } else if (c == 'y' && n == 'u') {
                r = "ю"; used = 2;
            } else if (c == 'y' && n == 'a') {
                r = "я"; used = 2;
            } else if (c == 'y' && n == 'e') {
                r = "е"; used = 2;
            } else if (c == 'e') {
                r = i == 0 || "aeiou".indexOf(l.charAt(i - 1)) >= 0 || i > 1 && apos(w, i - 1) && l.charAt(i - 2) == 'o' ? "э" : "е";
            } else if (APOS.indexOf(c) >= 0) {
                r = "ъ";
            } else {
                final int k = "abdfghijklmnopqrstuvxyz".indexOf(c);
                r = k < 0 ? String.valueOf(c) : String.valueOf("абдфгҳижклмнопқрстувхйз".charAt(k));
            }
            sb.append(Character.isUpperCase(w.charAt(i)) ? r.toUpperCase(java.util.Locale.ROOT) : r);
            i += used;
        }
        return sb.toString();
    }
}
