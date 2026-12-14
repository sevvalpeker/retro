# 🕹️ Retro

**Dört arcade oyunu, tek uygulama.** Uzay savaşı, blok bulmaca, yılan ve 2048, hepsi internetsiz, reklamsız ve kişisel veri toplamadan.

Kotlin ve Jetpack Compose ile yazılmış bir Android uygulaması. Görsellerin, müziklerin ve ses efektlerinin neredeyse tamamı **kodla üretilir**: dışarıdan ses ya da müzik dosyası yoktur.

---

## 🎮 Oyunlar

| | Oyun | Açıklama |
|---|---|---|
| 🚀 | **Space Warrior** | Hikâyeli uzay nişancısı: 10 sektör, 1000 seviye. Gemi şeklinde düşmanlar, ateş eden boss'lar, final boss **Leviathan Prime**. Yolda Hızlı / Sert / Çoklu Atış güçleri, hangarda gemi geliştirmeleri. |
| 🧱 | **Block Blaster** | Blokları tahtaya yerleştir, satır ve sütunları patlat, kombo yap. C4, Tsunami ve Yıldırım güçleri, coin ile geri alma, her gün yeni bir **Günün Tahtası**. |
| 🐍 | **Yılan** | Klasik yılan, modern görünümle: uzadıkça hızlanır. |
| 🔢 | **2048 Pro** | 4x4, 5x5 veya 6x6 tahta. Kayan taş animasyonları, çekiç ve dinamit güçleri, coin ile geri alma. |

## ✨ Özellikler

- **Coin ekonomisi:** Oynadıkça coin kazan; mağazadan güçlendirme, gemi ve renk teması al, oyun bitince coin'le devam et.
- **Her gün yeni bir şey:** Günlük 3 görev, haftalık etkinlikler, günlük ödül, oyun serisi 🔥 ve hafta sonu **Altın Saat** (coin x2).
- **Rozetler ve profil:** 44 rozet, XP ve seviye, avatar, unvan ve çerçeve. Arkadaşlarla oyuncu kodu üzerinden rekor karşılaştırma.
- **Ses:** Kodla bestelenmiş, rahatlatıcı lo-fi müzikler ve yumuşak ses efektleri.
- **Yerel bildirimler:** Günlük ödül, seri ve Altın Saat hatırlatmaları (ayarlardan kapatılabilir).
- **Çevrimdışı:** İnternet izni yok, reklam yok, gerçek parayla satın alma yok, veri toplanmaz.

## 🛠️ Teknik bilgiler

| | |
|---|---|
| Dil | Kotlin 2.2 |
| Arayüz | Jetpack Compose + Material 3, Navigation Compose |
| Oyun döngüsü | Space Warrior: `SurfaceView` + ayrı oyun iş parçacığı, 1080 birimlik sanal çözünürlük (her ekrana ölçeklenir) |
| Ses | `SoundPool` (efektler) ve `MediaPlayer` (müzik). Sesler ilk açılışta kodla sentezlenip önbelleğe yazılır (`audio/Dsp.kt`) |
| Kayıt | `SharedPreferences` (yalnızca cihazda) |
| Min / Hedef SDK | 26 (Android 8.0) / 36 |
| Derleme | Gradle 9.4, Android Gradle Plugin 9.1, JDK 21 |

### Proje yapısı

```
app/src/main/java/com/miniplay/
├── MainActivity.kt          # Giriş noktası, ekranlar arası gezinme
├── audio/                   # Ses sentezi (Dsp), müzik (Music), efektler (Sfx)
├── data/                    # Coin, görevler, rozetler, profil, hangar, bildirimler...
├── ui/
│   ├── spacewarrior/        # Oyun motoru, düşmanlar, boss'lar, hikâye
│   ├── blockblast/          # Block Blaster ekranı ve oyun mantığı
│   ├── snake/               # Yılan
│   ├── theme/               # Renkler ve temalar
│   └── ...                  # Ana ekran, mağaza, profil, başarımlar, ortak arayüz
├── Game2048Screen.kt
└── Game2048ViewModel.kt
play-store/                  # Google Play mağaza metni ve form cevapları
docs/                        # Gizlilik politikası (GitHub Pages ile yayınlanır)
```

## 🚀 Derleme ve çalıştırma

1. Projeyi klonla:
   ```bash
   git clone https://github.com/sevvalpeker/retro.git
   ```
2. **Android Studio** ile aç; Gradle senkronizasyonu bitince ▶ **Run**'a bas.

Komut satırından test APK'sı almak için:

```bash
./gradlew assembleDebug
```

Çıktı: `app/build/outputs/apk/debug/app-debug.apk`

Birim testleri (oyun kuralları) çalıştırmak için:

```bash
./gradlew testDebugUnitTest
```

> **Windows notu:** Kullanıcı klasörünün adında Türkçe karakter (ş, ğ, ı...) varsa Gradle `Unable to establish loopback connection` hatası verebilir. Çözüm, Java'nın geçici soket dosyalarını ASCII bir klasöre yönlendirmek (proje dosyalarına değil, bilgisayarına özel ayarlara):
>
> 1. `%USERPROFILE%\.gradle\gradle.properties` dosyasına ekle:
>    ```properties
>    org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8 -Djdk.net.unixdomain.tmpdir=C:\\Users\\Public
>    ```
> 2. Komut satırından derliyorsan bir kez çalıştır (yeni açılan terminallerde geçerli olur):
>    ```bat
>    setx GRADLE_OPTS "-Djdk.net.unixdomain.tmpdir=C:\Users\Public"
>    ```

## 🔒 Gizlilik

Retro hiçbir kişisel veriyi toplamaz veya bir sunucuya göndermez. Ayrıntılar: [Gizlilik Politikası](https://sevvalpeker.github.io/retro/privacy-policy.html)

## 📄 Lisans

Tüm hakları saklıdır. Kodu incelemek serbesttir; izinsiz kopyalanıp yayınlanamaz.
