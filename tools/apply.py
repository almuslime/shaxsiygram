#!/usr/bin/env python3
"""Rasmiy Telegram kodiga shaxsiy o'zgarishlarni qo'yadi: python3 tools/apply.py <telegram papkasi>
Mo'ljaldagi kod o'zgargan bo'lsa, jim o'tib ketmaydi, xato berib to'xtaydi."""
import json, os, re, shutil, subprocess, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
TG = Path(sys.argv[1]).resolve()
CFG = json.loads((HERE / "sozlama.json").read_text(encoding="utf-8"))
NAME, PKG, ABI = CFG["ilova_nomi"].strip(), CFG["paket"], CFG["abi"]
if not re.fullmatch(r"[^\"\\<>&'\n]{2,30}", NAME):
    sys.exit("ilova_nomi 2-30 belgi bo'lsin")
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
        if n != count and (count is not None or n == 0): sys.exit(f"{path.relative_to(TG)}: {n} ta topildi, {count} ta kutilgan:\n{old[:200]}")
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
     f"        if (option == {G}EditHistory.OPTION) {{\n            {G}EditHistory.show(getParentActivity(), selectedObject);\n        }} else if (option == {G}EditHistory.OPTION_CONVERT) {{\n            {G}EditHistory.showConverted(getParentActivity(), selectedObject, !isPeerNoForwards());\n        }}\n", 1),
    ("            public void onItemClick(final int id) {\n                // the chat's menu is also opened from the sidebar",
     f"            public void onItemClick(final int id) {{\n                if (id == {G}ChatTools.MENU_ID) {{\n                    {G}ChatTools.show(ChatActivity.this, currentAccount, dialog_id);\n                    return;\n                }}\n                // the chat's menu is also opened from the sidebar", 1),
    ("            if (themeDelegate.isThemeChangeAvailable(true)) {\n                headerItem.lazilyAddSubItem(change_colors",
     f"            if (chatMode == MODE_DEFAULT) {{\n                headerItem.lazilyAddSubItem({G}ChatTools.MENU_ID, R.drawable.msg_customize, \"Chat vositalari\");\n            }}\n            if (themeDelegate.isThemeChangeAvailable(true)) {{\n                headerItem.lazilyAddSubItem(change_colors", 1))
patch(J / "ui/SettingsActivity.java",
    ("R.drawable.settings_language, getString(R.string.SettingsLanguage), LocaleController.getCurrentLanguageName()));\n",
     "R.drawable.settings_language, getString(R.string.SettingsLanguage), LocaleController.getCurrentLanguageName()));\n"
     f'        items.add(SettingCell.Factory.of(900, IconBackgroundColors.BLUE.top, IconBackgroundColors.BLUE.bottom, R.drawable.settings_features, {G}GramConfig.APP_NAME, "Ghost, anonim story, cheklovlarsiz, himoya"));\n', 1),
    ('            sb.append(PhoneFormat.getInstance().format("+" + user.phone));\n',
     f'            if (!{G}GramConfig.isOn({G}GramConfig.HIDE_PHONE)) sb.append(PhoneFormat.getInstance().format("+" + user.phone));\n', 1),
    ('sb.append(" • @").append(username);', 'sb.append(sb.length() > 0 ? " • @" : "@").append(username);', 1),
    ("            case 10:\n                presentSettingFragment(new LanguageSelectActivity());\n                break;\n",
     "            case 10:\n                presentSettingFragment(new LanguageSelectActivity());\n                break;\n"
     f"            case 900:\n                presentSettingFragment(new {G}GramSettingsActivity());\n                break;\n", 1))

# 4b. Yashirin va qulflangan chatlar
L = G + "GramLock."
patch(J / "ui/ActionBar/ActionBarLayout.java",
    ("        params.fragment = SecurityCodeChatHiddenActivity.redirect(params.fragment);\n", f"        params.fragment = {L}redirect(SecurityCodeChatHiddenActivity.redirect(params.fragment));\n", 1),
    ("        fragment = SecurityCodeChatHiddenActivity.redirect(fragment);\n", f"        fragment = {L}redirect(SecurityCodeChatHiddenActivity.redirect(fragment));\n", 1))
