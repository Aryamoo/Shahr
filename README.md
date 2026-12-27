# بازی آنلاین اجتماعی-اقتصادی «شهریار» (MVP داده-محور)

«شهریار» یک اپلیکیشن بومی اندروید (Kotlin + Jetpack Compose + RTL) بر بستر **Firebase Firestore Enterprise** و **Google Sign-In (Credential Manager)** است که با رویکرد **Event-Sourced & ML-First** طراحی شده است.

## ۱. خلاصه معماری

- **اپلیکیشن اندروید تک‌ماژول با ورود مبتنی بر نقش:** تمام قابلیت‌های **شهروند**، **شهردار** و **رهبر** در یک هسته مشترک کاتلین پیاده‌سازی شده‌اند و بر اساس نقش تأییدشده در سند رسمی `villages/{villageId}` در سرور نمایش و مجاز می‌شوند.
- **بستر ابری زنده (جایگزین NestJS/PostgreSQL/Redis/WebSocket در MVP):**
  - **Firestore Realtime Snapshots** برای همگام‌سازی زنده وضعیت روستا، مزارع، چت، رویدادها و اعلان‌ها.
  - **Firestore Security Rules** به‌عنوان دروازه‌بان سمت سرور برای کنترل نقش، سهمیه، عدم هم‌پوشانی زمین، محدودیت موجودی، تغییرناپذیری دفتر کل و رویدادها.
  - **Batched Writes & Idempotency Key** روی `ledgerEntries/{idempotencyKey}` برای جلوگیری از ثبت دوباره تراکنش‌های مالی.
- **هویت بصری:** تم روشن و خاکی الهام‌گرفته از روستای ایرانی (کاهگل `#FAF4EA`، فیروزه‌ای کاشی `#147A7E`، آجری `#B85D3B`، زعفرانی `#C98A18` و زیتونی `#3D6E47`) با فونت محلی `Vazirmatn` و چیدمان کاملاً راست‌به‌چپ (RTL).

## ۲. مدل داده و کالکشن‌های اصلی

| کالکشن | نوع | کاربرد |
| --- | --- | --- |
| `userProfilesPrivate/{uid}` | ایزوله (مالک) | ذخیره PII (ایمیل و نام کامل) جهت رعایت حق فراموش شدن |
| `users/{uid}` | عمومی بدون PII | پروفایل بازی، کیف پول همگام و وضعیت حساب |
| `villages/{vid}` | عمومی عضوها | اقلیم، فصل، آب‌وهوا، بودجه، سهمیه زمین، `leaderId` و `mayorId` |
| `villages/{vid}/plots/plot_X_Y` | قطعه زمین | کلید قطعی مختصات جهت جلوگیری کامل از هم‌پوشانی زمین‌ها |
| `villages/{vid}/ledgerEntries/{idemKey}` | Append-Only | دفتر کل اقتصادی تغییرناپذیر با کلید یکتاسازی |
| `villages/{vid}/eventLog/{eventId}` | Append-Only | هسته اصلی دیتاست ML با تمام فیلدهای زمینه، تصمیم و نتیجه |
| `villages/{vid}/rewardLedger/{id}` | Append-Only | تفکیک سیگنال پاداش اقتصادی، اجتماعی و رشد |
| `villages/{vid}/decisionTraces/{id}` | Append-Only | زنجیره تصمیم‌ها بر اساس `correlationId` و `causationId` |
| `villages/{vid}/stateSnapshots/{id}` | Append-Only | اسنپ‌شات دوره‌ای وضعیت روستا برای شبیه‌ساز RL و Replay سریع |
| `villages/{vid}/mlDatasetExports/{id}` | Append-Only | ممیزی خروجی‌های دیتاست (فقط رهبر) |
| `villages/{vid}/auditLogs/{id}` | Append-Only | ثبت عملیات حساس رهبر و شهردار با دلیل و تأیید دومرحله‌ای |
| `villages/{vid}/roleAssignments/{id}` | Append-Only | تاریخچه انتصاب و عزل شهردار |
| `villages/{vid}/events`, `lotteries`, `proposals`, `votes`, `punishments`, `requests`, `chatMessages`, `notifications` | تعاملات روستا | مسابقات، قرعه‌کشی شفاف با SHA-256 Seed، رأی‌گیری، مجازات با اعتراض و چت زنده |

## ۳. ساختار دیتاست ML (نسخه اسکیما `1.0`)

هر رویداد در `eventLog` شامل فیلدهای استاندارد زیر است و توسط `DatasetExporter` به فرمت جدولی **JSONL** یا **CSV** ناشناس‌شده تبدیل می‌شود:

- `event_id`, `event_type` (مثل `plot.planted.v1`, `plot.harvested.v1`, `neighbor.helped.v1`, `leader.grant.v1`, `environment.changed.v1`, `correction.compensated.v1`)
- `occurred_at_utc`, `occurred_at_ms`
- `actor_token`, `village_token`, `session_token` (هش نمک‌دار SHA-256 — بدون نشت ایمیل، نام یا UID خام)
- `actor_role`, `entity_type`, `entity_id`, `action`, `outcome`, `outcome_reason`
- `semantic_label`, `reward_signal`, `net_coins_delta`, `net_score_delta`, `xp_delta`
- `correlation_id`, `causation_id`, `schema_version`, `source`, `device_class`
- `action_params_json`, `state_before_json`, `state_after_json`, `context_json`, `rewards_json`, `cost_json`

