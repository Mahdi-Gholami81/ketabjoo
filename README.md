<div dir="rtl" markdown="1">

# کتاب‌جو (Ketabjoo)

جستجوی ساده و سریع کتاب در کتابخانه‌های عمومی شهر قم، با رابط کاربری فارسی و راست‌به‌چپ — مثل سرچ گوگل، ولی فقط برای کتاب‌ها.

- داده‌ها مستقیماً از سامانه‌ی کتابخانه‌های عمومی کشور ([samanpl.ir](https://www.samanpl.ir)) گرفته می‌شود.
- نتایج به شکل کارت‌های گرافیکی نمایش داده می‌شوند: عکس واقعی جلد (وقتی در سامانه باشد)، نشان «موجود در N کتابخانه» و دکمه‌ی **ذخیره**. کتاب‌های ذخیره‌شده از آیکون نشان در نوار بالا در دسترس‌اند و بدون اینترنت هم دیده می‌شوند.
- **سرچ‌های اخیر:** با کلیک روی کادر جستجو پنج جستجوی آخر نشان داده می‌شود (هر مورد قابل حذف است) و با تایپ، جستجوهای قبلی که با ابتدای کلمه‌ی شما شروع می‌شوند پیشنهاد می‌شوند.
- **از کتاب به کتابخانه، در دو سطح:** با انتخاب هر کتاب پنلِ کتاب باز می‌شود: هدر (جلد، عنوان، پدیدآور، چند برچسب کوتاه)، نوار «موجود در N کتابخانه» و فهرست الفبایی کتابخانه‌ها با خلاصه‌ی زنده‌ی نسخه‌ها. با انتخاب هر کتابخانه نمای اختصاصی همان کتابخانه باز می‌شود: آمار نسخه‌ها، «جای کتاب در قفسه» و کارت هر نسخه با وضعیت امانت. «مشخصات کامل کتاب» جمع‌شده در انتهاست.
- بعد از جستجو، جعبه‌ی جستجو به هدر منتقل می‌شود و با کلیک روی لوگوی «کتاب‌جو» به صفحه‌ی خانه برمی‌گردید.
- یک دکمه‌ی «تنظیمات پیشرفته» دارد که فیلترها (نوع کتابخانه، استان، شهر، کتابخانه، زبان، نوع ماده، فیلد جستجو، نوع تطبیق و نوع ترتیب) را نشان می‌دهد؛ پیش‌فرض‌ها روی **قم** تنظیم شده‌اند.
- دو رابط با یک جریان: وب‌اپ (`app/`) و اپ بومی اندروید (`android/`). وب‌اپ خالص است: بدون فریم‌ورک و بدون وابستگی به CDN (فونت وزیرمتن هم داخل پروژه است).

</div>

<div dir="rtl" markdown="1">

## اجرا روی ویندوز (امروز)

به دلیل محدودیت CORS مرورگر (سامانه‌ی samanpl یک هدر CORS تکراری و یک کوکی نشست لازم دارد)، یک صفحه‌ی HTML خالص در مرورگر دسکتاپ نمی‌تواند مستقیم به سامانه وصل شود. راه‌حل: یک «هلپر» محلی بدون هیچ نصب و وابستگی:

1. وارد پوشه‌ی `helper` شوید.
2. فایل `START-KETABJOO.bat` را دابل‌کلیک کنید. (فقط Node.js باید نصب باشد که روی این سیستم هست.)
3. هلپر مرورگر را خودش روی آدرسی که واقعاً گرفته باز می‌کند: [http://127.0.0.1:8486](http://127.0.0.1:8486)، و اگر این پورت اشغال باشد پورت بعدی (۸۴۸۷، ۸۴۸۸ و …). آدرس در پنجره‌ی هلپر هم چاپ می‌شود.

این هلپر فقط یک پردازه‌ی کوچک روی کامپیوتر خودتان است و فقط به `127.0.0.1` وصل می‌شود؛ **هیچ سرور اینترنتی در کار نیست.**

</div>

<div dir="rtl" markdown="1">

## گیت‌هاب، CI/CD و بروزرسانی اپ

- ریپو: https://github.com/Mahdi-Gholami81/ketabjoo (Public)
- CI: با هر push به `main`، APK دیباگ به Artifactهای اکشن اضافه می‌شود؛ با هر تگ `v*` (مثل `v1.1.0`)، APK release با **کلید انتشار** امضا و به‌صورت خودکار در **Releases** منتشر می‌شود (`.github/workflows/android.yml`). مرحله‌ی «Verify release signature» امضای APK را قبل از انتشار بررسی می‌کند.
- چک بروزرسانی: اپ در هر اجرا `api.github.com/repos/Mahdi-Gholami81/ketabjoo/releases/latest` را چک می‌کند؛ اگر تگ جدیدتر از نسخه‌ی نصب‌شده باشد، نشان کوچک «نسخه‌ی جدید — دریافت» در گوشه‌ی پایین صفحه‌ی خانه ظاهر می‌شود و لمسش صفحه‌ی دانلود را باز می‌کند.
- مسیر انتشار نسخه‌ی جدید: `versionCode` و `versionName` را در `android/app/build.gradle.kts` بالا ببرید → کامیت و پوش → تگ `vX.Y.Z` → `git push origin vX.Y.Z` → بقیه‌اش خودکار است.

### امضای نسخه‌ی انتشار

هر APK منتشرشده باید با یک کلید ثابت امضا شود، وگرنه روی نسخه‌ی قبلی نصب نمی‌شود. نسخه‌ی `v1.0.0` با کلید دیباگ (که در هر بیلد عوض می‌شد) امضا شده بود؛ از `v1.1.0` به بعد یک کلید دائمی استفاده می‌شود.

- کلید و رمزها **بیرون از ریپو** نگه داشته می‌شوند: `D:/DevTools/keystores/ketabjoo-release.jks` و `ketabjoo-release.credentials.txt` کنارش (alias: `ketabjoo`).
- روی گیت‌هاب چهار Secret ریپو هستند: `KEYSTORE_BASE64`، `KEYSTORE_PASSWORD`، `KEY_ALIAS`، `KEY_PASSWORD`. ورک‌فلو فایل کلید را از `KEYSTORE_BASE64` می‌سازد و به Gradle می‌دهد.
- Gradle فقط وقتی همه‌ی چهار متغیر محیطی `KEYSTORE_PATH`، `KEYSTORE_PASSWORD`، `KEY_ALIAS` و `KEY_PASSWORD` تنظیم باشند با کلید واقعی امضا می‌کند؛ در بیلد محلی بدون آن‌ها APK با کلید دیباگ امضا می‌شود. روی CI `REQUIRE_RELEASE_KEY=true` است: اگر کلید نباشد بیلد با خطای روشن متوقف می‌شود تا هرگز نسخه‌ای با کلید دیباگ منتشر نشود.
- **از کلید و فایل رمزها پشتیبان بگیرید.** گم شدن کلید یعنی هیچ آپدیت بعدی روی نسخه‌ی نصب‌شده نمی‌نشیند و کاربر باید اپ را حذف و دوباره نصب کند (و ذخیره‌ها و سرچ‌های اخیرش پاک می‌شود).
- به همین دلیل نصب `v1.1.0` روی `v1.0.0` **یک بار** نیاز به حذف نسخه‌ی قبلی دارد؛ از آن به بعد آپدیت‌ها عادی نصب می‌شوند.

</div>

<div dir="rtl" markdown="1">

## اپ اندروید (کاتلین)

پروژه‌ی بومی اندروید در پوشه‌ی `android/` با ساختار استاندارد Gradle است (کاتلین + Jetpack Compose + OkHttp + Coil، بدون هیچ سرور):

- همان جریان API مستندشده‌ی پایین، مستقیم از گوشی با `CookieJar` (مدیریت نشست)؛ همه‌ی فراخوانی‌ها `suspend` هستند و با عوض شدن جستجو لغو می‌شوند
- صفحه‌ها: خانه (کادر جستجو با سرچ‌های اخیر و پیشنهاد) → نتایج (کارت‌ها با شمار کتابخانه‌ها و دکمه‌ی ذخیره) → شیت کتاب (هدر، نوار «موجود در N کتابخانه»، فهرست کتابخانه‌ها با خلاصه‌ی نسخه‌ها) → شیت کتابخانه (آمار نسخه‌ها، «جای کتاب در قفسه»، کارت هر نسخه). آیکون نشان در نوار بالا صفحه‌ی «ذخیره‌شده‌ها» را باز می‌کند
- وضعیت در `ViewModel` نگه داشته می‌شود: چرخاندن گوشی، نتایج و کتابِ باز و فیلترها را نگه می‌دارد
- `minSdk 26` (اندروید ۸+), `target/compile 34`
- تست‌های واحد JVM (بدون شبیه‌ساز): تجزیه‌ی پاسخ‌های سامانه، پیشنهاد و یکسان‌سازی عبارت جستجو، تاریخچه و ذخیره‌ها، مقایسه‌ی نسخه‌ها

ساخت از خط فرمان (نیازی به Android Studio نیست):

</div>

```bash
# پیش‌نیازها (مسیرهای همین سیستم):
#   JDK 17:       D:/DevTools/jdk-17.0.21.1+2
#   Android SDK:  D:/DevTools/android-sdk
#   Gradle home:  D:/DevTools/gradle-home
export JAVA_HOME="D:/DevTools/jdk-17.0.21.1+2"
export GRADLE_USER_HOME="D:/DevTools/gradle-home"
cd android
./gradlew.bat testDebugUnitTest     # تست‌های واحد
./gradlew.bat assembleDebug
# خروجی: android/app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

<div dir="rtl" markdown="1">

ساخت نسخه‌ی release با کلید انتشار (همان کاری که CI می‌کند؛ مقادیر از فایل رمزهای کنار keystore می‌آید و هرگز وارد ریپو نمی‌شود):

</div>

```bash
export KEYSTORE_PATH="D:/DevTools/keystores/ketabjoo-release.jks"
export KEY_ALIAS="ketabjoo"
export KEYSTORE_PASSWORD="…"   # از ketabjoo-release.credentials.txt
export KEY_PASSWORD="…"        # از ketabjoo-release.credentials.txt
export REQUIRE_RELEASE_KEY=true
./gradlew.bat assembleRelease
# خروجی: android/app/build/outputs/apk/release/app-release.apk
# بررسی امضا (روی ویندوز: apksigner.bat):
"D:/DevTools/android-sdk/build-tools/34.0.0/apksigner.bat" verify --print-certs app/build/outputs/apk/release/app-release.apk
```

<div dir="rtl" markdown="1">

بدون این متغیرها، `assembleRelease` محلی APK را با کلید دیباگ امضا می‌کند (برای نصب تستی روی گوشی خودتان)؛ با `REQUIRE_RELEASE_KEY=true` نبودن کلید خطا می‌دهد.

نکته: مخازن Maven گوگل از این شبکه محدود است؛ `settings.gradle.kts` اول میرورهای Tencent/Huawei را امتحان می‌کند. با اتصال گوشی و USB Debugging، `adb devices` باید دستگاه را نشان دهد.

</div>

<div dir="rtl" markdown="1">

## ساختار پروژه

</div>

```text
Ketabjoo/
├─ app/                  ← وب‌اپ: صفحه‌ی خالص HTML/CSS/JS
│  ├─ index.html
│  └─ assets/
│     ├─ css/style.css
│     ├─ fonts/          ← فونت وزیرمتن (متغیر) + مجوز OFL
│     └─ js/
│        ├─ api.js       ← لایه‌ی API سامانه (helper / direct)
│        └─ app.js       ← منطق رابط کاربری
├─ helper/               ← فقط برای اجرای وب روی ویندوز
│  ├─ server.js          ← بدون هیچ وابستگی (Node خالص)
│  └─ START-KETABJOO.bat
├─ android/              ← اپ بومی اندروید (کاتلین + Compose) — ساختار استاندارد Gradle
│  └─ app/src/main/java/com/ketabjoo/app/
│     ├─ api/            ← SamanplApi (suspend، کش، Semaphore)
│     ├─ data/           ← LocalStore: ذخیره‌ها، سرچ‌های اخیر، پیشنهادها
│     └─ ui/             ← AppState (ViewModel) و صفحه‌ها/شیت‌ها
├─ _recon/               ← داده‌های تحلیل اولیه‌ی سامانه (محلی؛ در گیت نیست)
└─ README.md
```

<div dir="rtl" markdown="1">

## چرا این معماری؟

</div>

<div dir="rtl" markdown="1">

- **صفحه‌ی خالص (`app/`):** در دو حالت کار می‌کند:
  - وقتی با هلپر اجرا شود: درخواست‌ها از مسیر `/api/proxy/…` (همان‌وریگن، بدون مشکل CORS) می‌روند.
  - وقتی خالص باز شود (مثلاً WebView اندروید با دسترسی کامل): درخواست‌ها مستقیم به `https://www.samanpl.ir` می‌روند.
- **اپ اندروید (`android/`):** به هلپر و مرورگر نیاز ندارد؛ با OkHttp و یک `CookieJar` مستقیم همان endpointها را صدا می‌زند. CORS در HTTP بومی اندروید وجود ندارد.
- **داده‌های کاربر فقط روی خود دستگاه می‌مانند:** ذخیره‌ی کتاب‌ها و سرچ‌های اخیر در وب در `localStorage` (کلیدهای `kj_bookmarks_v1` و `kj_recent_v1`) و در اندروید در `SharedPreferences` نگه داشته می‌شوند؛ هیچ حساب کاربری و سروری در کار نیست.
- **فونت:** وزیرمتن با مجوز SIL Open Font License 1.1 (`app/assets/fonts/OFL.txt`)؛ در وب به‌صورت فایل متغیر WOFF2 و در اندروید داخل APK باندل می‌شود.

</div>

<div dir="rtl" markdown="1">

## مستندات API سامانه (مرجع هر دو رابط)

نکته‌ی مهم: دو درخواست اول یک **کوکی نشست** به نام `ASP.NET_SessionId` می‌سازند/نیاز دارند که باید در همه‌ی درخواست‌های بعدی ارسال شود (در کاتلین با `CookieJar` خودکار حل می‌شود).

</div>

<div dir="rtl" markdown="1">

### ۱) ثبت مشخصات جستجو — `POST /ProfessionalSearch/Index`

بدنه‌ی `application/x-www-form-urlencoded` (پاسخ ۲۰۰ با بدنه‌ی خالی — طبیعی است):

</div>

```text
OrgIDType=10000          ← نوع کتابخانه (10000 = نهاد کتابخانه‌های عمومی کشور)
OrgIdOstan=10031         ← استان قم
OrgIdShahr=11284         ← شهر قم
OrgId=10101010           ← همه کتابخانه‌ها (10101010 = همه)
Language=10101010        ← همه زبان‌ها
MaterialNew=10101010     ← همه ماده‌ها
Order=onvan_a            ← ترتیب: onvan_a/onvan_d/author_a/author_d/publisher_a/publisher_d/Pyear_a/Pyear_d
popen1= &Field1=b200_a&types1=like&QS1=بینوایان&pclose1= &andor1=and
popen2..10 / Field2..10=b200_a / types2..10=like / QS2..10= / pclose2..10= / andor2..10=and
noCon=&hRecordNumber=&hNoskheId=&hOrgId=&hUserType=&linkNoskheha=
```

<div dir="rtl" markdown="1">

### ۲) دریافت نتایج صفحه‌بندی‌شده — `POST /ProfessionalSearch/ProSearchGrid`

بدنه با فرمت DataTables:

</div>

```text
draw=1
columns[0][data]=MaterialID & columns[0][searchable]=true & columns[0][orderable]=false & columns[0][search][value]= & columns[0][search][regex]=false
columns[1][data]=RowNumber      (orderable=true)
columns[2][data]=RecordNumber   (orderable=true)
columns[3][data]=Titles         (orderable=true)
columns[4][data]=Creators       (orderable=true)
columns[5][data]=publishercname (orderable=true)
columns[6][data]=buttontitle    (searchable=false, orderable=false)
columns[7][data]=buttonlist     (searchable=false, orderable=false)
columns[N][name]=   ← برای همه خالی
order[0][column]=0 & order[0][dir]=asc
start=0 & length=10
search[value]= & search[regex]=false
```

<div dir="rtl" markdown="1">

پاسخ JSON:

</div>

```json
{
  "draw": 1,
  "recordsTotal": 18,
  "recordsFiltered": 18,
  "data": [
    {
      "RecordNumber": 3018923,
      "MaterialID": 1,
      "Titles": " بینوایان ",
      "Creators": "اثر ویکتور هوگو",
      "publishercname": " تهران:  امیرکبیر,  1349",
      "translators": " مستعان حسینقلی",
      "ISBN": null,
      "resultType": "shahr"
    }
  ]
}
```

<div dir="rtl" markdown="1">

### ۳) کتابخانه‌های دارای یک کتاب — `POST /LSearch/LSearch/Libs_Show/`

کوئری‌استرینگ + بدنه‌ی خالی `{}`:

</div>

```text
POST /LSearch/LSearch/Libs_Show/?recordnumber=3018923&OrgIdOstan=10031&OrgIdShahr=11284
Content-Type: application/x-www-form-urlencoded

{}
```

<div dir="rtl" markdown="1">

پاسخ: آرایه‌ای از `{Website, OrgId, OrgName, BarcodeLetter}` — رکوردهایی که `BarcodeLetter="-1"` دارند باید فیلتر شوند.

</div>

<div dir="rtl" markdown="1">

### ۴) نسخه‌های یک کتاب در یک کتابخانه — `POST /LSearch/LSearch/GetSectionsLib/`

</div>

```text
POST /LSearch/LSearch/GetSectionsLib/?recordNumber=3018923&OrgId=1241
Content-Type: application/x-www-form-urlencoded

{}
```

<div dir="rtl" markdown="1">

پاسخ: آرایه‌ای از نسخه‌ها با فیلدهای `VaziatNoskhe` (کد وضعیت)، `EjazeAmanat`، `EjazeReserv`، `NoskheID`، `SectionName` (بخش)، `StorageName` (کتابخانه)، `Barcode`، `ShomareSabt`، `ShomareKaterD` و غیره. رنگ‌بندی در کتاب‌جو دقیقاً مثل راهنمای خودِ سامانه:

- `EjazeAmanat=true` → «موجود با اجازه‌ی امانت» (حاشیه‌ی سبز)
- `EjazeAmanat=false` → «فاقد اجازه‌ی امانت» (حاشیه‌ی صورتی)
- کدهای `VaziatNoskhe` در مجموعه‌ی `2, 8, 19, 20, 21, 22, 23` → «مفقود یا وجین‌شده» (حاشیه‌ی آبی)

</div>

<div dir="rtl" markdown="1">

### ۵) مشخصات کامل کتاب — `POST /Search/FSearch/GetBookDetailsN/`

</div>

```text
POST /Search/FSearch/GetBookDetailsN/?recordNumber=3018923&matId=1&OrgIDType=10000
Content-Type: application/x-www-form-urlencoded

{}
```

<div dir="rtl" markdown="1">

پاسخ: آرایه‌ای با یک عضو شامل `Title, Creator, Creators, Translator, Nasher, MahalNashr, saleNashr, mozoe, shabak, TedadSafhe, Yaddasht, Chekide, RadeAsliD, langName, matName, TitleE, Image_Address` و غیره.

</div>

<div dir="rtl" markdown="1">

### ۶) عکس واقعی جلد کتاب (میزبان تصویر جدا)

</div>

```text
https://image.samanpl.ir/CatalogImage/{floor(RecordNumber / 10000)}/{RecordNumber}.jpg
```

<div dir="rtl" markdown="1">

مثال: سندِ `3018923` → `https://image.samanpl.ir/CatalogImage/301/3018923.jpg`. برای رکوردهای بدون عکس، خطای ۴۰۴ می‌آید (در <span dir="ltr">&lt;img&gt;</span> با رویداد `error` باید به جلد جایگزین سوئیچ کرد). این میزبان جدا از `www.samanpl.ir` است و در تگ عادی `<img>` بدون مشکل CORS نمایش داده می‌شود.

</div>

<div dir="rtl" markdown="1">

### ۷) داده‌ی لیست‌های کشویی (همه GET)

</div>

```text
GET /RapidSearch/Search/GetLibOrgsType                ← انواع کتابخانه
GET /LSearch/LSearch/GetLibOrgsOstan?parentId=10000   ← استان‌های یک نوع
GET /LSearch/LSearch/GetLibOrgsShahr?parentId=10031   ← شهرهای یک استان
GET /LSearch/LSearch/GetLibs?parentId=11284           ← کتابخانه‌های یک شهر
GET /Search/MyLibrarySearch/GetLanguage               ← زبان‌ها
GET /Search/MyLibrarySearch/GetMaterials              ← نوع ماده‌ها
GET /Search/ProfessionalSearch/GetCascadeField?MatId=1 ← فیلدهای جستجو (MatId = شناسه‌ی ماده یا 10101010)
```

<div dir="rtl" markdown="1">

### ۸) آیکون نوع ماده (تصویر، بدون محدودیت CORS)

</div>

```text
GET https://www.samanpl.ir/Content/materialIcons/{MaterialID}.png
```

<div dir="rtl" markdown="1">

### مقادیر ثابت مفید

</div>

| مقدار | معنی |
|---|---|
| `10101010` | «همه» (همه استان‌ها / شهرها / کتابخانه‌ها / زبان‌ها / ماده‌ها) |
| `10000` | نهاد کتابخانه‌های عمومی کشور |
| `10031` | استان قم |
| `11284` | شهر قم |
| `b200_a` | فیلد «عنوان» |
| `like` | نوع تطبیق «شامل باشد» |

<div dir="rtl" markdown="1">

## نکات

- اگر تعداد نتایج در صفحه ۱ صفر بود ولی انتظار نتیجه داشتید، لایه‌ی API یک بار با تأخیر کوتاه دوباره درخواست می‌گیرد (نشست سامانه گاهی یک لحظه دیرتر جا می‌افتد). اگر خودِ درخواست ثبت مشخصات جستجو شکست بخورد، جستجو متوقف می‌شود تا نتایجِ جستجوی قبلی به‌اشتباه نشان داده نشود.
- شمار کتابخانه‌های هر کارت و خلاصه‌ی نسخه‌های هر کتابخانه جداگانه و فقط برای مواردی که روی صفحه‌اند گرفته می‌شود (حداکثر ۳ درخواست هم‌زمان)؛ یک درخواست ناموفق «نامشخص» و «تلاش دوباره» نشان می‌دهد، نه «موجود نیست».
- عکس جلد واقعی برای بسیاری از کتاب‌ها در سامانه نیست؛ در آن صورت صفحه از روی عنوان یک «جلد» گرافیکی می‌سازد و آیکون نوع ماده را نشان می‌دهد. وقتی عکس واقعی باشد از میزبان تصویر سامانه می‌آید (بخش ۶).
- پوشه‌ی `_recon/` فقط روی سیستم توسعه‌دهنده است و در گیت نیست: نمونه‌ی واقعی پاسخ‌های سامانه و کوکی نشست آن تحلیل اولیه را دارد و هرگز منتشر نمی‌شود.

</div>
