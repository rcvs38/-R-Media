# R-Media — Araç İçi Multimedya Paneli

Kotlin + Jetpack Compose (Material 3) + Media3 (ExoPlayer) ile yazılmış, minSdk 26 / targetSdk 34
Android araç multimedya paneli. Tasarım birebir uygulanmıştır: ana arka plan `#0B0D18`,
panel arka planı `#131629`, ince kenarlıklar `#252A4A`, Sora yazı tipi ve cam efektli kartlar.

> **Önemli:** R-Media bir sistem başlatıcısı (launcher) **değildir**. `AndroidManifest.xml`
> içinde yalnızca `MAIN` + `LAUNCHER` filtresi vardır; `HOME` / `DEFAULT` kategorisi yoktur.
> Uygulama normal bir uygulama gibi açılır, kapatılınca cihaz normal ana ekranına döner.
> Açılışta otomatik olarak yatay (landscape) ve tam ekran çalışır.

---

## Ekran Görüntüleri

`docs/screenshots/` klasöründe gerçek Compose render'ından alınmış görüntüler bulunur
(`gradlew.bat testDebugUnitTest` ile yeniden üretilir):

| Ekran | Dosya |
|---|---|
| Varsayılan Maps (Frankfurt Hbf) | `docs/screenshots/01_maps_default.png` |
| Müzik | `docs/screenshots/02_music.png` |
| Mesajlar | `docs/screenshots/03_messages.png` |
| Radyo | `docs/screenshots/05_radio.png` |
| Telefon | `docs/screenshots/06_phone.png` |
| Bildirimler | `docs/screenshots/07_notifications.png` |
| Ayarlar (Uygulamalar / Sesli Okuma / İzinler) | `docs/screenshots/09_settings_apps.png`, `10_settings_speech.png`, `11_settings_permissions.png` |
| Kompakt (telefon yatay ~892×411 dp) | `docs/screenshots/c01_maps_default_compact.png`, `c02_music_compact.png` |

**Canlı cihaz görüntüsü:** `gradlew.bat installDebug` ile bağlı cihaza kurulup açıldıktan sonra
`adb exec-out screencap -p > C:\Users\Hemta\Desktop\R-Media-Onizleme.png` ile masaüstüne
gerçek ekran görüntüsü kaydedilir (Samsung SM-S938B üzerinde doğrulandı).

### Android Studio @Preview

`app/src/debug/java/com/rmedia/dashboard/ui/preview/Previews.kt` içinde **1280×720 yatay araç
ekranı** ölçüsünde 13 `@Preview` bulunur. Her önizleme tam dashboard kabuğunu (nav rail + sol panel
+ sağ panel başlığı + durum şeridi) ve ilgili ekranı gerçek temayla çizer:

| Önizleme | İçerik |
|---|---|
| `01 · Maps` / `01b · Maps (navigasyon)` | Varsayılan rota ve aktif navigasyon |
| `02 · Müzik` | Kaynak sekmeleri, şimdi çalan kartı, parça listesi |
| `03 · Mesajlar` / `04 · WhatsApp` | Mesaj listesi ve sesli okuma butonları |
| `05 · Radyo` / `06 · Telefon` | İstasyon ızgarası / tuş takımı |
| `07 · Bildirimler` / `08 · Tüm Uygulamalar` | Bildirim merkezi / kurulu uygulamalar |
| `09–11 · Ayarlar` | Uygulamalar, Sesli Okuma, İzinler sekmeleri |
| `12 · Ana ekran (boş)` | Sağ panel boş durumu |

Preview'ler yalnızca **debug** source set'inde tutulur; Release APK'ya (R8 sonrası) dahil edilmez.
Android Studio'da `Previews.kt` dosyasını açıp **Split / Design** görünümünde inceleyebilirsiniz.

---

## Özellikler (v1.0)

### 1. Sol dikey navigasyon barı
- Turuncu/mavi **ev** ikonu (Ana Sayfa)
- Beyaz dört kare — **Tüm Uygulamalar**
- Google Asistan ikonu + **Hey Google** etiketi (Türkçe sesli asistan — R-Media / Google seçilebilir)
- Sarı zil + sarı yuvarlak içinde siyah canlı okunmamış rozeti (ilk açılışta 3 örnek mesaj)
- Gri dişli — **Ayarlar**
- Pembe/kırmızı gradyan çerçeveli koyu daire **mikrofon** butonu

### 2. Orta-sol panel (%35) — 6 kart + mini oynatıcı
- Başlık: kırmızı **R-** + beyaz **Media**, altında gri "Bir uygulama seç, sağda açılsın"
- 2×3, 16 dp köşeli, 3D cam efektli gradient kartlar: Müzik, Maps (varsayılan seçili, 2 dp parlak beyaz çerçeve),
  Telefon, Mesajlar, Radyo, WhatsApp
