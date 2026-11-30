# Finans Takip (Android, Kotlin + Jetpack Compose + Room)

## Kurulum / APK üretme
1. Android Studio (Koala veya yeni) kurun, `FinansTakip` klasörünü "Open" ile açın; Gradle sync bitene kadar bekleyin (ilk seferde internet gerekir).
2. Menü: Build > Build Bundle(s) / APK(s) > Build APK(s). 
   Komut satırı: `./gradlew assembleDebug` (Android Studio wrapper'ı oluşturur) 
   Çıktı: `app/build/outputs/apk/debug/app-debug.apk`
3. APK'yı telefona kopyalayın, Dosyalarım'dan açın; "Bilinmeyen kaynaklardan yükleme" iznini verin. Veya USB hata ayıklama ile Android Studio'dan Run edin.
4. Uzun süreli kullanım için Build > Generate Signed App Bundle/APK ile kendi anahtarınızla imzalı release APK üretin ve anahtarı saklayın. 
   Not: Farklı imzalı APK üstüne kurulmaz; önce yedek alın.

## Yedekleme ve geri yükleme
- Ayarlar > "Yedek Al (JSON)": paylaşım menüsünden Dosyalarım/Drive/e-posta ile kaydedin.
- Ayarlar > "Yedekten Geri Yükle": JSON dosyasını seçin; onaydan sonra mevcut kayıtlar yedektekilerle DEĞİŞTİRİLİR.
- Telefonu değiştirirken veya uygulamayı kaldırmadan önce mutlaka yedek alın (kaldırınca veri silinir; otomatik bulut yedeği kapalıdır).

## Teknik notlar
- Tutarlar kuruş cinsinden Long saklanır, gösterimde BigDecimal kullanılır (kayan nokta hatası yok). Giriş: `1.234,56` veya `1234,56`.
- Birikim giderden ayrı tutulur; analizde yalnızca "Gelir − Gider − Birikim" satırında düşülür.
- Ana ekranda toplam gösterilmez; hesaplama yalnızca "Hesapla" ile yapılır.
- Hiç Android izni istenmez.
