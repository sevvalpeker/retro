# Retro – Google Play Yükleme Rehberi

Son güncelleme: 20 Kasım 2026 · Paket adı: `com.miniplaygames.app` · Sürüm: 1.1 (versionCode 2)

Geliştirici: **Peker** · İletişim: **peker9806@gmail.com**

---

## 0. Yüklemeden önce ZORUNLU

- [ ] **Paket adı kararı:** `com.miniplaygames.app` olarak ayarlandı. İlk yüklemeden sonra **asla değiştirilemez**. Farklı bir ad istiyorsan `app/build.gradle.kts` içindeki `applicationId`'yi yüklemeden ÖNCE değiştir.
- [ ] **Yükleme anahtarı (.jks):** Android Studio → Build → Generate Signed App Bundle → Create new. Proje klasörünün DIŞINA kaydet ve **dosyayı + şifreleri yedekle**.
- [ ] **Release sürümünü telefonda dene:** Küçültülmüş (R8) sürüm bazen sadece çalışırken ortaya çıkan hatalar verir. 4 oyunu, mağazayı, hangarı, profili, görevleri ve bildirim iznini baştan sona dene.
- [ ] **Gizlilik politikası:** Metin hazır. GitHub'da Settings → Pages → "Deploy from a branch" → `main` / `/docs` → Save ile yayınla. Adres: https://sevvalpeker.github.io/retro/privacy-policy.html
- [ ] **Görseller:** 512×512 simge, 1024×500 öne çıkan grafik, en az 2 ekran görüntüsü (bkz. bölüm 2).

> Not: Paket adı değiştiği için telefondaki eski test sürümü ayrı bir uygulama olarak kalır (eski kayıtlar yeni sürüme taşınmaz). Eskisini silebilirsin.

---

## 1. Mağaza girişi (Store listing)

**Uygulama adı** (en fazla 30 karakter)
```
Retro
```

**Kısa açıklama** (en fazla 80 karakter — bu 80)
```
Uzay savaşı, blok bulmaca, yılan ve 2048 tek uygulamada. Reklamsız, internetsiz!
```

**Tam açıklama** (en fazla 4000 karakter)
```
Retro, dört farklı oyunu tek bir uygulamada toplar. İnternet gerekmez, reklam yoktur, gerçek parayla satın alma yoktur. Aç ve oyna!

🚀 SPACE WARRIOR
Tiran Kraal'ın Karanlık Filosu galaksiyi yutuyor ve sen son Işık Kanadı pilotusun. 10 sektör, 1000 seviye! Her seviyenin kendi zorluğu var: hız fırtınaları, kamikaze yağmurları, nişancı pusuları, elit muhafızlar. Dev boss'ları alt et, yolda Hızlı Atış, Sert Atış ve Çoklu Atış güçlerini topla. Hangarda gemini geliştir, yeni gemiler aç ve sonunda amiral gemisi Leviathan Prime ile yüzleş.

🧱 BLOCK BLASTER
Blokları tahtaya yerleştir, satır ve sütunları doldurup patlat. Art arda temizle, kombo yap! C4, Tsunami ve Yıldırım güçleriyle zor anlardan kurtul. Bölümleri geç ve her gün herkesin aynı tahtayla oynadığı "Günün Tahtası"nda kendini dene.

🐍 YILAN
Klasik yılan oyunu, modern görünümle. Yemleri topla, uzadıkça hızlan, kendine çarpma!

🔢 2048 PRO
Sayıları birleştir, 2048'e ulaş! 4x4, 5x5 veya 6x6 tahta seç. Çekiç ve dinamit güçleri, hamle geri alma ve kayarak hareket eden taşlarla klasik oyunun en akıcı hali.

🎯 HER GÜN YENİ BİR ŞEY
• Günlük 3 görev ve bonus sandığı
• Haftalık etkinlikler ve o haftaya özel temalar
• Günlük ödül ve oyun serisi 🔥
• Hafta sonları Altın Saat: coin kazancı iki katı!

🏅 TOPLA VE KİŞİSELLEŞTİR
• Yaygından efsaneviye 44 rozet
• Coin'lerle güçlendirme, gemi ve renk teması aç
• Profilini avatar, unvan ve çerçeveyle süsle
• Oyuncu kodunu arkadaşlarınla paylaş, rekorlarınızı karşılaştırın

✨ ÖZELLİKLER
• Tamamen çevrimdışı – internet bağlantısı gerekmez
• Reklam yok, gerçek parayla satın alma yok
• Kişisel veri toplanmaz
• Rahatlatıcı müzikler ve yumuşak ses efektleri (ayarlardan kapatılabilir)
• Kaldığın yerden devam: oyunların otomatik kaydedilir

Kısa molalar da uzun oyun seansları da için ideal. Hemen indir ve rekorunu kır!
```