- **Kart uzun bas (Long-press):** "Uygulama Seç / Değiştir" ekranı açılır; cihazdaki **tüm başlatılabilir uygulamalar**
  (`QUERY_ALL_PACKAGES` + `PackageManager.queryIntentActivities`) gerçek ikon ve adlarıyla listelenir; dokunulan
  uygulama basılan kart yuvasına anında atanır ve **DataStore**'a kalıcı yazılır.
- **Mini oynatıcı:** mor/mavi nota ikonu + o an çalan parça ("Gece Yolu – Mavi Hat" varsayılan),
  ortalanmış `|<`, büyük `#E91E63` yuvarlak oynat/duraklat ve `>|`

### 3. Sağ panel (%65) — gerçek uygulama / medya / video / harita
- Üst bar: geri oku, uygulama simgesi + başlık, tam ekran `[ ]` (sağ paneli tüm ekrana kaplar) ve kapatma `X`
- **Harici uygulamalar bölünmüş (split) açılır:** `ActivityOptions.setLaunchBounds(rightPaneRect)` + `FLAG_ACTIVITY_LAUNCH_ADJACENT`
  ile sağ panel **piksel hassasiyetinde** sınırlandırılır; Android 11–15 freeform/serbest pencere modunda kenetlenir.
- **Maps:** koyu lacivert `#161B33` harita kanvası, parlak turkuaz `#00E5FF` rota, pembe `#FF4081` varış
  dairesi; Frankfurt Hbf / "18 dk · 9,4 km · Trafik akıcı" + pembe **Başlat** hapı; yatay kaydırılabilir
  kapsüller (🏠 Ev, 🏢 İş, ✈️ Havalimanı, 🏛️ Messe, 🏰 Römerberg, ⛽ Benzin) ve dairesel `+` / `−`;
  en altta **🎤 Sesle ara** kapsülü. Harita parmakla kaydırılabilir, yakınlaştırılabilir; **G Maps** ve
  **Waze** kapsülleri kurulu uygulamayı `ActivityOptions.setLaunchBounds` ile sağ panel sınırlarında açar.
- **Müzik:** 📱 Telefon, 🔌 USB, 💾 SD Kart kaynakları; `StorageManager` + `MediaStore` ile gerçek ses
  dosyaları (MP3, FLAC, WAV, M4A, OGG) listelenir, Media3 ExoPlayer ile çalınır (karışık çal, ileri/geri, ilerleme çubuğu).
- **Video (YENİ):** Yan yana **🎵 Müzik / 🎬 Video** filtre çipleri; video dosyaları (MP4, MKV, WEBM, AVI)
  `MediaStore.Video.Media` ile taranır; dokunulduğunda **VideoScreen** sağ panelde kenardan kenara `RESIZE_MODE_FIT`
  ile tam sığdırılarak oynatılır (Media3 `PlayerView`, `useController=false`, özel oynat/duraklat/ilerleme).
- **Mesajlar / WhatsApp:** `NotificationListenerService` ile yakalanan gerçek bildirimler; her mesajın
  yanında **🔊 Tekrar Oku** ve **🎤 Sesli Yanıtla** butonları; okundu say / temizle.
- **Radyo:** İnternet üzerinden canlı yayınlar (hr3, FFH, hr1, planet radio, Harmony FM, Power Türk,
  Radio Paradise, FIP); müzik ve radyo aynı anda çalmaz.
- **Telefon:** Tuş takımı + `ACTION_DIAL` ile sistem araması.
- **Ayarlar (3 sekme):**
  1. **Uygulamalar:** 6 kart yuvası seçici (1–6); seçili yuvaya dokunulan uygulamayı (gömülü/kurulu) atar;
     doluysa sadece o yuva değişir; arama + gömülü şerit + kalıcı DataStore.
  2. **Sesli Okuma:** Otomatik Türkçe okuma aç/kapat, 0.5x–2.0x okuma hızı (varsayılan **0.98x**), Türkçe ses motoru durumu,
     **Türkçe Ses Testi**, TTS ayarları kısayolu; **Asistan Motoru** (R-Media / Google) seçimi; seçili ses + kalite gösterimi;
     **Canlı GPS Hız Göstergesi** aç/kapat; **Ev / İş adresleri** metin alanları (DataStore).
  3. **İzinler:** Bildirim Erişimi, Medya (Ses + Video), Mikrofon, Kişiler (Rehber), Telefon, Konum (GPS hız için)
     durumları ve tek dokunuşla verme/ayarları açma; **Geliştirici Seçenekleri** tek tık ("Serbest Biçimli Pencereler" /
     "Yeniden Boyutlandırmaya Zorla" için); Uygulama Bilgisi kısayolu.

### 4. Sağ alt durum şeridi
Koyu şerit, sağa yaslı: bulut + **8°**, **LTE**, 4 çubuklu turkuaz sinyal, yeşil yatay pil,
**gerçek sistem saati** ve **isteğe bağlı canlı GPS hız göstergesi (km/h)** — Ayarlar → Sesli Okuma → "Canlı GPS Hız Göstergesi" ile açılır.