f = J / "ui/ActionBar/BaseFragment.java"
s = f.read_text(encoding="utf-8")
s, n = re.subn(r"(    public void onResume\(\) \{\n)", lambda m: m[1] + f"        {L}onFragmentResume(this);\n", s)
if n != 1: sys.exit("BaseFragment.onResume topilmadi")
f.write_text(s, encoding="utf-8")
patch(J / "messenger/MessagesController.java",
    ("            if (accountInstance.getMessagesController().isNewsOnlyDialog(dialogId)) return false;\n",
     f"            if ({L}isHidden(accountInstance.getCurrentAccount(), dialogId)) return false;\n            if (accountInstance.getMessagesController().isNewsOnlyDialog(dialogId)) return false;\n", 1),
    ("            TLGen_Dialog d = allDialogs.get(a);\n            if (d instanceof TLGen_Dialog_dialog) {\n                ArrayList<MessageObject> messageObjects = dialogMessage.get(d.id);\n",
     f"            TLGen_Dialog d = allDialogs.get(a);\n            if ({L}isHidden(currentAccount, d.id)) {{\n                continue;\n            }}\n            if (d instanceof TLGen_Dialog_dialog) {{\n                ArrayList<MessageObject> messageObjects = dialogMessage.get(d.id);\n", 1))
patch(J / "messenger/MessagesStorage.java",
    ("                int folderId = cursor.intValue(1);\n                long did = cursor.longValue(0);\n                int unread;\n",
     f"                int folderId = cursor.intValue(1);\n                long did = cursor.longValue(0);\n                if ({L}isHidden(currentAccount, did)) {{\n                    continue;\n                }}\n                int unread;\n", 1),
    ("                Integer count = array.valueAt(a);\n                if (read && count != 0 || !read && count == 0) {\n                    continue;\n                }\n                long did = array.keyAt(a);\n",
     f"                Integer count = array.valueAt(a);\n                if (read && count != 0 || !read && count == 0 || {L}isHidden(currentAccount, array.keyAt(a))) {{\n                    continue;\n                }}\n                long did = array.keyAt(a);\n", 1))
f = J / "messenger/NotificationsController.java"
patch(f,
    ("                int mid = messageObject.getId();\n                long randomId = messageObject.isFcmMessage()",
     f"                if ({L}isHidden(currentAccount, messageObject.getDialogId())) {{\n                    continue;\n                }}\n                int mid = messageObject.getId();\n                long randomId = messageObject.isFcmMessage()", 1),
    ("                long dialog_id = dialogs.keyAt(a);\n                int index = settingsCache.indexOfKey(dialog_id);\n",
     f"                long dialog_id = dialogs.keyAt(a);\n                if ({L}isHidden(currentAccount, dialog_id)) {{\n                    continue;\n                }}\n                int index = settingsCache.indexOfKey(dialog_id);\n", 1),
    ("                int newCount = dialogsToUpdate.get(dialogId);\n                boolean forum = false;\n",
     f"                int newCount = {L}isHidden(currentAccount, dialogId) ? 0 : dialogsToUpdate.get(dialogId);\n                boolean forum = false;\n", 1),
    ("                    long original_dialog_id = dialog_id;\n", f"                    long original_dialog_id = dialog_id;\n                    if ({L}isHidden(currentAccount, dialog_id)) {{\n                        continue;\n                    }}\n", None),
    ("        if (AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter) {\n            return LocaleController.getString(R.string.NotificationHiddenMessage);",
     f"        if (AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter || {L}hideContent(currentAccount, messageObject.getDialogId())) {{\n            return LocaleController.getString(R.string.NotificationHiddenMessage);", 1),
    ("        if (AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter) {\n            return LocaleController.getString(R.string.YouHaveNewMessage);",
     f"        if (AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter || {L}hideContent(currentAccount, messageObject.getDialogId())) {{\n            return LocaleController.getString(R.string.YouHaveNewMessage);", 1),
    ("            boolean passcode = AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter;\n            final boolean allowSummary",
     f"            boolean passcode = AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter || {L}hideContent(currentAccount, dialog_id);\n            final boolean allowSummary", 1),
    ("                if (AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter) {\n                    photoPath = null;",
     f"                if (AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter || {L}hideContent(currentAccount, dialog_id)) {{\n                    photoPath = null;", 1),
    ("        boolean waitingForPasscode = AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter;\n",
     "        final boolean waitingForPasscodeAll = AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter;\n", 1),
    ('" waitingForPasscode=" + waitingForPasscode + "', '" waitingForPasscode=" + waitingForPasscodeAll + "', 1),
    ("                maxId = messageObjects.get(0).getId();\n                lastMessageObject = messageObjects.get(0);\n            }\n",
     f"                maxId = messageObjects.get(0).getId();\n                lastMessageObject = messageObjects.get(0);\n            }}\n            final boolean waitingForPasscode = waitingForPasscodeAll || {L}hideContent(currentAccount, dialogId);\n", 1))
