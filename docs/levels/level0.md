# Level 0 — Sarı odalar

**Kod:** `world/Level0Layout`, `Level0ChunkGenerator`, `MeetingPoint`, `WhiteRoom`; `event/FlickerDriver`, `LevelTransition`; `tools/make_exit_marks.py`.
**Boyut:** `backrooms:level0` (min_y 0).

## Görünüş
Sarı duvar kâğıdı, nemli halı, asma tavan, uğuldayan floresanlar. **Sis yok** (orijinaline sadık). Her şey kırılamaz.
Dikey: y0–1 halı, y2–5 hava/duvar (kapı aralıkları y2–4), y6 tavan/lamba, y7 tavan arkası.

## Düzen (`Level0Layout`)
- Sonsuz; **bölge** = 8x8 **hücre**, hücre 8 blok (7 zemin + 1 ortak duvar) → bölge 64x64 = 4x4 chunk. Her bölge
  (tohum, bölge x, z)'den bağımsız üretilir.
- Bölge tipi: **MAZE** (dar koridorlar, çıkmazlar), **ROOMS** (kapılarla bağlı oda kümeleri), **HALL** (sütunlu dev salonlar).
- Kruskal yayılan ağaç → her hücre erişilebilir; "braiding" ile döngüler; her bölge batı ve kuzey sınırında en az 2 geçit açar
  → tüm seviye tek, döngülü bir graf. Çıkmazlar var ama hep birden fazla yol var.
- Her hücrede 4 tavan lambası (4 blok arayla), birkaçı bozuk/karanlık.

## Kurallar (Kerem)
- Akıl sağlığı düşmez. Uğultu sabit.
- **Titreme:** sabit titreyen lamba yok. Oyuncu (veya grup) başına dakikada ~3 kez en yakın ~30 lambadan biri bir kez titrer
  (~%60'ı görüş alanındaki lambalardan). Her açılma/kapanma tek ses, senkron.
- **Çıkışın önündeki lambalar (Kerem, 2026-12-18):** çıkışın baktığı taraftaki en yakın 5 lamba, yakında (40 blok)
  biri varken sürekli titrer: en yakını 2–3 sn'de bir, sonraki ikisi 4–5 sn'de bir, kalan ikisi 9–10 sn'de bir
  (`Level0Layout.exitLamps`, `FlickerDriver`). Eşit uzaklıktakilerde çıkışın önündeki hücre önce gelir. Uğultu değişmez.
- **Varış:** çöküşten sonra herkes buluşma odasına ~4–5 oda uzaklıkta uyanır; STAY TOGETHER okları vardaki varile götürür
  (oyuncu başına bir hazmat takımı). Bkz. [../sistemler.md](../sistemler.md).
- **Çıkış (Kerem, 2026-12-18, 0.15.5):** kapı yok. Mühürlü hücrenin duvarında kapı boyutunda (1x2) bir duvar kâğıdı
  parçası (`EXIT_WALL`): aynı duvar bloğu gibi görünür ama içinden geçilir, içinde boğulmazsın. Etrafında kırmızı sprey
  bir çember (üstteki 3x3 blok, altta zemin olduğu için kapanmaz) ve iki yanda 3'er blok + üst sıra boyunca ona dönük
  kırmızı oklar (`EXIT_MARK`). Oyuncunun kutusu bloğa girdiği an Level 1'e ışınlanır (oyunun "arazi yükleniyor"
  ekranı; beyaz oda, sayaç ve beyazlaşma yok). ~her 3 bölgede 1, varış bölgesinin 3x3 çevresinde yok.
  Arkadaki eski beyaz oda yerinde duruyor ama işlevsiz (Kerem: kalsın).
  Kerem'in hedefi: 10–15 dk keşifte bir kapı. Geçiş: [../cikislar-ve-gecisler.md](../cikislar-ve-gecisler.md).

## Korkular (0.14.0)
Ayrıntı: [varliklar.md](../varliklar.md#korkular-ve-kovalamacalar-0140).