### 5. Bildirim servisi ve Türkçe sesli okuma (Doğal Akıcı Türkçe)
- `RMediaNotificationService` (`NotificationListenerService`); WhatsApp, Telegram, SMS ve `CATEGORY_MESSAGE`
  bildirimlerini yakalar (grup özeti / sürekli bildirimler atlanır).
- Gönderen numarası `ContactsContract` ile **rehber adına çevrilir**; içeriğin başında **"WhatsApp mesajı geldi. Anne: ..."**,
  **"Telegram mesajı geldi."**, **"Yeni mesaj geldi."** gibi **doğal cümleler** oluşturulur.
- Ayarlarda otomatik okuma açıksa `TextToSpeech(tr-TR)` + **QUALITY_VERY_HIGH (Google Neural Türkçe)** +
  **hız 0.98f / ton 1.0f** ile anında okunur.
- Mesaj satırındaki **🎤 Sesli Yanıtla**: mikrofonu açar, söylenen metni `ACTION_SEND` (WhatsApp) veya `smsto:` (SMS) ile gönderir.

### 6. Türkçe Sesli Asistan (R-Media) — çevrimiçi + çevrimdışı yedekli
- **Google SpeechRecognizer** (`LANGUAGE_MODEL_FREE_FORM`, `tr-TR`, 5 aday) çevrimiçi tanıma.
- Ağ hatası / zaman aşımı / eşleşme yoksa **`EXTRA_PREFER_OFFLINE`** ile **cihaz üstü çevrimdışı tanıma** denemesi (temel komutlar internet olmadan çalışır).
- **Doğal Türkçe yanıtlar**: "Hemen arıyorum", "Rota hazır, gidiyoruz", "Sesi açtım", "Birden fazla Ahmet buldum, hangisini arayayım?"
- **Rehber komutları**: "Babamı ara", "Ahmet'i çaldır", "Ayşe'ye yaz" — Türkçe iyelik/hal eklerini (`-ı, -i, -u, -ü, -e, -a, -yı, -yi, -mı, -mi...`) soyar, `ContactsContract` ile eşleştirir; çoklu eşleşme büyük seçim kartlarıyla çözülür.
- **Araç Bluetooth mikrofonu**: `AudioManager.startBluetoothSco()` + `MODE_IN_COMMUNICATION` otomatik.
- **Ses odaklanması (audio focus ducking)**: TTS / dinleme sırasında müzik kısılır (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`), bittiğinde geri getirilir.

### 7. "Hey Google" butonu — Çift motor destekli
- Ayarlar → **Asistan Motoru**: **R-Media** (yukarıdaki Türkçe asistan) veya **Google** (gerçek `ACTION_VOICE_COMMAND` / `ACTION_ASSIST`) seçilebilir.
- Sol alt **Mikrofon** butonu her zaman **R-Media Türkçe Asistan**'ı dinler.

### 8. Kalıcı ayarlar — Jetpack DataStore (Preferences)
- Tüm ayarlar (6 kart yuvaları, TTS hız/otomatik okuma, asistan motoru, GPS hız, Ev/İş adresleri) **DataStore**'a yazılır; süreç içinde **bellek önbelleği (sync read)** ile anlık okunur, yazma **async**; güncelleme/yeniden kurulum sonrası **ayarlar korunur**.
- Eski `rmedia_prefs` `SharedPreferences` verisi ilk açılışta **otomatik taşınır**.

### 9. Gelen Arama Yönetimi (YENİ v1.0)
- **TelephonyCallback / PhoneStateListener** ile gelen aramaları arka planda yakalar; R-Media kesinlikle kapanmaz veya arka plana düşmez.
- Arama geldiğinde sağ panelin içinde **tam ekran overlay** açılır: arayan kişinin adı, fotoğrafı, büyük **Yeşil "Aç" (Annehmen)** + **Kırmızı "Kapat / Reddet" (Abnehmen)** butonları.
- Türkçe TTS ile **"Gelen arama: [Kişi Adı]"** sesli duyurulur; kullanıcı ister dokunarak ister "Aç" / "Kapat" sesli komutuyla çağrıyı yönetir.
- Arama sırasında müzik/radyo otomatik duraklatılır; görüşme kapandığında müzik kaldığı yerden devam eder ve eski panel geri getirilir.
- `TelecomManager` (API 28+) ile `acceptRingingCall()` / `endCall()` kullanılarak sistem seviyesinde arama kontrolü.
- Foreground servis (`FOREGROUND_SERVICE_TYPE_PHONE_CALL`) ile arama sırasında ekran açık kalır.

### 10. Araç Bluetooth Otomatik Başlatma + Park Yeri Hafızası (YENİ v1.0)
- **Ayarlar → Araç Bağlantısı** bölümüne **"Aracımın Bluetooth'u bağlandığında R-Media'yı otomatik aç"** seçeneği (Switch).
- `BroadcastReceiver` (`BluetoothCarReceiver`) manifest'te statik kayıtlı; `ACTION_ACL_CONNECTED` / `ACTION_ACL_DISCONNECTED` dinler.
- Bluetooth bağlandığında (araç anahtarı çevrildiğinde): uygulama `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_SINGLE_TOP` ile başlatılır.
- Bluetooth ayrıldığında (araç kapatıldığında): son GPS koordinatı (fused/last known location) **"Park Konumu"** olarak DataStore'a kaydedılır.
- Harita hızlı hedeflerine **"🚗 Aracıma Yürü" (🚗 Park)** kapsül butonu eklenir; dokunulduğunda park yerinde rota başlatılır.
- Park zamanı "az önce / X dk önce / X sa önce / X gn önce" formatında gösterilir.

### 11. Hızlı Yanıt Şablonları + Sürüş Modu (YENİ v1.0)
- Mesajlar / WhatsApp / Bildirimler ekranında her satırın altına **⚡ Hızlı Yanıt** çipleri (ilk 2-3 şablon).
- Ayarlar → **Araç Bağlantısı → Hızlı Yanıt Şablonları**'nda en fazla 10 adet özelleştirilebilir Türkçe şablon (varsayılan: "Araç kullanıyorum, birazdan dönerim", "Yoldayım, geliyorum", "Tamam", ...).
- Şablona dokunulduğunda: o mesaj için **sesli yanıt akışı** başlar, şablon metni ön-yüklenir, kullanıcı onaylayıp gönderir.
- Sürüş sırasında tek dokunuşla güvenli yanıt; şablonlar DataStore'da kalıcı.

### 12. Otomatik Ekran Parlaklığı (Gece Sürüşü) (YENİ v1.0)
- Ayarlar → **Araç Bağlantısı → Otomatik Ekran Parlaklığı (Gece Sürüşü)** seçeneği.
- Açıldığında: `Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC` etkinleştirilir (WRITE_SETTINGS izni gerektirir).
- Gece sürüşünde sensör tabanlı parlaklık; gündüzde normal moda döner.
- DataStore'da kalıcı; yeniden başlatmada korunur.

---

## Kurulum ve Derleme

Gereksinimler: **JDK 17**, Android SDK (`platforms;android-35`, `build-tools;34.0.0` / `35.0.0`).
`local.properties` içindeki `sdk.dir` SDK yolunu gösterir (ortam değişkeni gerekmez).

```bat
:: Debug derleme (paket: com.rmedia.dashboard.debug)
gradlew.bat assembleDebug

:: Bağlı cihaz/emülatöre kur ve çalıştır
gradlew.bat installDebug
adb shell am start -n com.rmedia.dashboard.debug/com.rmedia.dashboard.MainActivity

:: Release derleme (R8 küçültme + kaynak küçültme + imzalama, paket: com.rmedia.dashboard)
gradlew.bat assembleRelease
```

Çıktılar:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

### Sürümler
Gradle 8.9 · AGP 8.6.1 · Kotlin 2.0.21 + Compose Compiler eklentisi · Compose BOM 2024.09.03 ·
Material 3 1.3.0 · Media3 1.4.1 · compileSdk 35 · targetSdk 34 · minSdk 26 · Java 17.

### Release imzalama
`keystore/rmedia-release.jks` ve `keystore.properties` (alias `rmedia`) depo kökünde hazır.
`app/build.gradle.kts` bu dosyalar varsa release imzalama yapılandırmasını kullanır; yoksa derleme
kırılmaz, debug imzasına düşer. Gerçek dağıtımdan önce kendi anahtarınızla değiştirin ve bu iki
dosyayı sürüm kontrolüne eklemeyin (`.gitignore` dışlar).

```properties
storeFile=keystore/rmedia-release.jks
storePassword=...
keyAlias=rmedia
keyPassword=...
```

İmza doğrulama:

```bat
"%ANDROID_HOME%\build-tools\35.0.0\apksigner.bat" verify --verbose --print-certs app\build\outputs\apk\release\app-release.apk
```

---

## Kurulum Sonrası İzinler

Ayarlar → **İzinler** sekmesinden tek tıkla verilebilir:

| İzin | Ne için | Not |
|---|---|---|
| Bildirim Erişimi | WhatsApp / Telegram / SMS yakalama ve otomatik okuma | Sistem onay ekranı açılır; R-Media'yı açın |
| Medya / USB / SD (`READ_MEDIA_AUDIO` + `READ_MEDIA_VIDEO`, API ≤ 32 `READ_EXTERNAL_STORAGE`) | Telefon / USB / SD karttaki ses ve video dosyaları | Android 13+ sistem izin penceresi |
| Mikrofon (`RECORD_AUDIO`) | Sesli hedef arama, asistan, Hey Google komutları, **gelen arama TTS duyurusu** | Konuşma tanıma için Google uygulaması gerekir |
| Kişiler (`READ_CONTACTS`) | "Babamı ara", "Ahmet'i çaldır" gibi komutlarda rehber eşleştirme; **gelen arama ismi çözümleme** | |
| Telefon (`CALL_PHONE`, `ANSWER_PHONE_CALLS`, `MANAGE_OWN_CALLS`) | Rehberdeki kişiyi tek dokunuşla doğrudan arama; **gelen arama aç/reddet** | İzin yoksa tuş takımı açılır; sistem arama ekranı kullanılır |
| Konum (`ACCESS_FINE/COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`) | Alt durum şeridinde canlı GPS hızı, rota hedefleri, **park yeri kaydı** | Arka plan konumu park yeri için |
| Bluetooth (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`) | **Araç Bluetooth bağlantısı dinleme**, otomatik başlatma | Manifest'te receiver ile |
| Sistem Ayarları Yazma (`WRITE_SETTINGS`) | **Otomatik ekran parlaklığı** (gece sürüşü) kontrolü | Ayarlar ekranından açılır |
| Bildirim Erişimi (Servis) | `BIND_NOTIFICATION_LISTENER_SERVICE` | Ayarlar → Bildirim Erişimi'nden |
| Foreground Servis (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `FOREGROUND_SERVICE_PHONE_CALL`) | Arka plan müzik/video, **gelen arama overlay** | Otomatik yönetilir |

