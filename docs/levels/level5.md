# Level 5 — Granit metro tünelleri

**Kod:** `world/Level5Layout`, `Level5ChunkGenerator`; `event/Level5`; istemci `GhostTrainClient`, `DistantTrains`, `RailAmbience`;
`tools/make_level5_*.py`. **Yaratık yok** (Kerem).
**Boyut:** `backrooms:level5`.

## Tüneller
- Titreşimli grid, hücre 250 (±40; Kerem 2026-12-14, önce 400), açık kenar 0.75 (~%24 iki yollu, %43 üç, %33 dört yollu kavşak).
  Tünellerin %30'u 6–14 blok hafifçe kavislenir (sin²).
- Kesit: çakıl 1 | ray 7 (Level 4 deseni) | çakıl 1, duvarlar ±5 (normalde 9 geniş). Kemer ters granit merdivenlerle.
  Yükseklik ortadan kenara 8/8/8/7/6.
- Kapı yerlerinde çıkıntı tarafı ~4 blok öncesinden 2 genişler (WIDEN); çıkıntı granit, demir parmaklık korkuluk, iki ucunda basamak.
- **Lambalar:** kafesli bulkhead lamba (`MetroLampBlock`, Kerem'in fotoğrafı: oval siyah taban, nervürlü cam, siyah kafes),
  iki duvarda her 10 blokta zikzak, yürünen raylardan (y3) sayınca 4. blokta (y7; Kerem 2026-12-17, önce y6'daydı ve 3. blok gibi görünüyordu). Giriş kapısının üstündeki lamba da y7. Loş kırmızımsı: boyut ışık tonu `minecraft:visual/block_light_tint`
  (#ff4a30; el feneri ışığını da tonlar). Işık raylara kadar ulaşır (13 + ray üstünde hafif dolgu).
- Kirli beyaz sis (#8a857b, 1..30).

## Varış
Level 4'ün kırmızı yangın kapısından bir çıkıntıya; o kapı arkada kapalı kalır.

## Akıl sağlığı
Level 5'te geçirilen her 3 dakikanın sonunda 1 puan (yarım beyin) eksilir. Süre oyuncu başına kaydedilir.
Ölü veya izleyici olarak geçirilen süre sayılmaz.

## Sesler
- Uzak tren sesleri (`DistantTrains`): ilki 20–40 sn sonra, sonra her 40 sn–2 dk, her seferinde başka yönden.
- Sürekli, kısık, yönsüz ray/takırtı arka planı (`RailAmbience`, `rail_ambience.ogg`, 40 sn kesintisiz döngü).

## Hayalet tren
Hayalet tren: ilki 1–2 dk sonra, sonra her 4–6 dk (değişmedi). Bkz. [../varliklar.md](../varliklar.md). Test: `/backrooms level5 scare ghost_train`.

## Çıkış
- Tüm tünellerin 10'da 1'inde (Kerem; kavisli tünellerde kapı olmadığı için düz tünellerin 1/7'si) yükseltilmiş çıkıntıda yeşil EXIT ışıklı STAFF kapısı; varışın 500x500 karesinde
  yok.
- Girişin ardındaki koridorun iç ölçüleri 3 blok genişlik, 15 blok uzunluk ve 4 blok yükseklik. Zemin, duvarlar ve tavan cilalı granit.
- Toplam 6 STAFF kapısı var. Girişin tam karşısında ortalanmış bir kapı ve iki yan duvarın 4. ve 12. sıralarında karşılıklı ikişer kapı bulunur. Her yan duvarın dizilimi 3 boş, 1 kapı, 7 boş, 1 kapı, 3 boş.
- Tek aydınlatma, 8. sırada karşılıklı iki kırmızı metro lambası. Zeminin üstündeki ilk blok 1 sayılır, lambalar 3. blokta (y6).
- Herkes içeri girdiğinde giriş kapanıp kilitlenir. Beş iç kapı da açılabilir. Her biri [Level 6](level6.md) girişindeki bir kabine götürür.
- Test için Level 5'te `/backrooms level5 exit` kullan. Yeni düzen yeni üretilen chunk'larda geçerlidir.

## Korkular (0.14.0)
Ayrıntı: [varliklar.md](../varliklar.md#korkular-ve-kovalamacalar-0140).
