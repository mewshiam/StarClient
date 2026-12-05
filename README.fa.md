<div dir="rtl" align="right">

<div align="center">

<img src="docs/assets/starclient-banner.svg" alt="StarClient Banner" width="100%"/>

<br/><br/>

[English](README.md) · **فارسی (Persian)**

[![Android CI](https://github.com/mewshiam/StarClient/actions/workflows/android.yml/badge.svg)](https://github.com/mewshiam/StarClient/actions/workflows/android.yml)
[![Release](https://img.shields.io/github/v/release/mewshiam/StarClient?display_name=tag&color=4D8AFF)](https://github.com/mewshiam/StarClient/releases)
[![License: AGPL-3.0](https://img.shields.io/badge/License-AGPL--3.0-25DD85.svg)](LICENSE)

*کلاینت متن‌باز **TeamSpeak 6** برای اندروید؛ ترکیبی از هویت بصری تیم‌اسپیک ۶ و Material Design 3 با صدای کم‌تاخیر Opus، حذف نویز هوش مصنوعی، پوشش صوتی شناور (Floating Overlay)، پخش تصویر و صفحه‌نمایش WebRTC، تنظیمات کامل و پشتیبانی بومی از زبان فارسی و چیدمان راست‌به‌چپ (RTL).*

</div>

---

> **سلب مسئولیت**: StarClient یک پروژه غیررسمی و متن‌باز است و هیچ وابستگی یا تاییدی از سوی TeamSpeak Systems GmbH ندارد.

---

## امکانات کلیدی

- **طراحی TeamSpeak 6 + Material Design 3**: پشتیبانی از پوسته‌های **تیره تیم‌اسپیک ۶**، **مشکی AMOLED**، **روشن** و **سیستم**، ۵ رنگ تاکیدی قابل انتخاب، رنگ پویا در اندروید ۱۲+ (Material You)، چیدمان واکنش‌گرا برای گوشی و تبلت و آیکون اختصاصی StarClient.
- **صدا، تشخیص گفتار (VAD) و مسیریابی بلوتوث**:
  - حالت‌های **فشار برای صحبت (PTT)** با لرزش لمسی، **تشخیص خودکار صدا (VAD)** همراه با نمودار زنده سطح میکروفون و تنظیم حساسیت، **همیشه فعال** و **بی‌صدا**.
  - زنجیره پردازش صوتی **StarClient Clarity** شامل حذف کلیک و کیبورد (C++)، هوش مصنوعی **DeepFilterNet** و **RNNoise v0.2**، کدک `libopus` 48kHz، تغییر مسیر صحیح صدا بین بلوتوث، بلندگو و گوشی (VoIP Audio Routing) و تنظیم صدای مجزا برای هر کاربر (۰ تا ۲۰۰٪).
- **پوشش صوتی شناور (Floating Voice Overlay)**: حباب قابل جابه‌جایی مشابه دیسکورد روی سایر برنامه‌ها (یا اختیاری داخل خود برنامه) با نمایش گوینده فعال، دکمه شناور PTT، کارت بازشونده اعضای کانال و کنترل سریع میکروفون/قطع صدا، تنظیم شفافیت و کشیدن برای بستن.
- **کانال‌ها، رنک‌ها، گفتگو و اتصال پایدار**:
  - اتصال بدون نیاز به پورت از طریق DNS SRV (`_ts3._udp`) و TSDNS (`_tsdns._tcp`)، سازگاری با سرورهای **TeaSpeak** و تشخیص خودکار قطع اتصال بی‌صدا (۱۲ ثانیه).
  - نمایش صحیح Spacerهای کانال، گزینه **Subscribe / Subscribe All** برای کانال‌ها، نشانگر زنده صحبت در کنار نام کاربران، پنجره **پروفایل و رنک‌های من** و **مدیریت رنک‌ها** (اعطا و حذف رنک سرور/کانال)، گفتگوی متنی **کانال / سرور / خصوصی** با شمارنده خوانده‌نشده، تلنگر (Poke)، وضعیت غیبت (Away)، تغییر نام در لحظه، پینگ زنده و لینک‌های `ts3server://`.
- **پخش زنده دوربین و صفحه‌نمایش (WebRTC)**: پخش دوربین با انطباق عمودی/افقی، اشتراک‌گذاری صفحه‌نمایش همراه با صدای داخلی بازی‌ها و برنامه‌ها (اندروید ۱۰+)، کنترل درخواست تماشاگران، حالت تمام‌صفحه با بزرگ‌نمایی و تصویر در تصویر (PiP).
- **تنظیمات کامل و پشتیبان‌گیری**: تغییر زبان فوری درون برنامه، مدیریت و پشتیبان‌گیری رمزنگاری‌شده هویت (Android Keystore AES-GCM) و خروجی/ورودی سرورها با قالب JSON.
- **پشتیبانی کامل از فارسی و RTL**: چیدمان استاندارد راست‌به‌چپ برای زبان‌های **فارسی** و **عربی** در کنار **انگلیسی**، **آلمانی**، **اسپانیایی**، **فرانسوی**، **ترکی** و **روسی** با حفظ جهت صحیح نشانی سرورها، پورت‌ها و شناسه‌ها.

---

## دریافت و نصب

آخرین نسخه APK آماده نصب (تفکیک‌شده بر اساس معماری پردازنده مانند `arm64-v8a` یا نسخه `universal`) را از بخش [Releases](https://github.com/mewshiam/StarClient/releases) دریافت کنید یا خروجی آخرین بیلد CI را از [Android CI](https://github.com/mewshiam/StarClient/actions/workflows/android.yml) دانلود نمایید. نسخه‌های رسمی با کلید انتشار یکسان امضا می‌شوند تا به‌روزرسانی روی نسخه قبلی به‌درستی انجام شود.

- **شناسه بسته (Application ID)**: `io.github.mewshiam.starclient`
- **حداقل نسخه اندروید**: Android 8.0 (API 26)
- **نسخه هدف**: Android 15 (API 35) · **Compile SDK**: 37

---

## مستندات فنی

- [راهنمای معماری پروژه](docs/ARCHITECTURE.md)
- [پردازش صدا و سیگنالینگ WebRTC](docs/AUDIO_AND_WEBRTC.md)
- [راهنمای ساخت و انتشار (Build & Release)](docs/BUILDING.md)
- [بومی‌سازی و پشتیبانی RTL](docs/LOCALIZATION_AND_RTL.md)
- [گزارش تغییرات (Changelog)](CHANGELOG.md) · [حریم خصوصی](PRIVACY.md) · [امنیت](SECURITY.md) · [مشارکت](CONTRIBUTING.md)

---

## اعتبارات و مجوز

پروژه StarClient بر پایه پروژه‌های متن‌باز [astrum-go/astrum-ts6](https://github.com/astrum-go/astrum-ts6)، [monet4070/ts3-mobile](https://github.com/monet4070/ts3-mobile) و [Manevolent/ts3j](https://github.com/Manevolent/ts3j) توسعه یافته و تحت مجوز **[GNU AGPL-3.0](LICENSE)** منتشر می‌شود.

</div>
