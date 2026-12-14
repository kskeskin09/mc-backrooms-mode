# Level 5 — Granit metro tünelleri

**Kod:** `world/Level5Layout`, `Level5ChunkGenerator`; `event/Level5`; istemci `GhostTrainClient`, `DistantTrains`;
`tools/make_level5_*.py`. **Yaratık yok** (Kerem).
**Boyut:** `backrooms:level5`.

## Tüneller
- Titreşimli grid, hücre 400 (±40), açık kenar 0.75 (~%24 iki yollu, %43 üç, %33 dört yollu kavşak).
  Tünellerin %30'u 6–14 blok hafifçe kavislenir (sin²).
- Kesit: çakıl 1 | ray 7 (Level 4 deseni) | çakıl 1, duvarlar ±5 (normalde 9 geniş). Kemer ters granit merdivenlerle.
  Yükseklik ortadan kenara 8/8/8/7/6.
- Kapı yerlerinde çıkıntı tarafı ~4 blok öncesinden 2 genişler (WIDEN); çıkıntı granit, demir parmaklık korkuluk, iki ucunda basamak.
- **Lambalar:** kafesli bulkhead lamba (`MetroLampBlock`, Kerem'in fotoğrafı: oval siyah taban, nervürlü cam, siyah kafes),
  iki duvarda her 10 blokta zikzak, zeminden 2. blokta (y4). Loş kırmızımsı: boyut ışık tonu `minecraft:visual/block_light_tint`
  (#ff4a30; el feneri ışığını da tonlar). Işık raylara kadar ulaşır (13 + ray üstünde hafif dolgu).
- Kirli beyaz sis (#8a857b, 1..30).

## Varış
Level 4'ün kırmızı yangın kapısından bir çıkıntıya; o kapı arkada kapalı kalır.

## Hayalet tren
İlki 1–2 dk sonra, sonra her 4–6 dk. Bkz. [../varliklar.md](../varliklar.md). Test: `/backrooms debug train`.

## Çıkış
- Düz tünellerin ~%9'unda (tüm tünellerin ~1/16'sı) yükseltilmiş çıkıntıda yeşil EXIT ışıklı STAFF kapısı; varışın 800x800 karesinde
  (400 blok) yok. Simülasyon: medyan ~19 dk, ortalama ~27 (Kerem'in hedefi 20–25 dk).
- Arkada beyaz aydınlık koridor, ikinci STAFF kapısı → "Level 6 yakında".
