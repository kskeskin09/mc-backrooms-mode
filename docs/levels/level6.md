# Level 6 — Olimpik havuz

## Giriş
Level 5'in ortak çıkışındaki beş iç kapı, ilk odadaki beş ayrı kabine öncelik verir.
Aynı kapı tekrar kullanılırsa boş kabin atanır. İlk altı oyuncu birinci odaya, yedinci oyuncu
aynalı odanın lavabolara en yakın kabinine gider. On iki kişiden sonra kabin paylaşılır.
Ölümden sonra kabin bilgisi korunur.

## Yerleşim
Havuzun her kısa kenarında iki simetrik oda bulunur. Her odada üçer kabin karşılıklı dizilir.
Kabinlerin içi 3×2 bloktur, kabin duvarları 3 blok yüksektir ve üstleri açıktır. Aradaki 3 blok genişliğindeki
koridorun ucunda tek sütun, 2 blok yüksekliğinde pencere vardır (Kerem, 2026-12-17). İki aynalı oda arasındaki orta duvarda, havuz kapılarının yanında 3 genişlik × 3 yükseklik kapısız bir açıklık vardır (Kerem, 2026-12-17). Ara duvarın öbür yanında dört lavabo ve karşılarında köşeden bir blok içeride havuz kapısı bulunur.

Havuz 40×80 blok, derinlik 48 blok. Taban çizgileri arasında üç blok vardır. Giderler tabanda ve yan duvarlardadır.
Suyun etrafında bir blok taşma ızgarası ve beş blok fayans bulunur. Salon beş, soyunma odaları dört, kabinler üç blok yüksekliğinde (Kerem, 2026-12-17; `PoolLayout.HALL_H/ROOM_H/CABIN_H`).
Beyaz tavanlarda floresanlar arasında iki blok boşluk bırakılır.

## Aynalar
Kerem (2026-12-18): aynalar gerçekten yansıtır, 4 geniş × 2 yüksek (lavaboların üstü). Ayna, arka duvarın oda tarafındaki
yüzünde ince bir camdır (`MirrorBlock`, hafif soğuk ton + ince çerçeve). Arkasında dünya üreticisi odayı o düzleme göre
ayna görüntüsü olarak kurar (`PoolLayout`: satır v ≥ 10, v ↔ 19 − v; kapalı, girilemez). Aynanın çevresindeki duvar sadece
oda tarafında fayans yüzü olan bloklardır (`pool_tile_skin`), lavabonun arkasında da aynalı lavabo (`pool_sink[backed=true]`);
böylece cam her açıdan ayna-odayı gösterir. Oyuncuların yansıması istemcide çizilir (`client/Mirrors` + `ReflectionEntity`
+ `ReflectionRenderer`: oyuncunun kendi modeli, sağ-sol çevrilmiş, elindekiler ve zırhıyla). Ayna-odadaki kapılar gerçek
kapılarla birlikte açılıp kapanır (`Pools.mirrorDoors`); korku lambaları ve lekeleri ayna-odada da aynı anda değişir.
Not: eski dünyalarda önceden oluşmuş havuz chunk'larında ayna-oda yoktur (yeni dünya gerekir).

## Ortak çıkış
Karşı uçtaki 12 kabinden biri dünya tohumuna göre seçilir. Kabine ilk oyuncu girdiğinde herkes su sesi duyar.
Ses, kabindeki oyuncuların yaşayan ve izleyici olmayan Backrooms oyuncularına oranına göre yükselir.
Boşalınca kesilir. Herkes girince kapı kapanır, ses iki saniye en yüksek seviyede kalır ve
grup [Level 7](level7.md) içindeki aynı kabine geçer.

## Test
Tek oyuncuda /backrooms level6 enter ve /backrooms level6 exit ile kapının önüne git. İçeri gir ve geçişi kontrol et.
Çok oyuncuda aynı kapıyı tekrar kullanarak kabin atamasını dene. Bir oyuncu dışarıda beklerken
sesin artıp azaldığını, son kişi girince kapının kapandığını ve grubun birlikte geçtiğini doğrula.

## Korkular (0.14.0)
Ayrıntı: [varliklar.md](../varliklar.md#korkular-ve-kovalamacalar-0140).
