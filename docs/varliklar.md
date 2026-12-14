# Varlıklar (entity'ler)

Şu an tek gerçek canlı **Ağlayan** (Level 3). Level 5'teki hayalet tren bir istemci efektidir. Level 0, 1, 2, 4, 5'te yaratık yok
(Level 5 için Kerem "şimdilik yaratık yok" dedi).

## Ağlayan / The Weeping (`entity/WeeperEntity`, Level 3)
**Görünüş (Kerem'in tasarımı, 2026-12-13):** 3 blok boyunda, simsiyah, ince, uzun uzuvlu; **4 kol** (omuzlarda uzun çift,
göğüste kısa çift), hepsi öne uzanmış, hafif çarpık; başı biraz sarkık; **3 göz** (parlar, `EyesLayer` + `weeper_eyes.png`);
yüzün geri kalanı gövdeden bir ton açık bir maske. Doku `textures/entity/weeper.png` (128x64, `tools/make_weeper.py`).
Tasarım görselleri proje klasöründe: `weeper/weeping-tasarim.png`, `weeper/weeping-doku.png`.

**Davranış:**
- **Işıkta donar** (kaybolmaz, adım ortasında taş gibi kalır): tünel ışıkları açıkken ya da üstünde bir el feneri ışını varken.
  Zayıf pilin titreme anlarında ve kesinti öncesi ışık titremelerinde hareket edebilir. Donunca her sesi anında kesilir.
- **Karanlıkta** 6 blok/sn hareket eder (koşudan biraz hızlı: sadece koşarak zıplayan kaçabilir).
- **Duyma:** koşan 28, yürüyen 16, eğilerek yürüyen 8 blok; duran oyuncuyu hiç duymaz (ama 2 blok içindeyse yine yakalar).
  Duyduğu en yakın oyuncuya gider; yoksa tünelden tünele dolaşır (geri dönmez).
- **Ağlama:** 4–5 sn, 80 bloktan duyulur; 15 blok içinde biri varken ağlamaz. **Adımlar:** kuru dal çıtırtısı, 24 blok.
- **Yerleşim:** bölgelerin (grid hücreleri) %40'ında bir tane; varışın 3x3 bölgesinde yok. Hasar almaz, itilmez, dünyayla
  kaydedilmez (`Level3` takip eder). Çıkış koridoruna giremez (kapı aralığına bile); içerideki hiçbir şey onu etkilemez.
- Karanlıkta yüzüne bakan bir Ağlayan'a 10 blok içinde görüş hattı varsa sis açılır (gözleri görünsün diye).

**Yakalama (≤2 blok), v0.12.1 kuralı (Kerem, 2026-12-14):**
1. Kurban donar ve ona döndürülür, yüksek sesli çığlık. ~1,2 sn içinde (`CaughtOverlay`): görüntü kenarlardan güçlenen
   karıncalanma, Ağlayan ekranın her yerine kara toz savurur (hemen kararmaz), görüntü kırmızıya kayar, titreme toz ve
   kırmızılık arttıkça şiddetlenir; toz yüzü tamamen kaplayınca ekran kararır ve oyuncu **gerçekten ölür** (ölüm ekranı,
   "… Ağlayan'ın kara tozuna gömüldü"). İzleyenler aynı sürede kara tozun kurbanı kapladığını görür (parçacıklar).
2. Işıklar **hemen yanar** (kurban yüzünü görür) ama **siren devam eder** ve elektrik döngüsü Ağlayan "yiyene" kadar durur.
3. Bitince siren durur, ışıklar açık kalır (yeni bir aydınlık süre başlar) ve Ağlayan donar.
4. Respawn'da Level 3 doğma noktasında uyanır; sadece giydiği hazmat, 1 el feneri ve en dolu pil kalır, gerisi silinir
   (eşya yere düşmez). Ölüyken diğerleri leveli geçerse, respawn'da onların uyandığı yeni levelde uyanır.
5. **Kurtarma yok** artık (eskiden ışık/başkasının feneri kurtarıyordu). Not: `WeeperEntity` javadoc'unda hâlâ eski
   "rescued" anlatımı geçiyor; davranışın doğrusu burası ve `Level3`.

## Hayalet tren (`Level5` + `client/GhostTrainClient`, Level 5)
- İlki 1–2 dk sonra, sonra her 4–6 dk'da bir. Sadece düz rayda ya da bir kavşak kolunun aşağısında.
- Sisin içinden bir far çıkar, duvarları aydınlatır, sis parlar; tren sesi giderek yükselir; en yüksek noktada (çarpmak
  üzereyken) ışık ve ses 4 tick içinde **bir anda yok olur**. Toplam ~8 sn. Zarar vermez.
- Ayrıca ara sıra uzaklarda tren/ray uğultusu (`DistantTrains`), her seferinde başka yönden.
- Test: `/backrooms debug train`.
