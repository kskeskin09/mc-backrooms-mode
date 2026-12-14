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
  iki duvarda her 10 blokta zikzak, zeminden 4. blokta (y6; Kerem 2026-12-14). Loş kırmızımsı: boyut ışık tonu `minecraft:visual/block_light_tint`
  (#ff4a30; el feneri ışığını da tonlar). Işık raylara kadar ulaşır (13 + ray üstünde hafif dolgu).
- Kirli beyaz sis (#8a857b, 1..30).

## Varış
Level 4'ün kırmızı yangın kapısından bir çıkıntıya; o kapı arkada kapalı kalır.

## Sesler
- Uzak tren sesleri (`DistantTrains`): ilki 20–40 sn sonra, sonra her 40 sn–2 dk, her seferinde başka yönden.
- Sürekli, kısık, yönsüz ray/takırtı arka planı (`RailAmbience`, `rail_ambience.ogg`, 40 sn kesintisiz döngü).

## Hayalet tren
Hayalet tren: ilki 1–2 dk sonra, sonra her 4–6 dk (değişmedi). Bkz. [../varliklar.md](../varliklar.md). Test: `/backrooms debug train`.

## Çıkış
- Düz tünellerin ~%5,5'inde yükseltilmiş çıkıntıda yeşil EXIT ışıklı STAFF kapısı; varışın 500x500 karesinde
  yok. Oran, tüneller kısalınca eski 400'lük düzenle aynı bulma süresini verecek şekilde simülasyonla ayarlandı (Kerem'in hedefi 20–25 dk).
- Arkada beyaz aydınlık koridor, ikinci STAFF kapısı → "Level 6 yakında".
