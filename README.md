# Moon VPN

<div dir="rtl">

**Moon VPN** یک فیلترشکن رایگان، متن‌باز و سریع برای اندروید است که هسته‌ی آن **Xray-core** است و از پروتکل‌های VLESS، VMess، Trojan و Shadowsocks (کانفیگ‌های V2Ray / v2rayNG / NPV) پشتیبانی می‌کند.

- ۱۰۰٪ رایگان، بدون تبلیغات، بدون ثبت‌نام و بدون جمع‌آوری اطلاعات
- رابط کاربری تیره و مدرن با پشتیبانی کامل از **فارسی** و انگلیسی
- حالت VPN (TUN) با مسیریابی کامل از پروکسی (Global)
- دریافت خودکار کانفیگ‌های رایگان از کانال‌های عمومی تلگرام و لینک‌های اشتراک، **هر روز به‌صورت خودکار**
- تست پینگ سرورها، جستجو، افزودن کانفیگ دستی، حذف و انتخاب سرور
- **اعلان به‌روزرسانی درون‌برنامه‌ای**: با هر نسخه‌ی جدید، پیام به‌روزرسانی نمایش داده می‌شود و می‌توانید همان‌جا فایل APK را دانلود و نصب کنید
- دارای مجوز GPL-3.0

## دریافت و نصب

از صفحه‌ی [Releases](../../releases) آخرین نسخه را دانلود کنید:

| فایل | مناسب برای |
|---|---|
| `MoonVPN-<version>-arm64-v8a.apk` | تقریباً همه‌ی گوشی‌های اندروید امروزی (۶۴ بیتی) |
| `MoonVPN-<version>-armeabi-v7a.apk` | گوشی‌های قدیمی‌تر ۳۲ بیتی |
| `MoonVPN-<version>-x86_64.apk` | شبیه‌سازها (Emulator) |
| `MoonVPN-<version>-universal.apk` | همه‌ی معماری‌ها (حجم بیشتر) |

نیازمندی: اندروید ۷.۰ (API 24) یا بالاتر.

پس از دانلود، فایل APK را نصب کنید. بار اول هنگام اتصال، اندروید اجازه‌ی ساخت VPN را از شما می‌پرسد؛ آن را تأیید کنید. برای نصب نسخه‌های به‌روز از داخل برنامه، باید یک بار گزینه‌ی «نصب برنامه‌های ناشناس» (Install unknown apps) را برای Moon VPN فعال کنید.

## نحوه‌ی استفاده

1. برنامه را باز کنید. در اولین اجرا، کانفیگ‌ها به‌صورت خودکار از کانال‌های تلگرام و اشتراک‌های تنظیم‌شده دریافت می‌شوند.
2. دکمه‌ی بزرگ روشن/خاموش را بزنید تا VPN متصل شود. اگر سروری انتخاب نشده باشد، اولین سرور موجود انتخاب می‌شود.
3. با لمس کارت سرور یا دکمه‌ی «سرورها» می‌توانید لیست سرورها را ببینید، جستجو کنید، پینگ بگیرید، سرور دلخواه را انتخاب کنید، کانفیگ جدید اضافه کنید یا با نگه‌داشتن روی هر سرور آن را حذف کنید.
4. دکمه‌ی «به‌روزرسانی کانفیگ‌ها» در صفحه‌ی اصلی (یا کشیدن به پایین در صفحه‌ی سرورها) لیست سرورها را فوراً تازه می‌کند.

## منابع کانفیگ

- **کانال‌های عمومی تلگرام**: به‌صورت پیش‌فرض از چند کانال عمومی که کانفیگ رایگان منتشر می‌کنند خوانده می‌شود. برنامه صفحه‌ی عمومی `https://t.me/s/<channel>` را می‌خواند و لینک‌های `vless://`، `vmess://`، `trojan://` و `ss://` را استخراج می‌کند. در تنظیمات می‌توانید کانال اضافه یا حذف کنید (فقط کانال‌های **عمومی** قابل خواندن هستند؛ کانال‌های خصوصی یا لینک‌های دعوت پشتیبانی نمی‌شوند).
- **لینک اشتراک (Subscription)**: آدرس‌های اشتراک (متن ساده یا Base64) را در تنظیمات اضافه کنید.
- **کانفیگ دستی**: از دکمه‌ی «افزودن کانفیگ» در صفحه‌ی سرورها می‌توانید لینک دلخواه خودتان را وارد کنید. کانفیگ‌های دستی هنگام به‌روزرسانی خودکار حذف نمی‌شوند.

