package uz.shaxsiy.gram;

import java.net.IDN;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Havolani telefonning o'zida tekshiradi: hech qayerga so'rov yubormaydi. null = belgi topilmadi (xavfsiz degani emas). */
public final class LinkGuard {
    private static final Set<String> RISKY_TLD = new HashSet<>(Arrays.asList(
        "top", "xyz", "click", "icu", "cfd", "sbs", "zip", "mov", "buzz", "rest", "monster", "cyou", "lol", "quest",
        "tk", "ml", "ga", "cf", "gq", "bond", "beauty", "hair", "vip", "win", "loan", "work", "pw"));
    /** nom, so'ng shu nomning haqiqiy manzillari */
    private static final String[][] BRANDS = {
        {"telegram", "telegram.org", "telegram.me", "telegram.dog", "telegram.space"},
        {"payme", "payme.uz"}, {"uzcard", "uzcard.uz"}, {"humocard", "humocard.uz"},
        {"uzum", "uzum.uz", "uzumbank.uz", "uzummarket.uz"}, {"mygov", "my.gov.uz"},
    };
    private static final Pattern IP = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");
    private static final Pattern APK = Pattern.compile("(?i).*\\.(apk|apks|xapk|apkm)$");

    private LinkGuard() {}

    public static boolean isInstaller(String fileName) {
        return fileName != null && APK.matcher(fileName.trim()).matches();
    }

    public static String check(String url) {
        if (url == null) return null;
        String s = url.trim();
        final int sch = s.indexOf("://");
        if (sch >= 0) {
            final String scheme = s.substring(0, sch).toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) return null;
            s = s.substring(sch + 3);
        } else if (s.matches("(?i)[a-z][a-z0-9+.-]*:(?!\\d).*")) {
            return null; // tel:, mailto:, tg:
        }
        int end = s.length();
        for (char c : new char[]{'/', '?', '#', '\\'}) {
            final int i = s.indexOf(c);
            if (i >= 0) end = Math.min(end, i);
        }
        String host = s.substring(0, end);
        String path = s.substring(end);
        path = path.split("[?#]", 2)[0];
        if (host.indexOf('@') >= 0) return "Manzil ichida @ belgisi bor: haqiqiy sayt yashirilgan boʻlishi mumkin.";
        final int port = host.lastIndexOf(':');
        if (port >= 0 && host.indexOf(']') < 0) host = host.substring(0, port);
        while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        try {
            host = IDN.toASCII(host, IDN.ALLOW_UNASSIGNED);
        } catch (Exception ignore) {
            return "Manzil notoʻgʻri yozilgan.";
        }
        host = host.toLowerCase(Locale.ROOT);
        if (host.isEmpty()) return null;
        if (isInstaller(path)) return "Bu havola ilova oʻrnatish faylini (APK) yuklaydi.";
        if (IP.matcher(host).matches()) return "Sayt nomi oʻrniga raqamli manzil ishlatilgan.";

        final String plain = host.replace("-", "").replace("0", "o").replace("1", "l").replace("rn", "m");
        for (String[] b : BRANDS) {
            if (!plain.contains(b[0])) continue;
            boolean official = false;
            for (int i = 1; i < b.length; i++) official |= host.equals(b[i]) || host.endsWith("." + b[i]);
            if (!official) return "Manzil «" + b[0] + "» nomiga oʻxshatilgan, lekin rasmiy saytlar roʻyxatida yoʻq.";
        }
        if (host.startsWith("xn--") || host.contains(".xn--")) return "Manzilda boshqa harflarga oʻxshash belgilar bor.";
        final String tld = host.substring(host.lastIndexOf('.') + 1);
        if (RISKY_TLD.contains(tld)) return "«." + tld + "» manzillari firibgarlikda koʻp uchraydi.";
        return null;
    }
}