patch(J / "ui/Cells/DialogCell.java", (
    "        try {\n            CharSequence messageStringFinal;\n",
    f"        if ({L}isLocked(currentAccount, currentDialogId)) {{\n            messageString = \"🔒 Qulflangan chat\";\n            messageNameString = null;\n            messageNameLayout = null;\n            typingLayout = null;\n            buttonLayout = null;\n            thumbsCount = 0;\n        }}\n"
    "        try {\n            CharSequence messageStringFinal;\n", 1))
patch(J / "ui/Adapters/DialogsSearchAdapter.java",
    ("    private boolean filter(Object obj) {\n", f"    private boolean filter(Object obj) {{\n        if ({L}isSearchHidden(currentAccount, obj)) {{\n            return false;\n        }}\n", 1),
    ("                            searchResultMessages.add(msg);\n", f"                            if ({L}hideContent(currentAccount, msg.getDialogId())) {{\n                                continue;\n                            }}\n                            searchResultMessages.add(msg);\n", 1))
patch(J / "ui/DialogsActivity.java", (
    "            return clickHelper.onTouchEvent(this, ev) || super.dispatchTouchEvent(ev);\n",
    f"            {G}HiddenChatsActivity.onTouch(DialogsActivity.this, this, ev, !onlySelect && folderId == 0 && communityId == 0 && !inPreviewMode && !actionBar.isActionModeShowed() && !actionBar.isSearchFieldVisible());\n"
    "            return clickHelper.onTouchEvent(this, ev) || super.dispatchTouchEvent(ev);\n", 1))

# 4c. Tasdiqlar va APK yorlig'i
patch(J / "ui/Components/ChatActivityEnterView.java",
    ("            if (allowConfirmFinal && showConfirmAlert(() -> {\n",
     f"            if (allowConfirmFinal && {G}GramHooks.confirmSend(getContext(), messageEditText == null ? \"\" : messageEditText.getTextToUse(), () -> sendMessageInternal(notify, scheduleDate, scheduleRepeatPeriod, payStars, false))) {{\n                return;\n            }}\n"
     "            if (allowConfirmFinal && showConfirmAlert(() -> {\n", 1),
    ("    public void onStickerSelected(TLRPC.Document sticker, String query, Object parent, MessageObject.SendAnimationData sendAnimationData, boolean clearsInputField, boolean notify, int scheduleDate, int scheduleRepeatPeriod) {\n        if (isLiveComment) return;\n",
     "    public void onStickerSelected(TLRPC.Document sticker, String query, Object parent, MessageObject.SendAnimationData sendAnimationData, boolean clearsInputField, boolean notify, int scheduleDate, int scheduleRepeatPeriod) {\n        if (isLiveComment) return;\n"
     f"        if (!{G}GramHooks.stickerConfirmed && {G}GramHooks.confirmSend(getContext(), \"Stiker yuboriladi.\", () -> {{\n            {G}GramHooks.stickerConfirmed = true;\n            try {{\n                onStickerSelected(sticker, query, parent, sendAnimationData, clearsInputField, notify, scheduleDate, scheduleRepeatPeriod);\n            }} finally {{\n                {G}GramHooks.stickerConfirmed = false;\n            }}\n        }})) {{\n            return;\n        }}\n", 1))
