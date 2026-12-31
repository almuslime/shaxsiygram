#!/usr/bin/env python3
"""Rasmiy Telegram kodiga shaxsiy o'zgarishlarni qo'yadi: python3 tools/apply.py <telegram papkasi>
Mo'ljaldagi kod o'zgargan bo'lsa, jim o'tib ketmaydi, xato berib to'xtaydi."""
import json, os, re, shutil, subprocess, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
TG = Path(sys.argv[1]).resolve()
CFG = json.loads((HERE / "sozlama.json").read_text(encoding="utf-8"))
NAME, PKG, ABI = CFG["ilova_nomi"].strip(), CFG["paket"], CFG["abi"]
if not re.fullmatch(r"[^\"\\<>&'\n]{2,30}", NAME) or re.search(r"telegram", NAME, re.I):
    sys.exit("ilova_nomi 2-30 belgi bo'lsin va ichida Telegram so'zi bo'lmasin")
if not re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+", PKG) or PKG.startswith("org.telegram"):
    sys.exit("paket nomi noto'g'ri")
API_ID, API_HASH = os.environ.get("API_ID", "").strip(), os.environ.get("API_HASH", "").strip()
if not re.fullmatch(r"\d{4,12}", API_ID): sys.exit("API_ID siri kiritilmagan yoki raqam emas")
if not re.fullmatch(r"[0-9a-f]{32}", API_HASH): sys.exit("API_HASH siri kiritilmagan yoki 32 belgi emas")

MOD = TG / "TMessagesProj"
J = MOD / "src/main/java/org/telegram"
RES = MOD / "src/main/res"

def patch(path, *pairs):
    s = path.read_text(encoding="utf-8")
    for old, new, count in pairs:
        n = s.count(old)
        if n != count: sys.exit(f"{path.relative_to(TG)}: {n} ta topildi, {count} ta kutilgan:\n{old[:200]}")
        s = s.replace(old, new)
    path.write_text(s, encoding="utf-8")

G = "uz.shaxsiy.gram."

# 1. Yangi kod
dst = MOD / "src/main/java/uz/shaxsiy/gram"
shutil.rmtree(dst, ignore_errors=True)
shutil.copytree(HERE / "src/uz/shaxsiy/gram", dst)
patch(dst / "GramConfig.java", ("@APP_NAME@", NAME, 1))

# 2. API kaliti va faqat rasmiy ilovada ishlaydigan xizmatlar
patch(J / "messenger/BuildVars.java",
    ("APP_ID = 4;", f"APP_ID = {API_ID};", 1),
    ('APP_HASH = "014b35b6184100b085b0d0572f9b5103"', f'APP_HASH = "{API_HASH}"', 1),
    ('SAFETYNET_KEY = "AIzaSyDqt8P-7F7CPCseMkOiVRgb1LY8RN1bvH8"', 'SAFETYNET_KEY = ""', 1),
    ("CHECK_UPDATES = true", "CHECK_UPDATES = false", 1),
    ("IS_BILLING_UNAVAILABLE = false", "IS_BILLING_UNAVAILABLE = true", 1),
    ("SUPPORTS_PASSKEYS = true", "SUPPORTS_PASSKEYS = false", 1),
    ("SUPPORTS_FPNV = true", "SUPPORTS_FPNV = false", 1))

# 3. Firebase yo'q: bildirishnoma fon ulanishi orqali keladi
patch(J / "messenger/ApplicationLoader.java", ('getBoolean("keepAliveService", false)', 'getBoolean("keepAliveService", true)', 1))
patch(J / "tgnet/ConnectionsManager.java", ('getBoolean("backgroundConnection", false)', 'getBoolean("backgroundConnection", true)', 1))
def client(p):
    return {"client_info": {"mobilesdk_app_id": "1:100000000000:android:" + "0" * 16, "android_client_info": {"package_name": p}},
            "oauth_client": [], "api_key": [{"current_key": "AIza" + "0" * 35}], "services": {}}
fake = {"project_info": {"project_number": "100000000000", "project_id": "shaxsiy-placeholder", "storage_bucket": ""},
        "client": [client(PKG), client("org.telegram.messenger")], "configuration_version": "1"}
for d in ("TMessagesProj", "TMessagesProj_App"):
    (TG / d / "google-services.json").write_text(json.dumps(fake, indent=2))

