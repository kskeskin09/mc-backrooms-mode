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
- **Yerleşim:** bölgelerin (grid hücreleri) %25'inde bir tane (92 blokluk hücrelerle; 150'likte %40'tı); varışın 5x5 bölgesinde yok. Hasar almaz, itilmez, dünyayla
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
- Test: `/backrooms level5 scare ghost_train`.

## Korkular ve kovalamacalar (0.14.0, Kerem'in planı)
Plan dokümanı (Kerem düzenledi, şartname odur): https://claude.ai/artifact/Ms1vbuXqzEU9KjcB17vf4H
- **Yönetici:** `event/Scares` her oyuncu için iki saat tutar: küçük korkular (~95 sn tam akılda, ~40 sn sıfır akılda) ve
  büyük olay (~330/190 sn). Yalnız gezen oyuncuya %25 daha sık. Levele girince ilk 60 sn küçük, 120 sn büyük yok.
  Aynı levelde iki kovalamaca arası en az 170 sn. Gerçekleşen her korku akıl sağlığını biraz düşürür (`scare/Scare.sanityCost`: küçükler %0.5–1, jumpscare %2.5; saatte ~%10–20). Kerem (2026-12-18): abartmasın, korkular tek başına aklı %25'in altına indirmez (`Scare.FLOOR`); badem suyu ileride eklenecek.
- **İstemci tarafı:** çoğu korku sadece o oyuncunun ekranında olur (`client/ClientScares`), bloklar sadece onun
  istemcisinde değişir ve geri konur; bitince sunucuya `ScareDonePayload` gider, akıl sağlığı orada düşer.