patch(J / "ui/Components/voip/VoIPHelper.java", (
    "	public static void startCall(TLGen_User user, boolean videoCall, boolean canVideoCall, final Activity activity, TLGen_UserFull userFull, AccountInstance accountInstance) {\n",
    "	public static void startCall(TLGen_User user, boolean videoCall, boolean canVideoCall, final Activity activity, TLGen_UserFull userFull, AccountInstance accountInstance) {\n"
    f"		if (user != null && {G}GramHooks.confirmCall(activity, org.telegram.messenger.UserObject.getUserName(user), videoCall, () -> startCall(user, videoCall, canVideoCall, activity, userFull, accountInstance))) {{\n			return;\n		}}\n", 1))
patch(J / "ui/Cells/ChatMessageCell.java", (
    "            CharSequence str2 = TextUtils.ellipsize(str, Theme.chat_infoPaint, infoWidth, TextUtils.TruncateAt.END);\n            try {\n                if (infoWidth < 0) {\n                    infoWidth = dp(10);",
    f"            final CharSequence apkInfo = {G}GramHooks.apkInfo(FileLoader.getDocumentFileName(documentAttach), AndroidUtilities.formatFileSize(documentAttach.size));\n"
    "            if (apkInfo != null) {\n                infoWidth = Math.min(maxWidth - dp(30), (int) Math.ceil(Theme.chat_infoPaint.measureText(apkInfo.toString())));\n            }\n"
    "            CharSequence str2 = TextUtils.ellipsize(apkInfo != null ? apkInfo : str, Theme.chat_infoPaint, infoWidth, TextUtils.TruncateAt.END);\n            try {\n                if (infoWidth < 0) {\n                    infoWidth = dp(10);", 1))
f = J / "ui/LauncherIconController.java"  # belgilar o'zimizniki, hammasi bepul
s = f.read_text(encoding="utf-8")
s, n = re.subn(r"(R\.string\.AppIcon\w+), true\)", r"\1)", s)
if n != 3: sys.exit("LauncherIconController o'zgargan")
f.write_text(s, encoding="utf-8")

