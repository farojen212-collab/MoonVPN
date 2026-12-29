# Moon VPN

<div dir="rtl">

**Moon VPN** یک فیلترشکن رایگان، متن‌باز و سریع برای اندروید است که پنج موتور اتصال دارد: **Xray-core** (پروتکل‌های VLESS، VMess، Trojan، Shadowsocks و WireGuard — کانفیگ‌های V2Ray / v2rayNG / NPV)، **Psiphon**، **Cloudflare WARP**، **Tor** و **Geph**.

- ۱۰۰٪ رایگان، بدون تبلیغات، بدون ثبت‌نام و بدون جمع‌آوری اطلاعات
- رابط کاربری تیره و مدرن با پشتیبانی کامل از **فارسی** و انگلیسی
- صفحه‌ی اصلی به سبک کلاینت‌های چندموتوره: کارت موتور، دکمه‌ی بزرگ اتصال، سرعت و حجم، کارت سرور، جستجو و شبکه‌ی کاشی‌ها (Psiphon، WARP، Xray، سرورها، Tor، Geph، Lantern، Turbo، Argo Plus، Mami، برنامه‌ها، به‌روزرسانی، تنظیمات، پشتیبانی)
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
2. موتور دلخواه را از شبکه‌ی کاشی‌های صفحه‌ی اصلی انتخاب کنید (Psiphon، WARP، Tor، Geph یا Xray) و دکمه‌ی بزرگ روشن/خاموش را بزنید تا VPN متصل شود. اگر سروری انتخاب نشده باشد، اولین سرور موجود انتخاب می‌شود.
3. با لمس کارت سرور یا دکمه‌ی «سرورها» می‌توانید لیست سرورها را ببینید، جستجو کنید، پینگ بگیرید، سرور دلخواه را انتخاب کنید، کانفیگ جدید اضافه کنید یا با نگه‌داشتن روی هر سرور آن را حذف کنید.
4. دکمه‌ی «به‌روزرسانی کانفیگ‌ها» در صفحه‌ی اصلی (یا کشیدن به پایین در صفحه‌ی سرورها) لیست سرورها را فوراً تازه می‌کند.
5. کادر جستجوی بالای کاشی‌ها، کاشی‌ها را بر اساس نام فارسی/انگلیسی فیلتر می‌کند.

## موتورهای اتصال

| موتور | توضیح | هزینه |
|---|---|---|
| **Xray** | کانفیگ‌های VLESS / VMess / Trojan / Shadowsocks / WireGuard که از کانال‌های عمومی تلگرام، اشتراک‌ها و لیست‌های عمومی WireGuard دریافت می‌شوند | رایگان |
| **Psiphon** | کتابخانه‌ی رسمی Psiphon (psiphon-tunnel-core) همراه با سرورلیست رسمی داخل برنامه؛ در پروسه‌ی جداگانه اجرا می‌شود و ترافیک از طریق Xray به پروکسی SOCKS محلی آن هدایت می‌شود | رایگان |
| **Cloudflare WARP** | ثبت‌نام خودکار حساب رایگان WARP و اتصال WireGuard از طریق هسته‌ی Xray | رایگان |
| **Tor** | هسته‌ی Tor (نسخه‌ی ۰.۴.۹ از Orbot) به‌صورت پروسه‌ی جداگانه؛ ترافیک از پروکسی SOCKS محلی آن عبور می‌کند. **بدون پل** (Bridge) و بدون ترنسپورت‌های obfs4/meek/snowflake | رایگان |
| **Geph** | موتور رسمی Geph 5 به‌صورت پروسه‌ی جداگانه؛ حساب رایگان (پازل اثبات کار) روی خود گوشی ساخته می‌شود، بدون ایمیل و بدون رمز | رایگان |

Psiphon، WARP، Tor و Geph به هیچ کانفیگ یا اشتراکی نیاز ندارند؛ فقط موتور را انتخاب کنید و وصل شوید. بار اول در Geph ساخت حساب رایگان ممکن است چند دقیقه طول بکشد.

## سایر برنامه‌ها (هاب برنامه‌ها)

صفحه‌ی «برنامه‌ها» فهرستی از ابزارهای رایگان و شناخته‌شده‌ی عبور از فیلترینگ را نشان می‌دهد. برنامه‌هایی که موتور متن‌باز و قابل‌جاسازی دارند (Orbot، برنامه‌ی رسمی Geph، Lantern، Proton VPN، Windscribe، Outline، OpenVPN Connect) از طریق گوگل‌پلی یا سایت رسمی نصب می‌شوند و Moon VPN آن‌ها را باز می‌کند.