Türkçe TTS sesi yoksa cihazın **Metin okuma (TTS) ayarlarından** Türkçe ses paketini yükleyin
(Ayarlar → Sesli Okuma → "TTS Ayarları").

Bildirim erişimini test etmek için (debug paketi, örnek):

```bat
adb shell cmd notification allow_listener com.rmedia.dashboard.debug/com.rmedia.dashboard.notifications.RMediaNotificationService
adb shell cmd notification post -S bigtext -t "Anne" wl "Tag" "Akşam yemeğe geliyor musun?"
```

Release paketi için paket adı `com.rmedia.dashboard` olur.

---

## 📦 Dağıtım Paketi (GitHub / Paylaşım)

**`RELEASE_PAKETI/`** klasörü imzalı release APK'yi içerir:

```
RELEASE_PAKETI/
└─ R-Media-v1.0-Kurulum.apk    (v1/v2/v3 imzalı, R8 + kaynak küçültme, 4.1 MB)
```

### GitHub'a Yükleme (Release Asset)

```bat
:: 1) Git deposu yoksa başlat
git init
git add .
git commit -m "R-Media v1.0 — tam özellikli araç multimedya paneli"

:: 2) GitHub'da yeni depo oluştur (Settings → Repository → Create), sonra:
git remote add origin https://github.com/<KULLANICI>/R-Media.git
git branch -M main
git push -u origin main

:: 3) GitHub web arayüzünden: Releases → "Create a new release"
::    Tag: v1.0.0  ·  Title: R-Media v1.0
::    "Attach binaries" → RELEASE_PAKETI/R-Media-v1.0-Kurulum.apk sürükle/bırak
::    Publish release
```

