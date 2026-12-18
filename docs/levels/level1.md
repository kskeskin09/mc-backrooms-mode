# Level 1 — Terk edilmiş otopark

**Kod:** `world/Level1Layout`, `Level1ChunkGenerator`; `event/MotionLightDriver`, `Stairwell`; istemci `DripAmbience`.
**Boyut:** `backrooms:level1` (min_y -16).

## Görünüş (Kerem)
- 5 blok yüksek; koyu gri zemin; duvar/sütun alt sırası sarı, üstü kırık beyaz/gri; saf beyaz çizgiler.
- Kesit 21 blok: duvar 1, park 6, yol 7 (kesikli orta çizgi, lambalar ortada), park 6, duvar 1.
- Bir sıra boyunca sütunlar arası **her zaman** 1+3+1+3+1+3+1+3+1 (1 geniş sütun, 3'lük 4 park yeri). Sütun atlanmaz.
  Sıralar sırt sırta birleşebilir, sıra boyunca birleşemez.
- Ortalama her 4 park bloğunda bir kavşak/dönüş, asla 2'den az (sıralar + K-G kavşak sokakları, segment başına 2..6 blok).
  Köşe/kavşak lambaları tam ortada.

## Işık ve ses
- **Hareket sensörlü lambalar:** 12 blok menzil (görüş hattı), son görülmeden 5 sn sonra söner. Açılma/kapanma sesi ağır,
  yüksek, derin bir "klonk", 24 bloktan duyulur. **Uğultu yok.** Gücü Level 0 gibi; yol kenarları aydınlık, karşı duvar görünür
  ama uzak görüş yok (lambaların yanında gizli ışık blokları, ambient 0.14).
- **Damla:** gerçekçi su birikintisine damla, ~1/sn, uzaklarda, her seferinde farklı yönden.
- Akıl sağlığı düşmez.

## Varış odası (Kerem, 2026-12-18; 0.14.3)
- Level 0'dan gelenler, ayrıldıkları beyaz odanın aynısı olan 3x3 beyaz bir odada uyanır (`Level1Arrival`,
  `Level1Layout.arrivalDoor`). Oda, bölge (0, 0)'ın katı beton çekirdeğinde gizlidir; koyu meşe kapı (`ExitDoorBlock`) bir park
  sırasının arka duvarındadır.
- Kapı serbestçe açılır ve açık kalır. Level 1'deki herkes odadan çıkınca kapı kendiliğinden sessizce kapanır ve sonsuza dek kilitlenir.
- Kilitlendikten sonra Level 1 doğma noktası kapının önüdür; geç gelenler de orada uyanır. 0.14.3'ten önce yaratılmış
  dünyalarda oda yoktur, eski varış (park duvarı boyunca) kullanılır.

## Çıkış
- 2 bölgede bir kapı (bölge = 172x168), varışın etrafındaki 336x336 karede (±168) yok. Tahmini medyan ~17 dk (10–31).
- Kapı oynanabilir tarafta; arkası katı beton bir "çekirdek" hücrede gizli.
- Merdiven odası: Level 1 duvarları, ışıklar hep açık ve daha parlak, **sessiz** (damla/klonk yok). 4 geniş: 3 uzun sahanlık,
  sağda 2 geniş 5 basamak **yukarı**, üstte 3x4 alan (zemin y6, tavan y12), solda kapı. Kodda üst kısımlar hâlâ
  `ST_BOTTOM`/`bottomDoor` diye geçiyor.
- Son oyuncu geçince garaj kapısı sessizce kapanıp kilitlenir, sonra üst kapı açılır → Level 2 (`Level2.arrive`).

## Korkular (0.14.0)
Ayrıntı: [varliklar.md](../varliklar.md#korkular-ve-kovalamacalar-0140).
- Işıklar (0.14.11, Kerem 2026-12-18): aydınlatılan alan ~%70'e küçüldü: lamba 13, yardımcı ışık 10 (önceden 15 ve 14).
- Işıklar (0.14.0): yardımcı ışık 14, açma/kapama sesleri daha yüksek (duvar kenarları karanlıktı). Araba yok; Bekçi'den sütun arkasına saklanılır.