**Turbo VPN**، **Argo Plus** و **Mami VPN** برنامه‌ها یا سرویس‌های اختصاصی و بسته هستند (Argo Plus و Mami سرویس‌های خصوصی خودِ MLM VPN هستند) و کد یا سروری برای استفاده‌ی رایگان در اختیار برنامه‌های دیگر نمی‌گذارند؛ به همین دلیل Moon VPN آن‌ها را فقط به‌عنوان اطلاعات و لینک معرفی می‌کند و موتوری برایشان ارائه نمی‌دهد.

## منابع کانفیگ

- **کانال‌های عمومی تلگرام**: به‌صورت پیش‌فرض از چند کانال عمومی که کانفیگ رایگان منتشر می‌کنند خوانده می‌شود. برنامه صفحه‌ی عمومی `https://t.me/s/<channel>` را می‌خواند و لینک‌های `vless://`، `vmess://`، `trojan://`، `ss://` و `wireguard://` را استخراج می‌کند. در تنظیمات می‌توانید کانال اضافه یا حذف کنید (فقط کانال‌های **عمومی** قابل خواندن هستند؛ کانال‌های خصوصی یا لینک‌های دعوت پشتیبانی نمی‌شوند).
- **لینک اشتراک (Subscription)**: آدرس‌های اشتراک (متن ساده یا Base64) را در تنظیمات اضافه کنید.
- **لیست‌های عمومی WireGuard رایگان**: چند لیست عمومی روی GitHub به‌صورت خودکار خوانده می‌شوند و حداکثر ۱۰۰ سرور WireGuard ساده به لیست سرورها اضافه می‌شود (لینک‌های AmneziaWG رد می‌شوند).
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
- **WireGuard**: لینک‌های `wireguard://` (کلید خصوصی، آدرس، reserved، کلید عمومی، MTU، preshared key) — پارامترهای AmneziaWG (`wnoise`، `wpayloadsize`) پشتیبانی نمی‌شوند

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
  core/       پارس لینک‌های اشتراک، ساخت کانفیگ Xray، دریافت کانفیگ از تلگرام/اشتراک، ذخیره‌سازی، موتورها (Engines)، WARP و X25519، اجرای پروسه‌های بومی (NativeExec) و موتورهای Tor و Geph
  service/    سرویس VPN (TUN)، وضعیت اتصال، سرویس و کلاینت Psiphon (پروسه‌ی جداگانه)
  update/     بررسی به‌روزرسانی GitHub، دانلود و نصب APK، کارگر روزانه
  ui/         صفحه‌ی اصلی، کاشی‌ها، سرورها، هاب برنامه‌ها، تنظیمات و دیالوگ‌ها
  util/       اعلان‌ها