- **Her yerde:** jumpscare (tam ekran yüz 0.35–0.5 sn, çığlık, sarsıntı). Kovalanırken akıl ayrıca saniyede 0.1 (10 sn'de %5)
  düşer (Bekçi, tren, koşan, el, hareket eden Ağlayan). Siyah figürler (Kerem 2026-12-18): hep ekranın sağ/sol kenarında
  belirir, en çok 4 sn kalır; kadrajdan çıkınca ya da kamerayı ona çevirince hemen kaybolur. Akıl %50 altında: kenardaki figür, arkada ayak sesleri (Kerem 2026-12-18: zeminin kendi oyuncu adım sesi, dünyada 14 bloktan arkana kadar adım adım yaklaşır), sahte "<oyuncu> bir çıkış buldu".
- **L0:** sönen koridor (Kerem 2026-12-18: lambalar uzaktan sana doğru hızla söner, uğultu sönen lamba oranında %30a kadar azalır, tam üstündeki lamba en sonda 1 sn sönünce kesilir; ilk lambalarla
  kısık ve yavaş bir koşu başlar, karardıkça hızlanır/yükselir/yaklaşır; sadece üstündekiler kalınca ~7 sn karanlık; %25 ihtimalle
  0.3 sn yüz (siyah maskeli, parlayan gözlü, tilki-tavşan kulaklı, kırık altın dişli; ekranın yanları açık); ışıklar yanınca koşu
  biter; zarar vermez, başkaları görmez) veya jumpscare; koridor sonunda figür; yandaki duvara vuruş (gerçek parmak boğumu vuruşu: kısa tık + boş alçıpan gümbürtüsü, 3 vuruş).
- **L1: Bekçi** (`WatchmanEntity`): siyah giyimli, fötr şapkalı, elinde eski fener; yürür, görünce koşar, yakalarsa
  öldürür. Görüş 30 blok (eğilirsen 12), görüş açısı ±70°, 4.5 bloğa kadar her yönden fark eder, sütun arkasına saklan.
  Duyar (Kerem 2026-12-18), ses barıyla aynı ölçek (`event/Noise`): eğilerek yürürken 4, yürürken 10, koşarken 18 blok,
  zıplama ~16, koşarak zıplama ~23, kapı/düşüş/hasar da. Sesler üst üste biner (toplanmaz). Sesli sohbette ses şiddetine göre: fısıltı 4, yüksek ses 20 blok (dBFS ölçümü). 12 bloktan yakında duyarsa kovalar;
  uzaktaysa sesin geldiği noktaya yürür (30 sn'de ulaşamazsa vazgeçer). Sesi müzik değil, hırıltı (kovalarken arada bir). Hareket sensörlü ışıklar onu da görür.
  Feneri gerçek ışık verir. Yakalayınca 0.5 sn yüzü ekranı kaplar (jumpscare), sonra ölürsün. 5 dk sonra / herkes uzaktaysa görünmeden kaybolur. Küçük: uzakta 7–8 sn araba alarmı (Kerem 2026-12-18).
- **L2:** çatıda bakınca kaybolan figür, camda yüz, jumpscare.
- **L3:** baktığın yazı okurken soldan sağa **harf harf** ~1.5 sn'de değişir ("BEHIND YOU" / "IT SEES YOU"; Kerem 2026-12-18), başını çevirince eski haline döner. Kareler `tools/make_level3_writing.py` → `Level3WritingFrames`. Jumpscare.
- **L4: Tren** (`TrainEntity`): bozuk, cızırtılı "the train is coming" anonsu, ~7 sn sonra en yakın raydan 18 vagonlu (270 blok; 3 vagonluk 6 varlık, saate göre birlikte ilerler) tren
  90 blok/sn geçer (Kerem 2026-12-18: 3–4 kat hızlı, rayın örslerin dışındaki en kenar şeritleri güvenli; daha uzun; ses trene en yakın noktada çalan döngü, yaklaştıkça yükselir, uzaklaşınca
  kısılır, hafif Doppler; geliş sırasında derin, uyumsuz korna — `client/TrainSoundInstance`, `train_pass`/`train_horn`), raydakini öldürür (eski anonslar da duruyor). Küçük: karşı perondaki bankta oturan, ikinci bakışta
  ya da yaklaşınca kaybolan figür.
- **L5: Koşan** (`RunnerEntity`): sisin içinden rayın ortasından koşar, arkasındaki lambalar söner. Merkez çizgisinden
  2.2 bloktan yakındaysan ölürsün: kenar ray/çakıl, çıkıntı ya da STAFF kapı girintisi güvenli (yorum, Kerem'e söylendi).
  Küçük: uzak lamba kırmızıdan beyaza parlayıp söner; raylar deprem gibi sarsılır; hayalet trenin camında bazen yüz.
- **L6:** kabin kapısı 1 sn içinde birkaç kez açılıp kapanır; salonda lambalar sırayla söner ve hemen yanar; lavabo
  aynasında arkanda beyaz önlüklü biri: aynalar gerçek (bkz. [levels/level6.md](levels/level6.md#aynalar)), figür aynanın
  arkasındaki ayna-odada, arkanda duran birinin yansıması olarak durur (`ApparitionEntity.COAT`, L7'de `COAT_BLOODY`);
  aynaya bakana kadar arkanda kalır, görünce sting, dönünce kaybolur. Jumpscare.
- **L7: El** (`HandEntity`, Kerem 2026-12-18): kanın 3 blok yakınındaysan kandan ~2 blok genişliğinde dev bir el fırlar
  (0.25 sn), sonra 1 sn boyunca durmadan üstüne gelir; o saniyenin sonunda ilk mesafenden 2 blok daha uzağa uzanır. O
  2 bloğu kaçabildiysen kurtulursun. Sana değdiği an tutar, geri döner ve seni kanın 10 blok derinine çeker
  (`Scares.grabs`). Kanın altında vanilla boğulma süresinde (~15 sn) can biter, yukarı yüzmek sudan yavaştır.
  Küçük: kan lekeleri yayılır, kabarcıklar, aynada kanlı figür.
- Sesler: `tools/make_scare_sounds.py` (anons sesi ffmpeg flite ile), dokular: `tools/make_scare_textures.py`.
