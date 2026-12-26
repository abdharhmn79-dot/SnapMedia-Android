# SnapMedia — تطبيق أندرويد متكامل لتحميل وتشغيل الوسائط (مشابه لـ SnapTube)

مشروع أندرويد مفتوح المصدر مبني بلغة **Kotlin** و **Jetpack Compose (Material 3)** ومجهز بالكامل للبناء التلقائي عبر **GitHub Actions**.  
مستوحى من تجربة استخدام **SnapTube** مع الاعتماد على محركات مفتوحة المصدر وموثوقة: **yt-dlp** (`youtubedl-android 0.18.1`) و **FFmpeg** و **Aria2c** و **Media3 / ExoPlayer**.

---

## كيف يعمل SnapTube وكيف تمت محاكاته في SnapMedia؟

يجمع **SnapTube** بين 6 طبقات أساسية:
1. **محرك الاستخراج وتحليل الروابط (Extraction Engine)**: يستخرج معلومات الفيديو، الصورة المصغرة، المدة، وقائمة الجودات المتاحة من مئات المواقع. في **SnapMedia** نعتمد على `yt-dlp` مدمج داخل التطبيق (مع تحديث فوري من الإعدادات دون الحاجة لإعادة تثبيت التطبيق).
2. **المتصفح الذكي وملتقط الروابط (Built-in Browser + Media Sniffer)**: يتيح تصفح المنصات داخل التطبيق مع زر تحميل عائم يلتقط تلقائياً روابط الفيديو/الصوت المباشرة (`.mp4`, `.m3u8`, `.mp3`, `.webm`, `.m4a`) وصفحات الفيديو المدعومة.
3. **التحويل والصيغ المتعددة (Format Picker & FFmpeg)**: اختيار دقة الفيديو من **144p حتى 4K (2160p)** أو استخراج الصوت بصيغ **MP3 / M4A / FLAC / WAV / OPUS** مع دمج البيانات الوصفية والصورة المصغرة والترجمة (`ar` / `en`).
4. **مدير التنزيلات متعدد الخيوط (Download Manager)**: قائمة انتظار متقدمة تعمل في الخلفية عبر `WorkManager` + `ForegroundService` مع إشعارات حية، سرعة التحميل، الوقت المتبقي، إمكانية الإلغاء/إعادة المحاولة، وتسريع **Aria2c**.
5. **المشغل المدمج (Video & Audio Player)**: مشغل فيديو **ExoPlayer** مع التحكم بسرعة التشغيل والتقديم/التأخير وصورة داخل صورة (**PiP**)، ومشغل صوت في الخلفية مع شريط مصغر وأزرار تحكم في الإشعارات وشاشة القفل.
6. **المكتبة والخزنة الخاصة (Library, Playlists & Vault)**: تصنيف تلقائي (فيديوهات / صوتيات / قوائم تشغيل)، قوائم تشغيل مخصصة، بحث وفرز، وخزنة خاصة محمية برمز PIN لإخفاء الملفات الحساسة داخل مساحة التطبيق الخاصة.

راجع الملف [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) للاطلاع على المخطط الهندسي الكامل ومقارنة المكونات.

---

## المميزات المضمنة في المشروع

- **دعم أكثر من 1000 موقع ومنصة** عبر `yt-dlp` مع زر تحديث مباشر من الإعدادات (`STABLE` / `NIGHTLY`).
- **البحث المباشر أو لصق الرابط**: البحث بالكلمات المفتاحية (`ytsearch20`) أو تحليل الروابط المباشرة وقوائم التشغيل.
- **مشاركة الروابط مباشرة إلى التطبيق**: استقبال روابط `ACTION_SEND` من أي تطبيق وفتح نافذة اختيار الجودة فوراً.
- **كشف الحافظة الذكي**: عند نسخ رابط يظهر شريط تحميل سريع في الصفحة الرئيسية.
- **تحميل قوائم التشغيل والروابط المتعددة (Batch Download)**.
- **متصفح مدمج** مع اختصارات المنصات، وضع سطح المكتب، حاجب نطاقات الإعلانات الأساسي، وملتقط روابط الوسائط.
- **تحويل صوتيات FFmpeg**: MP3 (320 / 192 / 128 kbps)، M4A، FLAC، WAV، OPUS + دمج الصورة المصغرة والبيانات الوصفية.
- **تحميل الترجمات** (العربية والإنجليزية) ودمجها.
- **مدير تحميل متكامل** (نشطة / مكتملة / فاشلة) مع **Aria2c**، وخيار التحميل عبر Wi-Fi فقط، والنشر التلقائي إلى `Downloads/SnapMedia` و `Music/SnapMedia` عبر `MediaStore`.
- **مشغل فيديو وصوت مدمج (Media3)** مع وضع **PiP** وتشغيل صوتي في الخلفية.
- **قوائم التشغيل + خزنة خاصة برمز PIN**.
- **واجهة عربية RTL كاملة وإنجليزية** مع الوضع الداكن والفاتح و **Material You**.
- **اختبارات وحدة (Unit Tests)** مدمجة في مسار البناء على GitHub.