# 4. Funksiyalarni ulash
patch(J / "messenger/browser/Browser.java", (
    "        boolean internalUri = isInternalUri(uri, forceBrowser);\n        String browserPackage = getBrowserPackageName(browser);\n",
    "        boolean internalUri = isInternalUri(uri, forceBrowser);\n"
    "        if (!internalUri) {\n"
    "            final Uri guardUri = uri;\n"
    "            final boolean guardCustom = _allowCustom, guardTelegraph = tryTelegraph;\n"
    f"            if (!guardSkip && {G}GramHooks.interceptUrl(context, uri, () -> {{\n"
    "                guardSkip = true;\n"
    "                try {\n"
    "                    openUrl(context, guardUri, guardCustom, guardTelegraph, forceNotInternalForApps, inCaseLoading, browser, allowIntent, allowInAppBrowser, forceRequest, keepWebAuthTokens);\n"
    "                } finally {\n"
    "                    guardSkip = false;\n"
    "                }\n"
    "            })) {\n"
    "                return;\n"
    "            }\n"
    "        }\n"
    "        String browserPackage = getBrowserPackageName(browser);\n", 1),
    ("    public static void openUrl(final Context context, Uri uri, boolean _allowCustom, boolean tryTelegraph, boolean forceNotInternalForApps, Progress inCaseLoading, String browser, boolean allowIntent, boolean allowInAppBrowser, boolean forceRequest, boolean keepWebAuthTokens) {",
     "    private static boolean guardSkip; // foydalanuvchi \"Baribir ochish\"ni bosdi\n\n"
     "    public static void openUrl(final Context context, Uri uri, boolean _allowCustom, boolean tryTelegraph, boolean forceNotInternalForApps, Progress inCaseLoading, String browser, boolean allowIntent, boolean allowInAppBrowser, boolean forceRequest, boolean keepWebAuthTokens) {", 1))
patch(J / "messenger/AndroidUtilities.java", (
    '            if (realMimeType != null && realMimeType.equals("application/vnd.android.package-archive")) {\n                if (restrict) return true;\n',
    f'            if (!restrict && ({G}LinkGuard.isInstaller(fileName) || "application/vnd.android.package-archive".equals(realMimeType)) && {G}GramHooks.blockApk(activity, fileName)) {{\n                return true;\n            }}\n'
    '            if (realMimeType != null && realMimeType.equals("application/vnd.android.package-archive")) {\n                if (restrict) return true;\n', 1))
patch(J / "ui/Components/ChatActivityEnterView.java", (
    "        int[] emojiOnly = new int[1];\n        Emoji.parseEmojis(text, emojiOnly);\n        boolean hasOnlyEmoji = emojiOnly[0] > 0;\n        if (!hasOnlyEmoji) {\n            text = AndroidUtilities.getTrimmedString(text);\n        }\n        boolean supportsNewEntities = supportsSendingNewEntities();\n        int maxLength",
    f"        text = {G}GramHooks.outgoingText(text);\n        int[] emojiOnly = new int[1];\n        Emoji.parseEmojis(text, emojiOnly);\n        boolean hasOnlyEmoji = emojiOnly[0] > 0;\n        if (!hasOnlyEmoji) {{\n            text = AndroidUtilities.getTrimmedString(text);\n        }}\n        boolean supportsNewEntities = supportsSendingNewEntities();\n        int maxLength", 1))
patch(J / "messenger/MessagesController.java", (
    "                ImageLoader.saveMessageThumbs(message);\n                AndroidUtilities.runOnUIThread(() -> {\n                    getSendMessagesHelper().onMessageEdited(message);",
    f"                {G}EditHistory.onEdit(currentAccount, message);\n                ImageLoader.saveMessageThumbs(message);\n                AndroidUtilities.runOnUIThread(() -> {{\n                    getSendMessagesHelper().onMessageEdited(message);", 1))
patch(J / "messenger/MessagesStorage.java", (
    "    public ArrayList<Long> markMessagesAsDeleted(long dialogId, ArrayList<Integer> messages, boolean useQueue, boolean deleteFiles, int mode, int topicId) {\n        if (messages.isEmpty()) {\n            return null;\n        }\n",
    "    public ArrayList<Long> markMessagesAsDeleted(long dialogId, ArrayList<Integer> messages, boolean useQueue, boolean deleteFiles, int mode, int topicId) {\n        if (messages.isEmpty()) {\n            return null;\n        }\n"
    f"        if (mode == 0) {{\n            {G}EditHistory.onDeleted(currentAccount, dialogId, messages);\n        }}\n", 1))
patch(J / "ui/ChatActivity.java",
    ("                fillMessageMenu(primaryMessage, icons, items, options);\n",
     f"                fillMessageMenu(primaryMessage, icons, items, options);\n                {G}EditHistory.addMenu(selectedObject, icons, items, options);\n", 1),
    ("    private void processSelectedOption(int option) {\n        if (selectedObject == null || getParentActivity() == null) {\n            return;\n        }\n",
     "    private void processSelectedOption(int option) {\n        if (selectedObject == null || getParentActivity() == null) {\n            return;\n        }\n"
     f"        if (option == {G}EditHistory.OPTION) {{\n            {G}EditHistory.show(getParentActivity(), selectedObject);\n        }}\n", 1))