# 4d. Ghost, anonim story, o'chirilgan xabarlar, bir martalik media, cheklovlarsiz va reklamasiz
C = G + "GramConfig."
patch(J / "messenger/MessagesController.java",
    ("            if (!ignoreSetOnline && getConnectionsManager().getPauseTime() == 0 && ApplicationLoader.isScreenOn && !ApplicationLoader.mainInterfacePausedStageQueue) {\n",
     f"            if (!ignoreSetOnline && !{C}noOnline() && getConnectionsManager().getPauseTime() == 0 && ApplicationLoader.isScreenOn && !ApplicationLoader.mainInterfacePausedStageQueue) {{\n", 1),
    ("        if (!DialogObject.isEncryptedDialog(dialogId)) {\n            TLMethod_messages_setTyping req = new TLMethod_messages_setTyping();\n",
     f"        if ({C}noTyping()) {{\n            return false;\n        }}\n        if (!DialogObject.isEncryptedDialog(dialogId)) {{\n            TLMethod_messages_setTyping req = new TLMethod_messages_setTyping();\n", 1),
    ("        if (createReadTask) {\n            Utilities.stageQueue.postRunnable(() -> {\n",
     f"        if (createReadTask && !{C}noRead()) {{\n            Utilities.stageQueue.postRunnable(() -> {{\n", 1),
    ("    public void markMessageContentAsRead(MessageObject messageObject) {\n        if (messageObject.scheduled) {\n            return;\n        }\n",
     "    public void markMessageContentAsRead(MessageObject messageObject) {\n        if (messageObject.scheduled) {\n            return;\n        }\n"
     f"        if (messageObject.isSecretMedia() && {C}isOn({C}KEEP_ONCE_MEDIA)) {{\n            return;\n        }}\n"
     f"        if ({C}noRead()) {{\n            return;\n        }}\n", 1),
    ("    public boolean isChatNoForwards(TLGen_Chat chat) {\n        if (chat == null) {\n",
     f"    public boolean isChatNoForwards(TLGen_Chat chat) {{\n        if ({C}isOn({C}NO_FORWARDS_BYPASS)) return false;\n        if (chat == null) {{\n", 1),
    ("    public boolean isUserNoForwards(TLGen_UserFull userFull) {\n        if (userFull == null) {\n",
     f"    public boolean isUserNoForwards(TLGen_UserFull userFull) {{\n        if ({C}isOn({C}NO_FORWARDS_BYPASS)) return false;\n        if (userFull == null) {{\n", 1),
    ("    public SponsoredMessagesInfo getSponsoredMessages(long dialogId) {\n",
     f"    public SponsoredMessagesInfo getSponsoredMessages(long dialogId) {{\n        if ({C}isOn({C}BLOCK_ADS)) return null;\n", 1),
    ("            } else if (baseUpdate instanceof TLGen_Update_updateDeleteMessages) {\n                TLGen_Update_updateDeleteMessages update = (TLGen_Update_updateDeleteMessages) baseUpdate;\n                if (deletedMessages == null) {\n                    deletedMessages = new LongSparseArray<>();\n                }\n                ArrayList<Integer> arrayList = deletedMessages.get(0);\n                if (arrayList == null) {\n                    arrayList = new ArrayList<>();\n                    deletedMessages.put(0, arrayList);\n                }\n                arrayList.addAll(update.messages);\n",
     "            } else if (baseUpdate instanceof TLGen_Update_updateDeleteMessages) {\n                TLGen_Update_updateDeleteMessages update = (TLGen_Update_updateDeleteMessages) baseUpdate;\n"
     f"                if ({C}isOn({C}SAVE_DELETED)) {{\n                    {G}EditHistory.onRemoteDeleted(currentAccount, 0, update.messages);\n                }} else {{\n"
     "                    if (deletedMessages == null) {\n                        deletedMessages = new LongSparseArray<>();\n                    }\n                    ArrayList<Integer> arrayList = deletedMessages.get(0);\n                    if (arrayList == null) {\n                        arrayList = new ArrayList<>();\n                        deletedMessages.put(0, arrayList);\n                    }\n                    arrayList.addAll(update.messages);\n                }\n", 1),
    ("            } else if (baseUpdate instanceof TLGen_Update_updateDeleteChannelMessages) {\n                TLGen_Update_updateDeleteChannelMessages update = (TLGen_Update_updateDeleteChannelMessages) baseUpdate;\n                if (BuildVars.LOGS_ENABLED) {\n                    FileLog.d(baseUpdate + \" channelId = \" + update.channel_id);\n                }\n                if (deletedMessages == null) {\n                    deletedMessages = new LongSparseArray<>();\n                }\n                long dialogId = -update.channel_id;\n                ArrayList<Integer> arrayList = deletedMessages.get(dialogId);\n                if (arrayList == null) {\n                    arrayList = new ArrayList<>();\n                    deletedMessages.put(dialogId, arrayList);\n                }\n                arrayList.addAll(update.messages);\n",
     "            } else if (baseUpdate instanceof TLGen_Update_updateDeleteChannelMessages) {\n                TLGen_Update_updateDeleteChannelMessages update = (TLGen_Update_updateDeleteChannelMessages) baseUpdate;\n                if (BuildVars.LOGS_ENABLED) {\n                    FileLog.d(baseUpdate + \" channelId = \" + update.channel_id);\n                }\n"
     f"                if ({C}isOn({C}SAVE_DELETED)) {{\n                    {G}EditHistory.onRemoteDeleted(currentAccount, -update.channel_id, update.messages);\n                }} else {{\n"
     "                    if (deletedMessages == null) {\n                        deletedMessages = new LongSparseArray<>();\n                    }\n                    long dialogId = -update.channel_id;\n                    ArrayList<Integer> arrayList = deletedMessages.get(dialogId);\n                    if (arrayList == null) {\n                        arrayList = new ArrayList<>();\n                        deletedMessages.put(dialogId, arrayList);\n                    }\n                    arrayList.addAll(update.messages);\n                }\n", 1))