---

## هيكل المشروع

```text
SnapMedia/
├── .github/workflows/build.yml   # بناء APK تلقائي + اختبارات + Releases
├── docs/ARCHITECTURE.md          # التحليل المعماري الكامل مع مخطط Mermaid
├── gradle/
│   ├── libs.versions.toml        # إدارة موحدة للإصدارات
│   └── wrapper/gradle-wrapper.properties
├── app/
│   ├── build.gradle.kts          # إعداد التطبيق + ABI Splits + التوقيع
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── res/              # موارد عربية (values-ar) وإنجليزية (values) وأيقونة متكيفة
│       │   └── java/com/snapmedia/app/
│       │       ├── core/         # النماذج، الأدوات، محرك yt-dlp ومحلل JSON
│       │       ├── data/         # Room Database, DataStore, Repositories
│       │       ├── di/           # AppContainer
│       │       ├── service/      # DownloadWorker, AudioPlaybackService, PlaybackController
│       │       └── ui/           # الشاشات والمكونات بـ Jetpack Compose
│       └── test/                 # اختبارات الوحدة
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

---

## طريقة البناء على GitHub (بدون الحاجة لبيئة محلية)

1. أنشئ مستودعاً جديداً على GitHub (مثلاً `SnapMedia`).
2. فك ضغط هذا الملف وارفع محتويات مجلد `SnapMedia/` إلى جذر المستودع.
   ```bash
   git init
   git add .
   git commit -m "Initial commit: SnapMedia Android project"
   git branch -M main
   git remote add origin https://github.com/<USERNAME>/<REPO>.git
   git push -u origin main
   ```
3. انتقل إلى تبويب **Actions** في مستودعك على GitHub:
   - سيبدأ سير العمل **`Build SnapMedia Android APK`** تلقائياً.
   - ينفذ الاختبارات `testDebugUnitTest`.
   - يبني ملفات APK مقسمة حسب معمارية المعالج (`arm64-v8a`, `armeabi-v7a`, `x86_64`) إضافة إلى نسخة شاملة (`universal`).
4. بعد اكتمال البناء، افتح التشغيل واضغط على **`SnapMedia-APKs`** ضمن قسم **Artifacts** لتحميل ملفات الـ APK مباشرة.
5. **لإنشاء إصدار (GitHub Release) تلقائياً**:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```

### إعداد توقيع نسخة Release (اختياري)

في إعدادات المستودع على GitHub:  
`Settings → Secrets and variables → Actions → New repository secret`

| الاسم | القيمة |
| --- | --- |
| `KEYSTORE_BASE64` | محتوى ملف `.jks` محول إلى Base64 |
| `KEYSTORE_PASSWORD` | كلمة مرور الـ keystore |
| `KEY_ALIAS` | اسم المفتاح (Alias) |
| `KEY_PASSWORD` | كلمة مرور المفتاح |

> **ملاحظة**: عند عدم إضافة هذه الأسرار، سيبني GitHub Actions ملفات APK بشكل طبيعي وموقعة بمفتاح Debug للتجربة الفورية.

### الفتح في Android Studio (اختياري)

المشروع يحتوي على `gradle/wrapper/gradle-wrapper.properties` ويستهدف **Gradle 8.10.2** و **JDK 17** و **Android SDK 35**. عند فتحه في Android Studio، يمكنك توليد `gradlew` و `gradle-wrapper.jar` عبر تشغيل:
```bash
gradle wrapper --gradle-version 8.10.2
```
أو مزامنة المشروع مباشرة من داخل Android Studio.

---

## ملاحظة عن حجم ملف الـ APK

نظراً لأن مكتبة `youtubedl-android` تتضمن Python و `yt-dlp` و `FFmpeg` و `Aria2c` محلياً، يُنصح بتثبيت ملف الـ APK المطابق لمعالج هاتفك (غالباً `arm64-v8a`) بدلاً من `universal` لتقليل الحجم والأداء الأفضل.

---

## إخلاء مسؤولية قانوني

هذا المشروع مخصص للأغراض التعليمية ولتحميل المحتوى الذي يملكه المستخدم أو يمتلك إذناً بتنزيله أو المحتوى المرخّص للتنزيل والاستخدام دون اتصال. المستخدم وحده مسؤول عن الالتزام بشروط استخدام المواقع وقوانين حقوق النشر المحلية والدولية.

## الرخصة

مرخّص بموجب **GNU GPL v3.0** لتوافقه مع `youtubedl-android` و `FFmpeg`.
