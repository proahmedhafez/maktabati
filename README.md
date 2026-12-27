# مكتبتي — Maktabati

قارئ كتب ومكتبة إلكترونية عربية، لأندرويد وويندوز من كود واحد (Kotlin · Compose Multiplatform). تقرأ كتبك اللي على جهازك، وتدوّر وتنزّل من مكتبة إلكترونية مفتوحة، وتفضل فاكر مكانك في كل كتاب.

An Arabic-first book reader and e-library for Android and Windows, from one Kotlin / Compose Multiplatform codebase. Read the books already on your device, browse and download from an open online library, and pick up exactly where you stopped.

## المزايا · Features

**مكتبتك المحلية · Your local library**
- استيراد كتبك من الموبايل أو من Google Drive.
- PDF و EPUB.
- فهرس الكتاب، بحث جوه الكتاب، تظليل وملاحظات، وإشارات مرجعية.
- بيحفظ موضع القراءة في كل كتاب ويرجعك له.
- كتب PDF الممسوحة ضوئيًا: زرار عكس ألوان الصفحة للقراءة بالليل.

**الأغلفة والبيانات · Covers and metadata**
- بيجيب الغلاف والعنوان والمؤلف الحقيقيين من الإنترنت حتى للكتب المحلية.
- لو مفيش غلاف متاح، بيولّد غلاف من اسم الكتاب والمؤلف.
- العنوان والمؤلف قابلين للتعديل.

**الرفوف · Shelves**
- رفوف وكتب بأغلفتها، وترتيب الرفوف: التاريخ، الفلسفة، العلوم… ثم بقية التصنيفات.
- شاشة أولى بتسألك اهتماماتك عشان ترتّب مكتبتك على مزاجك.

**المكتبة الإلكترونية · Online library**
- مصادر مفتوحة (jic.io) بمئات الآلاف من الكتب في لغات كتير.
- تنزّل الكتاب لمكتبتك المحلية، أو تقراه أونلاين.
- نفس تصميم الرفوف والأغلفة في المكتبة الإلكترونية ومكتبتك.

**الكتب الصوتية · Audiobooks**
- قسم للكتب الصوتية (mp3 / m4b)، وقراءة صوتية للكتب النصية.

**الشكل · Design**
- واجهة عربية بالكامل، بالاتجاه من اليمين للشمال.
- ألوان هادية مريحة للقراءة، وأنيميشنز ناعمة.
- نفس لغة تصميم باقي تطبيقاتي: زجاج سائل، خطوط عربية مفتوحة المصدر.

**مجاني · Free**
- مجاني للعامة، بدون إعلانات.

## الحالة · Status

التطبيق تحت التطوير. نسخة الأندرويد بتتبني وبتتجرّب، ونسخة الويندوز (Compose Multiplatform) بتخلص. مزامنة موضع القراءة والملاحظات بين الموبايل والويندوز بحساب جوجل مخطط لها بعد أول إصدار.

Under development: the Android build is being tested and the Windows build is being finished. Syncing reading position and notes between phone and Windows through Google sign-in is planned after the first release.

## التشغيل من المصدر · Build from source

```bash
./gradlew :composeApp:assembleDebug        # أندرويد
./gradlew :composeApp:packageDistributionForCurrentOS   # ويندوز
```

## الحقوق · Credits

Maktabati · All rights reserved · Ahmed Abdelhafez