به‌روزرسانی خودکار هر ۲۴ ساعت یک بار در پس‌زمینه (با WorkManager و فقط وقتی اینترنت وصل باشد) انجام می‌شود و در تنظیمات قابل خاموش کردن است.

## به‌روزرسانی برنامه

برنامه در هر اجرا، آخرین نسخه را از صفحه‌ی Releases همین مخزن بررسی می‌کند. اگر نسخه‌ی جدیدتری وجود داشته باشد:

- یک بنر و پیام «به‌روزرسانی موجود است» در صفحه‌ی اصلی نمایش داده می‌شود.
- پنجره‌ی به‌روزرسانی با توضیحات نسخه و حجم فایل باز می‌شود؛ با زدن «دانلود و نصب»، فایل APK مناسب معماری گوشی شما دانلود و نصب می‌شود.
- گزینه‌ی «بعداً» و «نادیده گرفتن این نسخه» هم وجود دارد. همچنین یک اعلان برای نسخه‌های جدید ارسال می‌شود.

## پشتیبانی از پروتکل‌ها

- **VLESS**: TCP، WebSocket، gRPC، XHTTP/SplitHTTP، HTTPUpgrade، H2، mKCP — با TLS و Reality و flow `xtls-rprx-vision`
- **VMess**: WebSocket، TCP (با هدر HTTP)، gRPC، H2، HTTPUpgrade، XHTTP، mKCP — با TLS
- **Trojan**: TLS / Reality روی TCP، WebSocket، gRPC و ...
- **Shadowsocks**: SIP002 و فرمت قدیمی (Base64) — پلاگین‌های SS (مانند v2ray-plugin/obfs) پشتیبانی نمی‌شوند

## تنظیمات

- **مسیریابی**: به‌صورت پیش‌فرض همه‌ی ترافیک از پروکسی عبور می‌کند (Global). گزینه‌ی «دور زدن سایت‌های ایران» (اختیاری، پیش‌فرض خاموش) ترافیک دامنه‌ها و IPهای ایران را مستقیم می‌فرستد.
- **IPv6**: اختیاری (پیش‌فرض خاموش).
- **DNS محلی**: اختیاری؛ درخواست‌های DNS را با سرور DNS انتخابی شما در خود هسته‌ی Xray حل می‌کند.
- **آدرس DNS**: پیش‌فرض `1.1.1.1` (قابل تغییر به هر IP معتبر).
- **به‌روزرسانی خودکار کانفیگ‌ها**: روشن/خاموش.

## ارتباط با سازنده

