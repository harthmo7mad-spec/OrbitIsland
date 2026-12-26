# Orbit Island — جزيرة أوربت التفاعلية لنظام Android و One UI 8.5

تطبيق أندرويد أصلي (**Kotlin + Jetpack Compose**) يوفّر جزيرة تفاعلية سلسة مستوحاة من iOS، مُصمّمة خصيصاً لهواتف **Samsung Galaxy S23** وواجهة **One UI 8.5**، مع **خصوصية صارمة بدون أي اتصال بالإنترنت**.

## أبرز المميزات
- **خصوصية 100% (Zero Internet):** تم حذف صلاحيات `INTERNET` و`ACCESS_NETWORK_STATE` و`ACCESS_WIFI_STATE` صراحةً عبر `tools:node="remove"` في [AndroidManifest.xml](app/src/main/AndroidManifest.xml).
- **توافق دقيق مع Galaxy S23 و One UI 8.5:** محاذاة تلقائية لثقب الكاميرا (`DisplayCutout`)، فراغ أوسط يمنع تغطية الأيقونات بالعدسة، ومناطق أمان لعدم التداخل مع شريط الحالة أو `Now Bar`.
- **تكامل شامل مع الأنشطة الحية:**
  - مشغّل الوسائط والموسيقى (`MediaSessionManager`) مع ألبوم الأغنية، موجات الصوت، شريط تقدم قابل للسحب، وأزرار التحكم.
  - المكالمات الواردة والجارية — سواء **مكالمات الهاتف العادية** أو **مكالمات التطبيقات (واتساب، تيليجرام، ماسنجر، سيجنال، ديسكورد وغيرها)** مع أزرار الرد/الرفض/الكتم/الإنهاء.
  - المؤقتات وساعة الإيقاف (ساعة سامسونج/جوجل وأي مؤقت يعتمد على `Chronometer`) مع عدّاد حي وحلقة تقدم وأزرار إيقاف/استئناف.
  - مؤشر وضع **الصامت / الاهتزاز / العام**.
  - إشعارات التطبيقات مع أزرار الإجراءات والرد السريع (`RemoteInput`).
  - مؤشر الشحن والشحن السريع.
- **حركة وفيزياء متقدمة (Spring Physics Studio):** تحكم كامل بقوة الزنبرك، التخميد (الارتداد)، سرعة التلاشي، سرعة نبض التوهج، 5 أنماط للإطار المضيء (`بدون / زجاجي / هالة / شفق سائل / نبض`)، 4 أنماط لموجات الصوت، وإيماءات كاملة قابلة للتخصيص.
- **التحكم في Now Bar والإشعارات العائمة مع ضمان الاستعادة:**
  - حفظ نسخة احتياطية دقيقة من كل قيمة أصلية (في `SharedPreferences` + `files/system_settings_backup.json`) قبل تعديلها.
  - تعديل الرمز `ongoing_activity` فقط داخل `icon_blacklist` دون مسح أي أيقونات أخرى.
  - استعادة فورية عبر زر الاستعادة، أو مربع الإعدادات السريعة (**Quick Settings Tile**)، أو اختصار التطبيق، أو تلقائياً عند إيقاف الخدمة/إعادة التشغيل.
- **ربط اختياري مع Shizuku:** منح `WRITE_SECURE_SETTINGS`، استثناء التطبيق من السكون في One UI، وإعادة تفعيل الخدمات تلقائياً بعد إعادة تشغيل الهاتف (باستخدام `UserService` الرسمي وقائمة أوامر آمنة ومحددة).

## أوامر البناء السريع
```bash
gradle assembleDebug
```
الناتج: `app/build/outputs/apk/debug/app-debug.apk`

## التحقق من عدم وجود صلاحية الإنترنت
```bash
/opt/android-sdk/build-tools/35.0.0/aapt2 dump permissions app/build/outputs/apk/debug/app-debug.apk
```

## أوامر ADB الاحتياطية للاستعادة الفورية
```bash
adb shell settings delete secure icon_blacklist
adb shell settings put system key_now_bar_servicebox_music 1
adb shell settings put global heads_up_notifications_enabled 1
adb shell settings put global notification_bubbles 1
```