> **Gizlilik:** `keystore/`, `keystore.properties`, `local.properties`, `*.apk`, `build/` klasörleri `.gitignore` ile hariç tutulur. Yüklemeden önce `keystore/` klasörünün **yüklenmediğini** doğrulayın.

---

## Mimari

```
com.rmedia.dashboard
├─ RMediaApp                 Application: prefs, speech, messages, player, radio, repository'ler
├─ MainActivity              Tek aktivite; sensorLandscape, edge-to-edge tam ekran, KEEP_SCREEN_ON
├─ data/
│  ├─ Models.kt              BuiltInApp, AppSlot, InstalledApp, RightContent, VoiceMode, MapProvider,
│  │                          AssistantEngine, ContactAction, ContactChoice, ContactPrompt, VideoTrack
│  ├─ AppPreferences.kt      6 kart ve TTS ayarlarının kalıcılığı (Jetpack DataStore Preferences)
│  ├─ InstalledAppsRepository.kt  PackageManager ile kurulu uygulamalar (Türkçe sıralama)
│  └─ AppIconLoader.kt       Gerçek uygulama ikonları (LruCache)
├─ contacts/
│  └─ ContactResolver.kt     Türkçe ek soyucu + ContactsContract eşleştirici (test edilebilir pure Kotlin)
├─ media/
│  ├─ PlayerManager.kt       Media3 ExoPlayer, kuyruk, demo parça, ilerleme tiki, foreground MediaSession
│  ├─ VideoManager.kt        Ayrı ExoPlayer örneği ile video (VideoScreen için)
│  ├─ MusicRepository.kt     StorageManager + MediaStore (Telefon / USB / SD Kart) — ses + video tarama
│  └─ RadioManager.kt        Ayrı ExoPlayer ile canlı radyo
├─ notifications/
│  ├─ MessageStore.kt        StateFlow + JSON kalıcılık, 3 örnek mesaj tohumu
│  └─ RMediaNotificationService.kt  NotificationListenerService + otomatik TTS (doğal cümleler)
├─ speech/
│  ├─ SpeechManager.kt       TextToSpeech tr-TR, QUALITY_VERY_HIGH, hız 0.98f, ton 1.0f, duck focus, BT SCO
│  └─ VoiceRecognizer.kt     SpeechRecognizer çevrimiçi tr-TR + çevrimdışı yedekli
├─ system/
│  ├─ PermissionUtils.kt     İzin durumları, Geliştirici Seçenekleri, TTS ayarları, Uygulama Bilgisi kısayolları
│  └─ ExternalAppLauncher.kt setLaunchBounds ile harici uygulama / Maps / Waze başlatma (bounded denemeler)
├─ system/SpeedTracker.kt    LocationManager GPS_PROVIDER 1 sn güncelleme, km/h StateFlow
└─ ui/
   ├─ RMediaViewModel.kt     UI durumu, navigasyon, sesli komut işleme, kart atama, müzik/video yükleme,
   │                          rehber çoklu seçim, sesli yanıt akışı, asistan motoru, GPS, Ev/İş adresleri
   ├─ RMediaScreen.kt        Adaptif yerleşim, tam ekran kaplama, toast, SpeechRecognizer/Bluetooth SCO,
   │                          ContactPromptOverlay diyalog, manuel hedef penceresi
   ├─ theme/                 Color, Type (Sora), Theme (koyu M3 şeması), Dimens (Normal / Compact)
   ├─ components/            Rail, LeftPanel (kartlar + mini oynatıcı + combinedClickable long-press),
   │                          RightPane (Video/AppPicker dalları + header ikon), StatusStrip (GPS hız),
   │                          ContactPromptOverlay, SlotIcon, GlassIcon
   └─ screens/               MapScreen, MusicScreen (🎵/🎬 filtre + VideoRow), MessagesScreen (🔊/🎤 butonlar),
                              NotificationsScreen, RadioScreen, PhoneScreen, SettingsScreen (3 sekme + 6 yuva seçici),
                              AllAppsScreen, AppPickerScreen (arama + gömülü + kurulu ızgara), VideoScreen
                              (her ekranın ViewModel'siz *Content bileşeni de burada)
src/debug/java/.../ui/preview/Previews.kt   1280×720 @Preview önizlemeleri (yalnızca debug)
```