patch(J / "ui/Stories/StoriesController.java",
    ("            TLMethod_stories_readStories req = new TLMethod_stories_readStories();\n            req.peer = MessagesController.getInstance(currentAccount).getInputPeer(dialogId);\n            req.max_id = storyItem.id;\n            ConnectionsManager.getInstance(currentAccount).sendRequest(req, null);\n",
     f"            if (!{C}noStoryView()) {{\n                TLMethod_stories_readStories req = new TLMethod_stories_readStories();\n                req.peer = MessagesController.getInstance(currentAccount).getInputPeer(dialogId);\n                req.max_id = storyItem.id;\n                ConnectionsManager.getInstance(currentAccount).sendRequest(req, null);\n            }}\n", 1),
    ("            TLMethod_stories_incrementStoryViews req = new TLMethod_stories_incrementStoryViews();\n            req.peer = MessagesController.getInstance(currentAccount).getInputPeer(dialogId);\n            req.id.add(storyId);\n            ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> {});\n",
     f"            if (!{C}noStoryView()) {{\n                TLMethod_stories_incrementStoryViews req = new TLMethod_stories_incrementStoryViews();\n                req.peer = MessagesController.getInstance(currentAccount).getInputPeer(dialogId);\n                req.id.add(storyId);\n                ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> {{}});\n            }}\n", 1))

patch(J / "messenger/MessagesStorage.java",
    ("                if (arrayList != null) {\n                    emptyMessagesMedia(dialogId, arrayList);\n                }\n",
     f"                if (arrayList != null && !{C}isOn({C}KEEP_ONCE_MEDIA)) {{\n                    emptyMessagesMedia(dialogId, arrayList);\n                }}\n", 1),
    ("                    for (int a = 0, N = toTask.size(); a < N; a++) {\n                        createTaskForSecretMedia(toTask.keyAt(a), toTask.valueAt(a));\n                    }\n",
     f"                    if (!{C}isOn({C}KEEP_ONCE_MEDIA)) {{\n                        for (int a = 0, N = toTask.size(); a < N; a++) {{\n                            createTaskForSecretMedia(toTask.keyAt(a), toTask.valueAt(a));\n                        }}\n                    }}\n", 1))

patch(J / "messenger/MessageObject.java",
    ("        } else if (messageOwner.noforwards) {\n            return false;\n",
     f"        }} else if (messageOwner.noforwards && !{C}isOn({C}NO_FORWARDS_BYPASS)) {{\n            return false;\n", 1))

patch(J / "messenger/FlagSecureReason.java",
    ("    public static boolean isSecuredNow(Window window) {\n        return currentSecureReasons != null && currentSecureReasons.get(window) != null;\n    }\n",
     f"    public static boolean isSecuredNow(Window window) {{\n        if ({C}isOn({C}ALLOW_SCREENSHOT)) return false;\n        return currentSecureReasons != null && currentSecureReasons.get(window) != null;\n    }}\n", 1))