**Uygulama kategorisi:** Oyun → Arcade (alternatif: Gündelik / Casual)
**Etiketler:** Arcade, Bulmaca, Gündelik, Çevrimdışı
**Geliştirici adı:** Peker (Play Console hesabında "Geliştirici adı" olarak bunu yaz)
**İletişim e-postası:** `peker9806@gmail.com` (mağazada herkese açık görünür)
**Gizlilik politikası URL'si:** `https://sevvalpeker.github.io/retro/privacy-policy.html`

---

## 2. Görseller

| Görsel | Boyut | Not |
|---|---|---|
| Uygulama simgesi | 512 × 512 PNG | Android Studio: `res` → sağ tık → New → Image Asset → `ic_launcher-playstore.png` üretir |
| Öne çıkan grafik | 1024 × 500 PNG/JPG | Zorunlu. Uygulama adı + 4 oyunun renkleri yeterli |
| Telefon ekran görüntüleri | En az 2, önerilen 6–8 | Emülatörün yan menüsündeki 📷 ile al |

Önerilen ekran görüntüleri: Ana ekran · Space Warrior boss savaşı · Block Blaster kombo anı · Yılan · 2048 · Görevler · Profil & rozetler · Hangar

---

## 3. Uygulama içeriği (App content) formları

### Gizlilik politikası
Şu adresi gir: `https://sevvalpeker.github.io/retro/privacy-policy.html`

### Reklamlar
**"Hayır, uygulamamda reklam yok."**

### Uygulama erişimi
**"Tüm işlevler özel erişim gerektirmeden kullanılabilir."** (Giriş/hesap yok.)

### İçerik derecelendirmesi (IARC anketi)
- Kategori: **Oyun**
- Şiddet: **Evet** → fantastik / çizgi film tarzı şiddet (uzay gemileri vuruluyor, patlamalar). İnsanlara/gerçekçi karakterlere yönelik **değil**, kan **yok**.
- Cinsellik, küfür, uyuşturucu/alkol/tütün: **Hayır**
- Kumar / şans oyunu: **Hayır** (sandıklar ve ödüller sadece oyun içi coin ile; gerçek para veya parayla alınabilen bir şey yok)
- Kullanıcılar arası iletişim / içerik paylaşımı (uygulama içinde): **Hayır** (oyuncu kodu sadece telefonun kendi paylaş menüsüyle, kullanıcı isterse gönderilir)
- Konum paylaşımı: **Hayır**
- Dijital ürün satın alma: **Hayır**

Beklenen sonuç: düşük yaş derecelendirmesi (ör. PEGI 7 / ESRB Everyone 10+ civarı).

### Hedef kitle ve içerik
Önerilen: **13 yaş ve üzeri** gruplarını seç.
> 13 yaş altını seçersen uygulama Google'ın "Aileler" politikasına tabi olur ve ek inceleme gerekir (ör. akşam saatlerindeki Altın Saat bildirimi sorgulanabilir). İlk yayın için 13+ daha az zahmetlidir.

### Veri güvenliği (Data safety)
- "Uygulamanız gerekli kullanıcı verisi türlerinden herhangi birini topluyor veya paylaşıyor mu?" → **Hayır**
  - Neden: Tüm veriler cihazda kalır; hiçbir şey geliştiriciye veya üçüncü tarafa gönderilmez. Oyuncu kodunu kullanıcı kendi isteğiyle, telefonun paylaş menüsüyle gönderir; bu Google'ın tanımında "toplama" sayılmaz.
- Hesap oluşturma: **Yok**

### Diğer beyanlar
- Haber uygulaması: Hayır · Devlet uygulaması: Hayır · Finansal özellikler: Yok · Sağlık: Yok

---

## 4. Yayın paketi (AAB) oluşturma

1. Android Studio → **Build → Generate Signed App Bundle or APK** → **Android App Bundle**
2. Yükleme anahtarını seç (veya **Create new…** ile oluştur)
3. **release** seç → Finish → çıktı: `app/release/app-release.aab`
4. Play Console'da **Play App Signing**'i kabul et (varsayılan).

Her güncellemede `app/build.gradle.kts` içinde `versionCode`'u 1 artır (2 → 3 → 4...) ve `versionName`'i değiştir (1.1 → 1.2).

---

## 5. Test ve yayın sırası

1. **Dahili test** (Internal testing): AAB'yi yükle, kendi telefonunda Play'den indirip dene. (Yüklemeden hemen sonra yapılabilir.)
2. **Kapalı test** (Closed testing): Hesabın **13 Kasım 2023'ten sonra açılmış kişisel hesapsa zorunlu** → **en az 12 test kullanıcısı, 14 gün kesintisiz**. Arkadaş/aile e-postalarını test listesine ekle; hepsi katılım bağlantısını açıp uygulamayı yüklemeli.
3. 14 gün dolunca Play Console'dan **üretim erişimi** başvurusu yap.
4. Onay sonrası **Üretim** (Production) sürümünü yayınla. İlk inceleme birkaç gün sürebilir.

Şirket hesabı veya 2023 öncesi kişisel hesap ise 2. adım zorunlu değildir; doğrudan üretime gönderebilirsin.