- **Yerleşim:** rail + sol panel tam yükseklik; sağ sütun = sağ panel (`weight(1f)`) + durum şeridi.
  Rail sonrası kalan genişlik `weight(0.35f)` / `weight(0.65f)`.
- **Kompakt mod:** yükseklik < 500 dp veya genişlik < 760 dp olduğunda tüm ölçüler küçülür
  (telefon yatay ~411 dp yükseklik); 1280×720 gibi panellerde tam boy kullanılır.
- **Harita:** Canvas üzerinde 1000×600 sanal dünya; rota, nehir, yollar, etiketler, nabız atan pembe
  varış dairesi ve navigasyonda rota üzerinde ilerleyen araç oku çizilir. `detectTransformGestures`
  ile kaydırma/yakınlaştırma desteklenir.
- **Demo parça:** `tools/generate_demo_track.py` ile üretilen 30 sn'lik sentetik WAV
  (`res/raw/demo_gece_yolu.wav`) ilk açılışta mini oynatıcının çalışmasını sağlar. Gerçek dosya
  çalınırsa başlık otomatik olarak parçanın adına döner.
- **Yazı tipi:** Sora (değişken TTF), `res/font/sora_variable.ttf`; lisans `licenses/OFL-Sora.txt`.

---

## Testler

```bat
gradlew.bat testDebugUnitTest
```

- **`RMediaLogicTest`** (11 test): varsayılan kart sırası, 6 kart doluyken index 5'in değişmesi ve
  uyarı, aynı uygulamanın tekrar eklenmemesi, sesli hedef komutları (tüm ön ayarlar + serbest hedef),
  asistan komutları, geri/tam ekran/kapat davranışı, mesaj deposu ve kanal sınıflandırması,
  WhatsApp filtresi ve kompakt ölçü seçimi — **genişletildi:** ContactNameMatcher eksoyuntu,
  AppPicker yuva atama/tekerrür reddi, rehber seçim akışı, asistan motoru/GPS/ev-iş kalıcılığı, yeni RightContent başlıkları.
- **`RMediaScreenshotTest`** (Robolectric + Compose): tüm ekranları JVM üzerinde gerçek Compose
  render'ı ile açar, çökme olmadığını doğrular ve ekran görüntülerini `app/build/screenshots/`
  klasörüne kaydeder (1280×720 tablet ve 892×411 kompakt varyant).

---

## Notlar ve Sınırlamalar

- **Google Maps / Waze:** Yalnızca cihazda yüklüyse açılır; değilse toast ile bilgi verilir.
  `setLaunchBounds` serbest pencere (freeform) destekleyen cihazlarda sağ panele oturur; desteklemeyen
  cihazlarda sistem uygulamayı normal tam ekran açar.
- **Radyo** yayınları internet gerektirir; bağlantı yoksa ekranda hata mesajı gösterilir.
- **Telefon / USB / SD Kart:** USB ve SD kart birimleri `StorageManager` üzerinden bulunur; takılı
  birim yoksa ekranda bilgilendirme görünür. Desteklenen tüm biçimler ExoPlayer'ın yerel codec'lerine
  bağlıdır.
