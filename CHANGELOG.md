# سجل الإصدارات / Changelog — FARZ (فرز)

## v1.2.0 (`versionCode = 3`) — 2026-12-31

### العربية
- **تنظيف وتطوير واجهة المستخدم:** إزالة النصوص المتكررة والمصطلحات البرمجية والتقنية من شاشات أندرويد والويب وتوحيد اسم العلامة (`فرز` / `FARZ`).
- **تبسيط عرض التفاصيل والإعدادات:**
  - اختصار ملخص المطابقة في تفاصيل الإيصال إلى نسبة واضحة (`دقة المطابقة: XX%`).
  - إخفاء المعرّفات البرمجية الداخلية (`bankKey`، `APPLICATION_ID`، `versionCode`) من الواجهات المخصصة للمستخدم.
  - إزالة العناوين الفرعية المكررة في بطاقات المؤشرات والقوالب.
- **تحسينات الأداء والاستقرار (أندرويد):**
  - معالجة إلغاء الفحص في الخلفية وإرجاع حالة إيقاف نظيفة بدل إعادة المحاولة التلقائية.
  - نقل عمليات التصفية والتحليل إلى مسار خلفي وتقليل حسابات التعرف المكررة.
  - دعم الأرقام العربية الهندية (`٠-٩`) والبحث بأرقام الحسابات وحالة العملية.
  - الحفاظ على الإيصالات التي تحتاج مراجعة دون تاريخ ضمن قائمة المراجعة.
  - تحسين إمكانية الوصول (TalkBack) لعناصر التنقل وتبديل اللغة.
- **إصلاحات البناء:**
  - اعتماد `resourceConfigurations` المتوافق مع AGP 8.7.3.
  - إصلاح خطأ ترجمة Compose في دالة `formatReviewReasons`.
- **توافق التحديثات:**
  - تم الإبقاء على معرّف الحزمة `com.farz.smartorganizer` ومخطط قاعدة البيانات دون أي تغيير لحماية بيانات المستخدمين عند التحديث المباشر.

### English
- **UI Copy & Polish:** Removed duplicate labels and technical/API jargon across Android and Web screens, unified brand naming (`FARZ` / `فرز`), and simplified receipt match summary and About screens.
- **Android Stability & Performance:** Clean scan cancellation handling, background thread offloading for filtering/analytics, Arabic-Indic digit normalization in search, preserved undated review items, and TalkBack accessibility improvements.
- **Build Compatibility:** Fixed AGP 8.7.3 resource configuration and Compose annotation compilation issues.
- **Safe In-Place Updates:** Preserved `com.farz.smartorganizer` package ID and non-destructive Room v3 schema.

---

## v1.1.0 (`versionCode = 2`)
- Full Arabic (RTL) & English (LTR) localization with runtime language switching.
- Release hardening, persistent signing workflow support, and ProGuard rules.
- Multi-signal financial receipt recognition improvements (Bankak/mBOK & Cashi).