patch(J / "messenger/SendMessagesHelper.java",
    ("        if (messages == null || messages.isEmpty()) {\n            return 0;\n        }\n        int sendResult = 0;\n",
     "        if (messages == null || messages.isEmpty()) {\n            return 0;\n        }\n"
     f"        if (({C}isOn({C}FORWARD_NO_AUTHOR) && !forwardFromMyName) || ({C}isOn({C}FORWARD_NO_CAPTION) && (!hideCaption || !forwardFromMyName))) {{\n"
     f"            return sendMessage(messages, peer, forwardFromMyName || {C}isOn({C}FORWARD_NO_AUTHOR) || {C}isOn({C}FORWARD_NO_CAPTION), hideCaption || {C}isOn({C}FORWARD_NO_CAPTION), notify, scheduleDate, scheduleRepeatPeriod, replyToTopMsg, video_timestamp, payStars, monoForumPeerId, suggestionParams);\n"
     "        }\n"
     "        int sendResult = 0;\n", 1))

patch(J / "ui/ChatActivity.java",
    ("    private boolean hasSelectedNoforwardsMessage() {\n        try {\n",
     f"    private boolean hasSelectedNoforwardsMessage() {{\n        if ({C}isOn({C}NO_FORWARDS_BYPASS)) return false;\n        try {{\n", 1),
    ("    private void addSponsoredMessages(boolean animated) {\n",
     f"    private void addSponsoredMessages(boolean animated) {{\n        if ({C}isOn({C}BLOCK_ADS)) return;\n", 1))

patch(J / "ui/PhotoViewer.java",
    ("        final boolean noforwards = messageObject != null && (MessagesController.getInstance(currentAccount).isPeerNoForwards(messageObject.getDialogId()) || (messageObject.messageOwner != null && messageObject.messageOwner.noforwards) || messageObject.hasRevealedExtendedMedia());\n",
     f"        final boolean noforwards = !{C}isOn({C}NO_FORWARDS_BYPASS) && messageObject != null && (MessagesController.getInstance(currentAccount).isPeerNoForwards(messageObject.getDialogId()) || (messageObject.messageOwner != null && messageObject.messageOwner.noforwards) || messageObject.hasRevealedExtendedMedia());\n", 1),
    ("            boolean noforwards = MessagesController.getInstance(currentAccount).isPeerNoForwards(newMessageObject.getDialogId()) || (newMessageObject.messageOwner != null && newMessageObject.messageOwner.noforwards) || newMessageObject.hasRevealedExtendedMedia();\n",
     f"            boolean noforwards = !{C}isOn({C}NO_FORWARDS_BYPASS) && (MessagesController.getInstance(currentAccount).isPeerNoForwards(newMessageObject.getDialogId()) || (newMessageObject.messageOwner != null && newMessageObject.messageOwner.noforwards) || newMessageObject.hasRevealedExtendedMedia());\n", 1),
    ("            final boolean noforwards = newMessageObject != null && (MessagesController.getInstance(currentAccount).isPeerNoForwards(newMessageObject.getDialogId()) || (newMessageObject.messageOwner != null && newMessageObject.messageOwner.noforwards) || newMessageObject.hasRevealedExtendedMedia());\n",
     f"            final boolean noforwards = !{C}isOn({C}NO_FORWARDS_BYPASS) && newMessageObject != null && (MessagesController.getInstance(currentAccount).isPeerNoForwards(newMessageObject.getDialogId()) || (newMessageObject.messageOwner != null && newMessageObject.messageOwner.noforwards) || newMessageObject.hasRevealedExtendedMedia());\n", 1),
    ("            if (isEmbedVideo || newMessageObject.messageOwner.ttl != 0 && newMessageObject.messageOwner.ttl < 60 * 60 || noforwards) {\n",
     f"            if (isEmbedVideo || (!{C}isOn({C}KEEP_ONCE_MEDIA) && newMessageObject.messageOwner.ttl != 0 && newMessageObject.messageOwner.ttl < 60 * 60) || noforwards) {{\n", 1))

