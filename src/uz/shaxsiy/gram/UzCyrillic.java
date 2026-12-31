package uz.shaxsiy.gram;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** O'zbek lotin yozuvini kirillga o'giradi. Havola, @nom, #teg, /buyruq va inglizcha ko'rinishdagi so'zlarga tegmaydi. */
public final class UzCyrillic {
    public static final class Edit {
        public final int start, end;
        public final String text;
        Edit(int start, int end, String text) { this.start = start; this.end = end; this.text = text; }
    }

    private static final String APOS = "'\u2018\u2019\u02BB\u02BC`\u00B4";
    private static final Pattern CHUNK = Pattern.compile("\\S+");
    private static final Pattern WORD = Pattern.compile("[A-Za-z](?:[A-Za-z]|[" + APOS + "](?=[A-Za-z])|(?<=[oOgG])[" + APOS + "])*");
    private static final Pattern DOMAIN = Pattern.compile("(?i).*[a-z0-9-]\\.[a-z]{2,}(?:[/:?].*|[.,!)]*)?");
    private static final Pattern FOREIGN = Pattern.compile("(?i).*(?:w|c(?!h)).*");

    private UzCyrillic() {}

    public static String convert(String text) {
        final StringBuilder sb = new StringBuilder(text);
        final List<Edit> edits = edits(text);
        for (int i = edits.size() - 1; i >= 0; i--) {
            final Edit e = edits.get(i);
            sb.replace(e.start, e.end, e.text);
        }
        return sb.toString();
    }

    public static List<Edit> edits(CharSequence text) {
        final ArrayList<Edit> out = new ArrayList<>();
        final Matcher chunk = CHUNK.matcher(text);
        while (chunk.find()) {
            final String c = chunk.group();
            if (c.indexOf('@') >= 0 || c.contains("://") || c.startsWith("/") || c.indexOf('#') >= 0 || c.indexOf('_') >= 0 || DOMAIN.matcher(c).matches()) {
                continue;
            }
            final Matcher word = WORD.matcher(c);
            while (word.find()) {
                final String w = word.group();
                if (FOREIGN.matcher(w).matches()) continue;
                if (word.end() < c.length() && Character.isDigit(c.charAt(word.end()))) continue; // mp3, covid19
                out.add(new Edit(chunk.start() + word.start(), chunk.start() + word.end(), word(w)));
            }
        }
        return out;
    }

    private static boolean apos(String s, int i) {
        return i < s.length() && APOS.indexOf(s.charAt(i)) >= 0;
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
