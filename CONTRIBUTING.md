# المساهمة في Orbit Island — Contributing

شكراً لاهتمامك بالمساهمة في **Orbit Island**!

## المبدأ الأساسي (الخصوصية أولاً)
- يجب أن يبقى التطبيق **100% بدون اتصال بالإنترنت** (`INTERNET` و`ACCESS_NETWORK_STATE` و`ACCESS_WIFI_STATE` محذوفة صراحةً في `AndroidManifest.xml` ويتم فحصها تلقائياً في GitHub Actions).
- أي تعديل على إعدادات النظام (مثل `Now Bar` أو الإشعارات العائمة) يجب أن يمر عبر **نسخة احتياطية + آلية استعادة مضمونة** في `SystemOverrideManager`.

## كيفية الإبلاغ عن مشكلة أو اقتراح ميزة
- استخدم صفحة **[Issues](https://github.com/harthmo7mad-spec/OrbitIsland/issues)** وافتح تذكرة باستخدام أحد القوالب:
  - **إبلاغ عن مشكلة (Bug Report):** مع ذكر طراز الهاتف وإصدار One UI/Android ولقطة شاشة إن أمكن.
  - **اقتراح ميزة (Feature Request):** اشرح الفكرة وطريقة التفاعل المطلوبة.

## إرسال Pull Request
1. أنشئ Fork للمستودع وفرعاً جديداً (`git checkout -b feat/your-feature`).
2. تأكد من نجاح البناء وعدم إضافة أي صلاحية شبكة.
3. أرسل Pull Request مع وصف واضح للتغيير.

---

Thank you for contributing to **Orbit Island**!
- Keep the app **100% offline** (zero network permissions enforced by CI).
- Ensure any system-setting modification goes through `SystemOverrideManager` with guaranteed rollback.
- Open an Issue for bugs (include device model + One UI version) or feature requests.