patch(J / "ui/SettingsActivity.java",
    ("R.drawable.settings_language, getString(R.string.SettingsLanguage), LocaleController.getCurrentLanguageName()));\n",
     "R.drawable.settings_language, getString(R.string.SettingsLanguage), LocaleController.getCurrentLanguageName()));\n"
     f'        items.add(SettingCell.Factory.of(900, IconBackgroundColors.BLUE.top, IconBackgroundColors.BLUE.bottom, R.drawable.settings_features, {G}GramConfig.APP_NAME, "Himoya, kirill, tahrir tarixi, oy yakuni"));\n', 1),
    ("            case 10:\n                presentSettingFragment(new LanguageSelectActivity());\n                break;\n",
     "            case 10:\n                presentSettingFragment(new LanguageSelectActivity());\n                break;\n"
     f"            case 900:\n                presentSettingFragment(new {G}GramSettingsActivity());\n                break;\n", 1))

# 5. Nom, tungi mavzu, kirish oynasi (rasmiy intro o'rniga)
patch(J / "messenger/LocaleController.java", (
    "    private String getStringInternal(String key, String fallback, int res) {\n",
    f"    private String getStringInternal(String key, String fallback, int res) {{\n        if (res == R.string.AppName) return {G}GramConfig.APP_NAME;\n", 1))
for f in RES.glob("values*/strings.xml"):
    s = f.read_text(encoding="utf-8")
    s2 = re.sub(r'(<string name="AppName(?:Beta)?">)[^<]*(</string>)', lambda m: m[1] + NAME + m[2], s)
    if s2 != s: f.write_text(s2, encoding="utf-8")
patch(J / "ui/ActionBar/Theme.java", (
    '            String theme = preferences.getString("theme", null);\n',
    '            String theme = preferences.getString("theme", null);\n'
    '            if (!preferences.getBoolean("shaxsiy_theme_set", false)) {\n'
    '                if (theme == null) theme = "Night";\n'
    '                preferences.edit().putBoolean("shaxsiy_theme_set", true).putString("theme", theme).apply();\n'
    '            }\n', 1))
patch(J / "ui/LaunchActivity.java",
    ("        return new IntroActivity();\n", "        return new LoginActivity();\n", 1),
    ("new IntroActivity().setOnLogout()", "new LoginActivity()", 1))

# 6. Paket nomi: rasmiy Telegram bilan yonma-yon o'rnatiladi
patch(TG / "gradle.properties", ("APP_PACKAGE=org.telegram.messenger", f"APP_PACKAGE={PKG}", 1),
      ("org.gradle.jvmargs=-Xmx8g", "org.gradle.jvmargs=-Xmx7g", 1))
patch(RES / "xml/auth.xml", ('accountType="org.telegram.messenger"', f'accountType="{PKG}"', 1))
patch(RES / "xml/sync_contacts.xml", ('accountType="org.telegram.messenger"', f'accountType="{PKG}"', 1))
patch(RES / "xml/auth_menu.xml", ('targetPackage="org.telegram.messenger"', f'targetPackage="{PKG}"', 1))
f = J / "messenger/ContactsController.java"
s = f.read_text(encoding="utf-8")
if s.count('"org.telegram.messenger"') < 4: sys.exit("ContactsController o'zgargan")
f.write_text(s.replace('"org.telegram.messenger"', f'"{PKG}"'), encoding="utf-8")

abis = ", ".join(f'"{a}"' for a in ABI)
f = TG / "TMessagesProj_App/build.gradle"
s = f.read_text(encoding="utf-8")
s, n = re.subn(r'abiFilters "[^\n]+', "abiFilters " + abis, s)
if n != 2: sys.exit("abiFilters topilmadi")
f.write_text(s.replace("debugSymbolLevel = 'FULL'", "debugSymbolLevel = 'NONE'"), encoding="utf-8")

patch(MOD / "build.gradle", ("        multiDexEnabled true\n\n        externalNativeBuild {\n",
      f"        multiDexEnabled true\n\n        ndk {{\n            abiFilters {abis}\n        }}\n\n        externalNativeBuild {{\n", 1))

# 7. Belgi
subprocess.run([sys.executable, str(HERE / "tools/icons.py"), str(MOD), NAME, CFG["logo_harfi"]], check=True)
print("Tayyor:", NAME, PKG, ABI)