- **Emülatör notu:** Bu geliştirme makinesinde donanım sanallaştırma sürücüsü (AEHD/WHPX) kurulu
  olmadığından x86_64 emülatör başlatılamadı. Bunun yerine `gradlew.bat installDebug` ile bağlı
  fiziksel cihaza (Samsung SM-S938B) kurulum yapıldı, uygulama açıldı ve `adb exec-out screencap`
  ile gerçek ekran görüntüsü alındı; ayrıca JVM (Robolectric) render testleri, derleme, R8/lint ve
  `apksigner`/`aapt2` manifest kontrolleri ile doğrulandı.
- `local.properties`, `keystore/`, `keystore.properties` ve `build/` klasörleri `.gitignore` kapsamındadır.

## Kurulum ve Derleme

Gereksinimler: **JDK 17**, Android SDK (`platforms;android-35`, `build-tools;34.0.0` / `35.0.0`).
`local.properties` içindeki `sdk.dir` SDK yolunu gösterir (ortam değişkeni gerekmez).

```bat
:: Debug derleme (paket: com.rmedia.dashboard.debug)
gradlew.bat assembleDebug

:: Bağlı cihaz/emülatöre kur ve çalıştır
gradlew.bat installDebug
adb shell am start -n com.rmedia.dashboard.debug/com.rmedia.dashboard.MainActivity

:: Release derleme (R8 küçültme + kaynak küçültme + imzalama, paket: com.rmedia.dashboard)
gradlew.bat assembleRelease
```

Çıktılar:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

### Sürümler
Gradle 8.9 · AGP 8.6.1 · Kotlin 2.0.21 + Compose Compiler eklentisi · Compose BOM 2024.09.03 ·
Material 3 1.3.0 · Media3 1.4.1 · compileSdk 35 · targetSdk 34 · minSdk 26 · Java 17.

### Release imzalama
`keystore/rmedia-release.jks` ve `keystore.properties` (alias `rmedia`) depo kökünde hazır.
`app/build.gradle.kts` bu dosyalar varsa release imzalama yapılandırmasını kullanır; yoksa derleme
kırılmaz, debug imzasına düşer. Gerçek dağıtımdan önce kendi anahtarınızla değiştirin ve bu iki
dosyayı sürüm kontrolüne eklemeyin (`.gitignore` dışlar).

```properties
storeFile=keystore/rmedia-release.jks
storePassword=...
keyAlias=rmedia
keyPassword=...
```

İmza doğrulama:

```bat
"%ANDROID_HOME%\build-tools\35.0.0\apksigner.bat" verify --verbose --print-certs app\build\outputs\apk\release\app-release.apk
```

---

## Kurulum Sonrası İzinler

Ayarlar → **İzinler** sekmesinden tek tıkla verilebilir:

| İzin | Ne için | Not |
|---|---|---|
| Bildirim Erişimi | WhatsApp / Telegram / SMS yakalama ve otomatik okuma | Sistem onay ekranı açılır; R-Media'yı açın |
| Depolama / USB (`READ_MEDIA_AUDIO`, API ≤ 32 `READ_EXTERNAL_STORAGE`) | Telefon / USB / SD karttaki ses dosyaları | Android 13+ sistem izin penceresi |
| Mikrofon (`RECORD_AUDIO`) | Sesli hedef arama ve Hey Google komutları | Konuşma tanıma için Google uygulaması gerekir |

Türkçe TTS sesi yoksa cihazın **Metin okuma (TTS) ayarlarından** Türkçe ses paketini yükleyin
(Ayarlar → Sesli Okuma → "TTS Ayarları").

Bildirim erişimini test etmek için (debug paketi, örnek):

```bat
adb shell cmd notification allow_listener com.rmedia.dashboard.debug/com.rmedia.dashboard.notifications.RMediaNotificationService
adb shell cmd notification post -S bigtext -t "Anne" wl "Tag" "Akşam yemeğe geliyor musun?"
```

Release paketi için paket adı `com.rmedia.dashboard` olur.

---

## Mimari