app/src/main/assets/   کانفیگ و سرورلیست رسمی Psiphon و باینری موتور Geph (geph/libgeph-arm.so)
app/src/main/jniLibs/  باینری Tor (libtor.so برای arm64-v8a و armeabi-v7a)
app/libs/              libv2ray.aar و psiphon-repacked.aar
tools/repack_psiphon.py  اسکریپت بازبسته‌بندی کتابخانه‌ی Psiphon (تغییر نام پکیج‌ها تا دو runtime گو در یک APK قرار بگیرند)
```

## محدودیت‌ها و نکات

- برنامه به حساب تلگرام شما وارد نمی‌شود و رمز یا کد ورود نمی‌خواهد؛ فقط کانال‌های **عمومی** را از طریق نسخه‌ی وب تلگرام (`t.me/s/`) می‌خواند.
- موتورهای Psiphon، WARP، Tor و Geph به سرورهای خودِ آن سرویس‌ها متصل می‌شوند و در برخی شبکه‌ها ممکن است مسدود باشند؛ در آن صورت از موتور Xray و کانفیگ‌های رایگان استفاده کنید.
- موتور Tor فقط اتصال مستقیم دارد (بدون پل و بدون obfs4/meek/snowflake) و ترافیک UDP ممکن است از آن عبور نکند.
- موتور Geph از نسخه‌ی ۳۲ بیتی ARM موتور رسمی استفاده می‌کند و از طریق لینکر سیستم اجرا می‌شود؛ روی دستگاه‌هایی که `/system/bin/linker` ندارند در دسترس نیست. Tor روی معماری x86_64 در دسترس نیست.
- کانفیگ‌های رایگان ممکن است بعد از مدتی از کار بیفتند؛ با به‌روزرسانی روزانه، سرورهای جدید جایگزین می‌شوند.
- موتورهای Tor و Geph روی دستگاه واقعی آزمایش نشده‌اند (فقط ساخت و تست‌های واحد انجام شده است)؛ اگر روی گوشی شما کار نکردند، از موتور Xray یا Psiphon استفاده کنید.
- این برنامه فقط یک کلاینت است و هیچ سرور یا اشتراکی ارائه نمی‌دهد.
- لطفاً فقط از کانفیگ‌ها و سرویس‌های قانونی استفاده کنید و قوانین محل زندگی خود را رعایت کنید.

## اعتبارها و مجوز

- هسته‌ی اتصال: [Xray-core](https://github.com/XTLS/Xray-core) از طریق [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite)
- موتور Psiphon: کتابخانه‌ی رسمی [Psiphon](https://psiphon.ca) بر پایه‌ی [psiphon-tunnel-core](https://github.com/Psiphon-Labs/psiphon-tunnel-core) (GPL-3.0) به‌همراه سرورلیست و کانفیگ رسمی
- موتور WARP: سرویس رایگان [Cloudflare WARP](https://one.one.one.one) از طریق API ثبت‌نام عمومی و پروتکل WireGuard در Xray
- موتور Tor: باینری `libtor.so` (Tor 0.4.9.18، BSD-3-Clause، همراه با OpenSSL 3.5.10 به‌صورت استاتیک) از نسخه‌ی رسمی [Orbot](https://github.com/guardianproject/orbot-android) (BSD-3-Clause)
- موتور Geph: باینری رسمی [Geph 5](https://github.com/geph-official/geph5) (MPL-2.0)؛ مقادیر بروکر و کد پروتکل کنترلی اقتباس‌شده از [MLM VPN](https://github.com/mlmvpn) (GPL-3.0)
- لیست‌های عمومی سرورهای رایگان WireGuard روی GitHub (morpheusadam/v2ray-config، Argh73/VpnConfigCollector، Argh94/Proxy-List، Argh94/V2RayAutoConfig، 10ium/VpnClashFaCollector)
- الهام گرفته از [v2rayNG](https://github.com/2dust/v2rayNG) و [MLM VPN](https://github.com/mlmvpn) (GPL-3.0)
- متن کامل مجوزهای مؤلفه‌های همراه: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
- مجوز: [GPL-3.0](LICENSE)

</div>

---

## English

**Moon VPN** is a free, open-source Android VPN client with five connection engines: **Xray-core** (VLESS, VMess, Trojan, Shadowsocks and WireGuard share links — V2Ray / v2rayNG / NPV configs), **Psiphon**, **Cloudflare WARP**, **Tor** and **Geph**.

### Features

- 100% free, no ads, no account, no analytics
- Dark Material UI with full Persian (RTL) and English localization
- Multi-engine home screen: engine card, big power button, live speeds/totals, server card, search box and a tile grid (Psiphon, WARP, Xray, Servers, Tor, Geph, Lantern, Turbo, Argo Plus, Mami, Apps, Update, Settings, Support)
- VPN (TUN) service using Xray's built-in tun inbound; global routing by default, optional "Bypass Iran" routing, optional IPv6 and local DNS
- Automatic daily config refresh from public Telegram channels (via `https://t.me/s/<channel>`) and subscription URLs, scheduled with WorkManager; manual refresh any time
- Server list with search, latency test (ping), manual "Add config" dialog, long-press delete
- **In-app updates**: checks GitHub Releases (`farojen212-collab/MoonVPN`), shows a banner/notification and a dialog with release notes and size, downloads the APK matching the device ABI with progress, and launches the system installer (with "Later" and "Skip this version" options)

### Engines

| Engine | What it does | Cost |
|---|---|---|
| **Xray** | VLESS / VMess / Trojan / Shadowsocks / WireGuard configs fetched from public Telegram channels, subscriptions and public free WireGuard lists | Free |
| **Psiphon** | Official Psiphon library (psiphon-tunnel-core) with the official embedded server list; runs in its own process and traffic is routed through Xray to its local SOCKS proxy | Free |
| **Cloudflare WARP** | Registers a free WARP account automatically and connects with WireGuard inside Xray | Free |
| **Tor** | The Tor core (0.4.9 from Orbot) as a separate process; traffic goes through its local SOCKS proxy. **No bridges** and no obfs4/meek/snowflake transports | Free |
| **Geph** | The official Geph 5 engine as a separate process; a free account (proof-of-work puzzle) is created on the phone itself, no e-mail and no password | Free |

Psiphon, WARP, Tor and Geph need no config or subscription — pick the engine and connect. The first Geph connection may take a few minutes because the free account is created on the device.

### App hub

The "Apps" screen lists well-known free circumvention tools. Tools with an open, embeddable engine (Tor/Orbot, Geph, Lantern, Proton VPN, Windscribe, Outline, OpenVPN Connect) can be installed from Google Play or their official site and opened from Moon VPN.

