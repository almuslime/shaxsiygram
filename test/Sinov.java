import uz.shaxsiy.gram.*;
public class Sinov {
    static int bad = 0;
    static void eq(Object got, Object want, String in) { if (!String.valueOf(got).equals(String.valueOf(want))) { bad++; System.out.println("XATO " + in + " -> " + got + " | kutilgan: " + want); } }
    static void c(String a, String b) { eq(UzCyrillic.convert(a), b, a); }
    static void l(String u, boolean risky) { eq(LinkGuard.check(u) != null, risky, u + " " + LinkGuard.check(u)); }
    public static void main(String[] x) {
        c("Salom, qalaysan? Ertaga uchrashamiz", "Салом, қалайсан? Эртага учрашамиз");
        c("Oʻzbekiston go'zal yurt", "Ўзбекистон гўзал юрт"); c("SHOSHILINCH Choy", "ШОШИЛИНЧ Чой");
        c("yo'l yer yomon yaxshi qayer", "йўл ер ёмон яхши қаер"); c("ma'no san’at Is'hoq", "маъно санъат Исҳоқ");
        c("bog‘ tog' poema aeroport", "боғ тоғ поэма аэропорт"); c("t.me/kanal @ali #teg /start ali@x.uz payme.uz", "t.me/kanal @ali #teg /start ali@x.uz payme.uz");
        c("WhatsApp facebook mp3 5ta", "WhatsApp facebook mp3 5та"); c("havo, shamol.", "ҳаво, шамол."); c("Привет 😀", "Привет 😀"); c("keldi.Ketdi", "keldi.Ketdi");
        eq(UzCyrillic.convert("Oʻgʻil bolalar shu choyni ichdi. SHU t.me/ch", UzCyrillic.NEW_LATIN), "Öğil bolalar şu çoyni içdi. ŞU t.me/ch", "yangi alifbo");
        eq(UzCyrillic.convert("Ўзбекистон гўзал юрт. Ер, ШОШИЛИНЧ қаердан? Ёмғир ok", UzCyrillic.LATIN), "Oʻzbekiston goʻzal yurt. Yer, SHOSHILINCH qayerdan? Yomgʻir ok", "lotinga");
        eq(UzCyrillic.convertUi("%1$s sizga **xabar** yozdi, un1 %d ta", 0), "%1$s сизга **хабар** ёзди, un1 %d та", "ui");
        eq(UzCyrillic.convertUi("dd MMM, HH:mm", 0), "dd MMM, HH:mm", "sana"); eq(UzCyrillic.convertUi("d MMMM", 0), "d MMMM", "sana"); eq(UzCyrillic.convertUi("Sozlamalar", 0), "Созламалар", "ui2");
        l("https://album-foto.top/view", true); l("https://telegram.org/faq", false); l("https://t.me/x", false); l("https://teleqram-gift.com", false);
        l("https://te1egram.org", true); l("http://payme-bonus.com", true); l("https://payme.uz/x", false); l("https://my.gov.uz", false); l("https://google.com@evil.com", true);
        l("http://1.2.3.4/a", true); l("https://site.com/Rasmlar.apk?x=1", true); l("https://kun.uz/news", false); l("https://раураl.com", true); l("tel:+99890", false);
        l("tg://resolve?domain=a", false); l("https://youtube.com/watch?v=1@2", false); l("kun.uz", false); l("https://notpayme.uz", true); l("https://site.uz:8080/a", false); l("intent://a#Intent;end", false);
        eq(LinkGuard.isInstaller("Rasmlar.APK"), true, "apk"); eq(LinkGuard.isInstaller("a.pdf"), false, "pdf");
        System.out.println(bad == 0 ? "Hamma sinov o'tdi" : bad + " xato"); System.exit(bad == 0 ? 0 : 1);
    }
}