```
com.rmedia.dashboard
├─ RMediaApp                 Application: prefs, speech, messages, player, radio, repository'ler
├─ MainActivity              Tek aktivite; sensorLandscape, edge-to-edge tam ekran, KEEP_SCREEN_ON
├─ data/
│  ├─ Models.kt              BuiltInApp, AppSlot, InstalledApp, RightContent, VoiceMode, MapProvider
│  ├─ AppPreferences.kt      6 kart ve TTS ayarlarının kalıcılığı (SharedPreferences)
│  ├─ InstalledAppsRepository.kt  PackageManager ile kurulu uygulamalar (Türkçe sıralama)
│  └─ AppIconLoader.kt       Gerçek uygulama ikonları (LruCache)
├─ media/
│  ├─ PlayerManager.kt       Media3 ExoPlayer, kuyruk, demo parça, ilerleme tiki
│  ├─ MusicRepository.kt     StorageManager + MediaStore (Telefon / USB / SD Kart)
│  └─ RadioManager.kt        Ayrı ExoPlayer ile canlı radyo
├─ notifications/
│  ├─ MessageStore.kt        StateFlow + JSON kalıcılık, 3 örnek mesaj tohumu
│  └─ RMediaNotificationService.kt  NotificationListenerService + otomatik TTS
├─ speech/SpeechManager.kt   TextToSpeech tr-TR, hız, test, dil durumu
├─ system/
│  ├─ PermissionUtils.kt     İzin durumları ve sistem ekranları
│  └─ ExternalAppLauncher.kt setLaunchBounds ile harici uygulama / Maps / Waze başlatma
└─ ui/
   ├─ RMediaViewModel.kt     UI durumu, navigasyon, sesli komut işleme, kart atama, müzik yükleme
   ├─ RMediaScreen.kt        Adaptif yerleşim, tam ekran kaplama, toast, izin/konuşma launcher'ları
   ├─ theme/                 Color, Type (Sora), Theme (koyu M3 şeması), Dimens (Normal / Compact)
   ├─ components/            Rail, LeftPanel (kartlar + mini oynatıcı), RightPane, StatusStrip, GlassIcon
   └─ screens/               MapScreen + MapData, MusicScreen, MessagesScreen, NotificationsScreen,
                             RadioScreen, PhoneScreen, SettingsScreen, AllAppsScreen
                             (her ekranın ViewModel'siz *Content bileşeni de burada)
src/debug/java/.../ui/preview/Previews.kt   1280×720 @Preview önizlemeleri (yalnızca debug)
```

- **Yerleşim:** rail + sol panel tam yükseklik; sağ sütun = sağ panel (`weight(1f)`) + durum şeridi.
  Rail sonrası kalan genişlik `weight(0.35f)` / `weight(0.65f)`.
- **Kompakt mod:** yükseklik < 500 dp veya genişlik < 760 dp olduğunda tüm ölçüler küçülür
  (telefon yatay ~411 dp yükseklik); 1280×720 gibi panellerde tam boy kullanılır.
- **Harita:** Canvas üzerinde 1000×600 sanal dünya; rota, nehir, yollar, etiketler, nabız atan pembe
  varış dairesi ve navigasyonda rota üzerinde ilerleyen araç oku çizilir. `detectTransformGestures`
  ile kaydırma/yakınlaştırma desteklenir.
- **Demo parça:** `tools/generate_demo_track.py` ile üretilen 30 sn'lik sentetik WAV
  (`res/raw/demo_gece_yolu.wav`) ilk açılışta mini oynatıcının çalışmasını sağlar. Gerçek dosya
  çalınınca başlık otomatik olarak parçanın adına döner.
- **Yazı tipi:** Sora (değişken TTF), `res/font/sora_variable.ttf`; lisans `licenses/OFL-Sora.txt`.

---

## Testler

```bat
gradlew.bat testDebugUnitTest
```

- **`RMediaLogicTest`** (11 test): varsayılan kart sırası, 6 kart doluyken index 5'in değişmesi ve
  uyarı, aynı uygulamanın tekrar eklenmemesi, sesli hedef komutları (tüm ön ayarlar + serbest hedef),
  asistan komutları, geri/tam ekran/kapat davranışı, mesaj deposu ve kanal sınıflandırması,
  WhatsApp filtresi ve kompakt ölçü seçimi.
- **`RMediaScreenshotTest`** (Robolectric + Compose): tüm ekranları JVM üzerinde gerçek Compose
  render'ı ile açar, çökme olmadığını doğrular ve ekran görüntülerini `app/build/screenshots/`
  klasörüne kaydeder (1280×720 tablet ve 892×411 kompakt varyant).

---

## Notlar ve Sınırlamalar

- **Google Maps / Waze:** Yalnızca cihazda yüklüyse açılır; değilse toast ile bilgi verilir.
  `setLaunchBounds` serbest pencere (freeform) destekleyen cihazlarda sağ panele oturur; desteklemeyen
  cihazlarda sistem uygulamayı normal tam ekran açar.
- **Radyo** yayınları internet gerektirir; bağlantı yoksa ekranda hata mesajı gösterilir.
- **Telefon / USB / SD Kart:** USB ve SD kart birimleri `StorageManager` üzerinden bulunur; takılı
  birim yoksa ekranda bilgilendirme görünür. Desteklenen tüm biçimler ExoPlayer'ın yerel codec'lerine
  bağlıdır.
- **Emülatör notu:** Bu geliştirme makinesinde donanım sanallaştırma sürücüsü (AEHD/WHPX) kurulu
  olmadığından x86_64 emülatör başlatılamadı. Bunun yerine `gradlew.bat installDebug` ile bağlı
  fiziksel cihaza (Samsung SM-S938B) kurulum yapıldı, uygulama açıldı ve `adb exec-out screencap`
  ile gerçek ekran görüntüsü alındı; ayrıca JVM (Robolectric) render testleri, derleme, R8/lint ve
  `apksigner`/`aapt2` manifest kontrolleri ile doğrulandı.
- `local.properties`, `keystore/`, `keystore.properties` ve `build/` klasörleri `.gitignore` kapsamındadır.
