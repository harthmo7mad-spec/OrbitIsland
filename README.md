<div align="center">

# Orbit Island — جزيرة أوربت التفاعلية

**Dynamic Island for Android & Samsung Galaxy S23 (One UI 8.5)**  
جزيرة تفاعلية سلسة مستوحاة من iOS، مصمّمة خصيصاً لـ **Galaxy S23 / One UI 8.5** — **100% بدون اتصال بالإنترنت**.

[![Release](https://img.shields.io/badge/Release-v1.0.0%20APK-22C55E?style=for-the-badge)](https://github.com/harthmo7mad-spec/OrbitIsland/releases/tag/v1.0.0)
[![Privacy](https://img.shields.io/badge/Internet%20Permission-NONE-0EA5E9?style=for-the-badge)](#الخصوصية-100-بدون-إنترنت)
[![License](https://img.shields.io/badge/License-MIT-7C83FF?style=for-the-badge)](LICENSE)
[![Issues](https://img.shields.io/badge/Issues-Welcome-F59E0B?style=for-the-badge)](https://github.com/harthmo7mad-spec/OrbitIsland/issues)

</div>

---

## معاينة الميزات والواجهات (عربي / English)

> **ملاحظة:** الصور التالية معاينات واجهة UI عالية الدقة مطابقة تماماً لألوان ونصوص وتخطيط شيفرة `Jetpack Compose` (`OrbitTheme.kt` و`DynamicIslandOverlay.kt` و`MainActivity.kt`). نرحب بلقطات الشاشة الحقيقية من أجهزة Galaxy S23 عبر [Issues](https://github.com/harthmo7mad-spec/OrbitIsland/issues).

### 1. الواجهة الرئيسية ومحاكي الاختبار الفوري — Home & Live Simulator

| العربية (RTL) | English (LTR) |
| :---: | :---: |
| ![Orbit Island Home Arabic](docs/screenshots/01-home-dashboard-ar.png) | ![Orbit Island Home English](docs/screenshots/02-home-dashboard-en.png) |

### 2. حالات الجزيرة التفاعلية — Dynamic Island Live States

#### النسخة العربية (Arabic)
![Dynamic Island States Arabic](docs/screenshots/03-island-states-ar.png)

#### English Version
![Dynamic Island States English](docs/screenshots/04-island-states-en.png)

### 3. استوديو التصميم والحركة والفيزياء — Motion & Design Studio (AR / EN)
![Motion & Design Studio Bilingual](docs/screenshots/05-motion-studio-ar-en.png)

### 4. التحكم الآمن في Now Bar و Shizuku — Safe Rollback & Persistence (AR / EN)
![System Now Bar & Shizuku Bilingual](docs/screenshots/06-system-nowbar-shizuku-ar-en.png)

---

## أبرز المميزات (Key Features)
- **خصوصية 100% بدون إنترنت:** تم حذف صلاحيات `INTERNET` و`ACCESS_NETWORK_STATE` و`ACCESS_WIFI_STATE` صراحةً عبر `tools:node="remove"` في [AndroidManifest.xml](app/src/main/AndroidManifest.xml) ويتم فحص الـ APK آلياً عبر `aapt2` في GitHub Actions.
- **توافق دقيق مع Galaxy S23 و One UI 8.5:** محاذاة تلقائية لثقب الكاميرا (`DisplayCutout`)، فراغ أوسط يمنع تغطية الأيقونات بالعدسة، ومناطق أمان لعدم التداخل مع شريط الحالة أو `Now Bar`.
- **تكامل شامل مع الأنشطة الحية:**
  - **مشغّل الوسائط والموسيقى (`MediaSessionManager`):** غلاف الألبوم، 4 أنماط لموجات الصوت، شريط تقدم قابل للسحب، وأزرار التحكم.
  - **المكالمات الواردة والجارية:** مكالمات الهاتف العادية + مكالمات التطبيقات (**واتساب، تيليجرام، ماسنجر، سيجنال، ديسكورد** وغيرها) مع أزرار الرد/الرفض/الكتم/الإنهاء.
  - **المؤقتات وساعة الإيقاف:** عدّاد حي مع حلقة تقدم وأزرار إيقاف مؤقت/استئناف/إنهاء.
  - **وضع الصامت / الاهتزاز / العام + الشحن السريع.**
  - **إشعارات التطبيقات:** أزرار الإجراءات + **رد سريع مباشر (`RemoteInput`)**.
- **حركة وفيزياء متقدمة (Spring Physics Studio):** تحكم كامل بقوة الزنبرك، التخميد، سرعة التلاشي، 5 أنماط للإطار المضيء (`بدون / زجاجي / هالة / شفق سائل / نبض`)، 4 قوالب جاهزة، وإيماءات كاملة.
- **التحكم الآمن في Now Bar والإشعارات العائمة مع ضمان الاستعادة:**
  - نسخة احتياطية دقيقة قبل تعديل أي قيمة (في `SharedPreferences` + `files/system_settings_backup.json`).
  - تعديل رمز `ongoing_activity` فقط داخل `icon_blacklist` دون المساس بباقي الأيقونات.
  - استعادة فورية عبر زر الاستعادة، **مربع الإعدادات السريعة (Quick Settings Tile)**، اختصار التطبيق، أو تلقائياً عند إيقاف الخدمة/إعادة التشغيل.
- **ربط اختياري مع Shizuku:** منح `WRITE_SECURE_SETTINGS`، استثناء التطبيق من وضع السكون، وإعادة تفعيل الخدمات تلقائياً بعد إعادة تشغيل الهاتف (`UserService` الرسمي بقائمة أوامر آمنة).
- **واجهة ثنائية اللغة:** دعم كامل للغة **العربية (RTL)** و**الإنجليزية (LTR)** مع التبديل الفوري من الإعدادات.

---

## التثبيت السريع على Galaxy S23
1. نزّل أحدث نسخة من صفحة **[Releases](https://github.com/harthmo7mad-spec/OrbitIsland/releases/tag/v1.0.0)** (`OrbitIsland-S23-OneUI85.apk`).
2. ثبّت التطبيق وافتحه.
3. من تبويب **الرئيسية** فعّل: **خدمة إمكانية الوصول**، **الوصول إلى الإشعارات**، و**استثناء البطارية**.
4. *(اختياري)* من تبويب **النظام** اربط **Shizuku** لإدارة `Now Bar` وضمان الاستمرار بعد إعادة التشغيل.

## الإبلاغ عن المشاكل والاقتراحات
المشروع مفتوح المصدر بترخيص **[MIT](LICENSE)** — يسعدنا استقبال ملاحظاتك ومقترحاتك في صفحة **[Issues](https://github.com/harthmo7mad-spec/OrbitIsland/issues)**! راجع [CONTRIBUTING.md](CONTRIBUTING.md) للتفاصيل.

## أوامر البناء والتحقق
```bash
# البناء
gradle assembleDebug

# التحقق من خلو ملف APK من صلاحيات الإنترنت
$ANDROID_HOME/build-tools/35.0.0/aapt2 dump permissions app/build/outputs/apk/debug/app-debug.apk
```

## أوامر ADB الاحتياطية للاستعادة الفورية
```bash
adb shell settings delete secure icon_blacklist
adb shell settings put system key_now_bar_servicebox_music 1
adb shell settings put global heads_up_notifications_enabled 1
adb shell settings put global notification_bubbles 1
```