patch(J / "ui/Cells/ChatMessageCell.java",
    ("        timeTextWidth = timeWidth = (int) Math.ceil(Theme.chat_timePaint.measureText(currentTimeString, 0, currentTimeString == null ? 0 : currentTimeString.length()));\n",
     f"        currentTimeString = {G}GramHooks.decorateTime(currentMessageObject, currentTimeString);\n"
     "        timeTextWidth = timeWidth = (int) Math.ceil(Theme.chat_timePaint.measureText(currentTimeString, 0, currentTimeString == null ? 0 : currentTimeString.length()));\n", 1))

# 4e. Ghost rejimini Chat sozlamalaridan (ThemeActivity) yoqib-o'chirish
patch(J / "ui/ThemeActivity.java",
    ("    private int raiseToSpeakRow;\n",
     "    private int raiseToSpeakRow;\n    private int ghostModeRow;\n", 1),
    ("        raiseToSpeakRow = -1;\n",
     "        raiseToSpeakRow = -1;\n        ghostModeRow = -1;\n", 1),
    ("            otherHeaderRow = rowCount++;\n",
     "            otherHeaderRow = rowCount++;\n            ghostModeRow = rowCount++;\n", 1),
    ("            } else if (position == raiseToSpeakRow) {\n                SharedConfig.toggleRaiseToSpeak();\n",
     f"            }} else if (position == ghostModeRow) {{\n                boolean ghostOn = {C}toggle({C}GHOST_MODE);\n                if (view instanceof TextCheckCell) {{\n                    ((TextCheckCell) view).setChecked(ghostOn);\n                }}\n            }} else if (position == raiseToSpeakRow) {{\n                SharedConfig.toggleRaiseToSpeak();\n", 1),
    ("                    } else if (position == raiseToSpeakRow) {\n",
     f"                    }} else if (position == ghostModeRow) {{\n                        textCheckCell.setTextAndValueAndCheck(\"Ghost rejimi\", \"Onlayn, «yozyapti» va «oʻqildi» yashiriladi\", {C}isOn({C}GHOST_MODE), true, true);\n                    }} else if (position == raiseToSpeakRow) {{\n", 1),
    ("            } else if (position == scheduleLocationRow || position == sendByEnterRow ||\n",
     "            } else if (position == ghostModeRow || position == scheduleLocationRow || position == sendByEnterRow ||\n", 1))

# 5. Nom, tungi mavzu, kirish oynasi (rasmiy intro o'rniga)
patch(J / "messenger/LocaleController.java", (
    "    private String getStringInternal(String key, String fallback, int res) {\n",
    f"    private String getStringInternal(String key, String fallback, int res) {{\n        if (res == R.string.AppName) return {G}GramConfig.APP_NAME;\n", 1),
    ("    private String getStringV2(String key, @StringRes int stringRes, String fallback) {\n",
     f"    private String getStringV2(String key, @StringRes int stringRes, String fallback) {{\n        return {G}GramHooks.uiText(getStringRaw(key, stringRes, fallback), currentLocaleInfo);\n    }}\n\n"
     "    private String getStringRaw(String key, @StringRes int stringRes, String fallback) {\n", 1))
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
    ("new IntroActivity().setOnLogout()", "new LoginActivity()", 1),
    ("    protected void onPause() {\n        super.onPause();\n", f"    protected void onPause() {{\n        super.onPause();\n        {G}GramHooks.onActivityPause(this);\n", 1),
    ("    protected void onResume() {\n        super.onResume();\n", f"    protected void onResume() {{\n        super.onResume();\n        {G}GramHooks.onActivityResume(this);\n", 1))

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

# 7. Belgi: logo.png yoki logo_harfi berilmasa rasmiy Telegram logosi o'zi qoladi
if (HERE / "logo.png").exists() or CFG.get("logo_harfi", "").strip():
    subprocess.run([sys.executable, str(HERE / "tools/icons.py"), str(MOD), NAME, CFG["logo_harfi"]], check=True)
else:
    print("Rasmiy Telegram logosi saqlab qolindi")
print("Tayyor:", NAME, PKG, ABI)
