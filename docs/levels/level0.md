# Level 0 — Sarı odalar

**Kod:** `world/Level0Layout`, `Level0ChunkGenerator`, `MeetingPoint`, `WhiteRoom`; `event/FlickerDriver`, `LevelTransition`.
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
- Sadece çıkış kapısının önündeki lamba "sinirli": yakında biri varken dakikada ~7 titreme. Uğultu kapı yanında değişmez.
- **Varış:** çöküşten sonra herkes buluşma odasına ~4–5 oda uzaklıkta uyanır; STAY TOGETHER okları vardaki varile götürür
  (oyuncu başına bir hazmat takımı). Bkz. [../sistemler.md](../sistemler.md).
- **Çıkış:** koyu meşe görünümlü çıkış kapısı (`ExitDoorBlock`), ~her 3 bölgede 1, varış bölgesinin 3x3 çevresinde yok.
  Beyaz odaya açılır (oda mühürlü bir labirent hücresinde gizli, dışarıdan duvar gibi görünür — `WhiteRoomShellBlock`).
  Kerem'in hedefi: 10–15 dk keşifte bir kapı. Geçiş: [../cikislar-ve-gecisler.md](../cikislar-ve-gecisler.md).

## Korkular (0.14.0)
Ayrıntı: [varliklar.md](../varliklar.md#korkular-ve-kovalamacalar-0140).