**Turbo VPN**, **Argo Plus** and **Mami VPN** are proprietary, closed apps/services (Argo Plus and Mami are MLM VPN's own private services). They expose no code or servers for third-party apps, so Moon VPN only lists them as informational entries and does not provide an engine for them.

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
2. Pick an engine from the home tile grid (Psiphon, WARP, Tor, Geph or Xray) and tap the big power button to connect. If no server is selected, the first available one is picked.
3. Tap the server card or "Servers" to view, search, ping, select, add (share link) or delete (long-press) profiles.
4. Tap "Refresh configs" on the home screen (or pull to refresh on the Servers screen) to update the list immediately.
5. The search box above the tiles filters tiles by Persian/English name.

### Config sources

- **Public Telegram channels** (default list included): the app reads the public web preview `https://t.me/s/<channel>` and extracts `vless://`, `vmess://`, `trojan://`, `ss://` and `wireguard://` links. Only public channels work; private channels/invite links are not supported. Channels are editable in Settings.
- **Subscription URLs**: plain-text or Base64-encoded subscription bodies, editable in Settings.
- **Public free WireGuard lists**: a few public GitHub lists are read automatically and up to 100 plain WireGuard servers are added to the server list (AmneziaWG links are rejected).
- **Manual configs**: share links added by hand are kept across automatic refreshes.

### Protocols

- **VLESS**: TCP, WebSocket, gRPC, XHTTP/SplitHTTP, HTTPUpgrade, H2, mKCP — with TLS, Reality and `xtls-rprx-vision` flow
- **VMess**: WebSocket, TCP (HTTP header), gRPC, H2, HTTPUpgrade, XHTTP, mKCP — with TLS
- **Trojan**: TLS / Reality over TCP, WebSocket, gRPC, …
- **Shadowsocks**: SIP002 and the legacy Base64 format — SS plugins (v2ray-plugin/obfs) are not supported
- **WireGuard**: `wireguard://` links (private key, address, reserved, public key, MTU, pre-shared key) — AmneziaWG parameters (`wnoise`, `wpayloadsize`) are not supported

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

`app/libs/psiphon-repacked.aar` is produced from the official `ca.psiphon.aar` by `python -I tools/repack_psiphon.py <ca.psiphon.aar> app/libs/psiphon-repacked.aar` (it renames the gomobile runtime so two Go runtimes can live in one APK).

### Notes

- The app never logs into a Telegram account; it only reads public channel previews.
- Free public configs may stop working over time; the daily refresh replaces them.
- The Tor and Geph engines have not been tried on a physical device (build and unit tests only); if they do not work on your phone, use the Xray or Psiphon engine.
- Psiphon, WARP, Tor and Geph rely on their own networks and may be blocked on some networks; in that case use the Xray engine with free configs.
- The Tor engine is direct-only (no bridges, no obfs4/meek/snowflake) and UDP traffic may not pass through it.
- The Geph engine is the official 32-bit ARM build, started through the system linker, so it is unavailable on devices without `/system/bin/linker` or without 32-bit ARM support. Tor is unavailable on x86_64.
- Moon VPN is only a client and does not provide servers or subscriptions.
- Use it only for lawful purposes and in accordance with the laws that apply to you.

### Credits & License

- Core: [Xray-core](https://github.com/XTLS/Xray-core) via [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite)
- Psiphon engine: official [Psiphon](https://psiphon.ca) library based on [psiphon-tunnel-core](https://github.com/Psiphon-Labs/psiphon-tunnel-core) (GPL-3.0), with the official embedded server list and config
- WARP engine: free [Cloudflare WARP](https://one.one.one.one) service via its public registration API and WireGuard in Xray
- Tor engine: `libtor.so` (Tor 0.4.9.18, BSD-3-Clause, with OpenSSL 3.5.10 statically linked) taken from the official [Orbot](https://github.com/guardianproject/orbot-android) release (BSD-3-Clause)
- Geph engine: official [Geph 5](https://github.com/geph-official/geph5) binary (MPL-2.0); broker values and the control-protocol code are adapted from [MLM VPN](https://github.com/mlmvpn) (GPL-3.0)
- Public free WireGuard server lists on GitHub (morpheusadam/v2ray-config, Argh73/VpnConfigCollector, Argh94/Proxy-List, Argh94/V2RayAutoConfig, 10ium/VpnClashFaCollector)
- Inspired by [v2rayNG](https://github.com/2dust/v2rayNG) and [MLM VPN](https://github.com/mlmvpn) (GPL-3.0)
- Full license texts of the bundled components: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
- License: [GPL-3.0](LICENSE)