### تبدیل خروجی به Apache Parquet (پایتون)

1. در پنل **رهبر > دیتاست ML** فیلتر نقش و پیشوند رویداد را تنظیم کنید و خروجی `JSONL` یا `CSV` را به اشتراک بگذارید.
2. روی سیستم خود پیش‌نیاز را نصب و اسکریپت را اجرا کنید:

```bash
pip install pyarrow
python3 tools/export_to_parquet.py --input shahryar_dataset.jsonl --output shahryar_dataset.parquet
```

برای اعتبارسنجی بدون تولید فایل:

```bash
python3 tools/export_to_parquet.py --input shahryar_dataset.jsonl --output out.parquet --dry-run
```

## ۴. تست‌ها و راستی‌آزمایی

### تست قوانین امنیتی Firestore (Emulator پورت 8085)

```bash
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

### تست‌های واحد کاتلین (JVM / Economy / Replay / Anonymization)

```bash
./gradlew :app:testDebugUnitTest
```

### بازسازی وضعیت داخل برنامه (State Replay)

در تب **رهبر > رویدادها و Replay** دکمه **«بازسازی (Replay)»** کل تاریخچه `eventLog` را به‌ترتیب زمانی و با اعمال رویدادهای جبرانی پردازش کرده و تطابق آن با وضعیت زنده روستا را گزارش می‌کند.

## ۵. نقشه راه توسعه به ۳ اپ جداگانه و سرور اختصاصی

- برای انتشار سه APK مجزا (`citizen`، `mayor`، `leader`) در خارج از این محیط، می‌توان سه `productFlavor` در Gradle تعریف کرد که از یک ماژول هسته مشترک (`:core`) استفاده کنند و هر کدام فقط ناوبری نقش خود را فعال نمایند.
- برای مقیاس‌پذیری تولیدی و قرعه‌کشی/2FA کاملاً سمت سرور، می‌توان توابع حساس (`drawLottery`, `grantResources`, `TOTP 2FA`, صف غیرهمزمان ثبت رویداد) را به **Cloud Functions** یا سرور **NestJS + PostgreSQL + Redis** منتقل کرد و از همین اسکیمای رویدادها و اسکریپت `export_to_parquet.py` استفاده نمود.

## ۶. راه‌اندازی پنل مدیریت کل وب و امنیت آنلاین

### الف) تنظیم GitHub Secrets برای بیلد اندروید (APK)
برای اینکه APK ساخته‌شده در GitHub Actions به‌صورت کامل به Firebase متصل شود، محتوای فایل `app/google-services.json` را در **Settings > Secrets and variables > Actions** با نام `GOOGLE_SERVICES_JSON` (یا نسخه Base64 آن با نام `GOOGLE_SERVICES_JSON_BASE64`) ذخیره کنید.

### ب) اجرای محلی و استقرار پنل مدیریت کل (`web-admin/`)
```bash
cd web-admin
cp .env.example .env
# مقادیر عمومی وب Firebase را داخل .env قرار دهید
npm install
npm run dev
```

برای انتشار خودکار روی **GitHub Pages** (ورک‌فلوی `.github/workflows/deploy-web-admin.yml` — نیازمند مخزن Public در پلن رایگان GitHub):
1. در تنظیمات مخزن GitHub، بخش **Pages** را روی **GitHub Actions** قرار دهید.
2. مقادیر عمومی `VITE_FIREBASE_API_KEY`، `VITE_FIREBASE_AUTH_DOMAIN`، `VITE_FIREBASE_PROJECT_ID`، `VITE_FIREBASE_STORAGE_BUCKET`، `VITE_FIREBASE_MESSAGING_SENDER_ID`، `VITE_FIREBASE_APP_ID`، `VITE_FIRESTORE_DATABASE_ID` و (اختیاری) `VITE_FIREBASE_APPCHECK_SITE_KEY` را در GitHub Secrets ثبت کنید.
3. دامنه GitHub Pages (مثلاً `username.github.io`) را در **Firebase Console > Authentication > Settings > Authorized domains** اضافه کنید.

### پ) فعال‌سازی کامل Firebase App Check
1. **اندروید (Debug):** در اولین اجرا روی گوشی، توکن Debug را از Logcat بردارید و در **Firebase Console > App Check > Apps > Manage debug tokens** ثبت کنید.
2. **وب:** یک کلید **reCAPTCHA Enterprise** بسازید، آن را به اپلیکیشن وب در App Check متصل کنید و کلید عمومی را در `VITE_FIREBASE_APPCHECK_SITE_KEY` قرار دهید.
3. **Enforcement:** پس از تأیید ترافیک معتبر، در بخش **App Check > Cloud Firestore** حالت را از **Monitor** به **Enforce** تغییر دهید.