- تلگرام: [@Sinasrcv](https://t.me/Sinasrcv)
- ایمیل: [farojen212@gmail.com](mailto:farojen212@gmail.com)

## ساخت از سورس

پیش‌نیازها: JDK 17، Android SDK Platform 36 و Build-Tools 36 (متغیر `ANDROID_HOME` یا فایل `local.properties` را تنظیم کنید).

```bash
# ساخت نسخه‌ی آزمایشی
./gradlew assembleDebug

# اجرای تست‌های واحد
./gradlew testDebugUnitTest

# ساخت نسخه‌ی انتشار (نیازمند فایل key.properties و کلید امضا)
./gradlew assembleRelease
```

برای امضای نسخه‌ی انتشار، فایل `key.properties` در ریشه‌ی پروژه با این کلیدها بسازید (این فایل و پوشه‌ی `.keys` در گیت نادیده گرفته می‌شوند):

```properties
storeFile=../.keys/moonvpn.jks
storePassword=...
keyAlias=moonvpn
keyPassword=...
```

خروجی‌های نسخه‌ی انتشار در `app/build/outputs/apk/release/` ساخته می‌شوند (`arm64-v8a`، `armeabi-v7a`، `x86_64` و `universal`).

ساختار پروژه:

```
app/src/main/java/com/moonvpn/app/
  core/       پارس لینک‌های اشتراک، ساخت کانفیگ Xray، دریافت کانفیگ از تلگرام/اشتراک، ذخیره‌سازی
  service/    سرویس VPN (TUN) و وضعیت اتصال
  update/     بررسی به‌روزرسانی GitHub، دانلود و نصب APK، کارگر روزانه
  ui/         صفحه‌ی اصلی، سرورها، تنظیمات و دیالوگ‌ها
  util/       اعلان‌ها
```

## محدودیت‌ها و نکات

- برنامه به حساب تلگرام شما وارد نمی‌شود و رمز یا کد ورود نمی‌خواهد؛ فقط کانال‌های **عمومی** را از طریق نسخه‌ی وب تلگرام (`t.me/s/`) می‌خواند.
- کانفیگ‌های رایگان ممکن است بعد از مدتی از کار بیفتند؛ با به‌روزرسانی روزانه، سرورهای جدید جایگزین می‌شوند.
- این برنامه فقط یک کلاینت است و هیچ سرور یا اشتراکی ارائه نمی‌دهد.
- لطفاً فقط از کانفیگ‌ها و سرویس‌های قانونی استفاده کنید و قوانین محل زندگی خود را رعایت کنید.

## اعتبارها و مجوز

- هسته‌ی اتصال: [Xray-core](https://github.com/XTLS/Xray-core) از طریق [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite)
- الهام گرفته از [v2rayNG](https://github.com/2dust/v2rayNG) و کلاینت‌های محبوب VPN
- مجوز: [GPL-3.0](LICENSE)

</div>

---

## English

**Moon VPN** is a free, open-source Android VPN client powered by **Xray-core**. It supports VLESS, VMess, Trojan and Shadowsocks share links (V2Ray / v2rayNG / NPV configs).

### Features

- 100% free, no ads, no account, no analytics
- Dark Material UI with full Persian (RTL) and English localization
- VPN (TUN) service using Xray's built-in tun inbound; global routing by default, optional "Bypass Iran" routing, optional IPv6 and local DNS
- Automatic daily config refresh from public Telegram channels (via `https://t.me/s/<channel>`) and subscription URLs, scheduled with WorkManager; manual refresh any time
- Server list with search, latency test (ping), manual "Add config" dialog, long-press delete
- **In-app updates**: checks GitHub Releases (`farojen212-collab/MoonVPN`), shows a banner/notification and a dialog with release notes and size, downloads the APK matching the device ABI with progress, and launches the system installer (with "Later" and "Skip this version" options)

### Download

Grab the latest APK from [Releases](../../releases):

| File | Target |
|---|---|
| `MoonVPN-<version>-arm64-v8a.apk` | Most modern (64-bit) Android phones |
| `MoonVPN-<version>-armeabi-v7a.apk` | Older 32-bit devices |
| `MoonVPN-<version>-x86_64.apk` | Emulators |
| `MoonVPN-<version>-universal.apk` | All ABIs (larger) |

Requires Android 7.0 (API 24) or newer.

### Usage

1. Open the app. On first launch configs are fetched automatically from the configured public Telegram channels and subscriptions.
2. Tap the big power button to connect. If no server is selected, the first available one is picked.
3. Tap the server card or "Servers" to view, search, ping, select, add (share link) or delete (long-press) profiles.
4. Tap "Refresh configs" on the home screen (or pull to refresh on the Servers screen) to update the list immediately.

### Config sources

- **Public Telegram channels** (default list included): the app reads the public web preview `https://t.me/s/<channel>` and extracts `vless://`, `vmess://`, `trojan://` and `ss://` links. Only public channels work; private channels/invite links are not supported. Channels are editable in Settings.
- **Subscription URLs**: plain-text or Base64-encoded subscription bodies, editable in Settings.
- **Manual configs**: share links added by hand are kept across automatic refreshes.

### Contact

- Telegram: [@Sinasrcv](https://t.me/Sinasrcv)
- Email: [farojen212@gmail.com](mailto:farojen212@gmail.com)

### Build

Requirements: JDK 17, Android SDK Platform 36, Build-Tools 36.

```bash
./gradlew assembleDebug        # debug APK
./gradlew testDebugUnitTest    # unit tests
./gradlew assembleRelease      # signed release (requires key.properties + keystore)
```

### Notes

- The app never logs into a Telegram account; it only reads public channel previews.
- Free public configs may stop working over time; the daily refresh replaces them.
- Moon VPN is only a client and does not provide servers or subscriptions.
- Use it only for lawful purposes and in accordance with the laws that apply to you.

### Credits & License

- Core: [Xray-core](https://github.com/XTLS/Xray-core) via [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite)
- Inspired by [v2rayNG](https://github.com/2dust/v2rayNG) and popular VPN clients
- License: [GPL-3.0](LICENSE)
