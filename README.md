# Chat (shaxsiygram)

Rasmiy [Telegram for Android](https://github.com/DrKLO/Telegram) kodi ustiga shaxsiy o'zgarishlar. **Norasmiy** ilova, Telegram API'dan foydalanadi. Litsenziya: GPL-2.0.

## Funksiyalar
- Shubhali havoladan ogohlantirish, chatdagi APK'ni o'rnatishni bloklash
- Lotincha yozilgan matnni kirillda yuborish (boshida o'chiq)
- Tahrirlangan xabarning avvalgi matni: xabarni bosing → «Avvalgi matni»
- Oy yakuni statistikasi

Sozlamalar → ilova nomi bo'limida boshqariladi.

## Yig'ish
1. **Settings → Secrets and variables → Actions → New repository secret** orqali uchta sir qo'shing:
   - `API_ID`, `API_HASH`: https://my.telegram.org → API development tools
   - `KEY_PASSWORD`: o'zingiz o'ylagan, kamida 16 ta harf va raqam. Yo'qotmang: usiz ilovani yangilab bo'lmaydi.
2. **Actions → APK yigish → Run workflow**.
3. Tugagach, shu sahifadagi **APK** faylini yuklab oling (zip ichida).

Nom, paket va belgi harfi `sozlama.json` da. O'z belgingiz uchun kvadrat `logo.png` ni shu papkaga qo'ying. Birinchi o'rnatishdan keyin `paket` ni o'zgartirmang.
