# Level 2 — Sonsuz karlı şehir

**Kod:** `world/CitySchematic`, `Level2City`, `Level2ChunkGenerator`; `event/Level2`; istemci `SirenSoundInstance`;
mixin'ler `FallingBlockMixin`, `PistonBaseBlockMixin`, `ServerLevelMixin`.
**Boyut:** `backrooms:level2` (min_y -16, şehrin altı kaya, yükseklik 80).

## Harita
- Kerem'in indirdiği harita: `sib-o25.schem` ("SIB_O25", IIIAxis, Axiom ile). Sponge v2, 629x59x699, tamamen vanilla,
  karlı Sovyet panel bloklar. Mod içinde: `src/main/resources/backrooms/level2/city.schem`.
- **Her yöne sonsuz tekrar eder** (ışınlanma/yükleme ekranı yok). Dünya x/z = karo * boyut + şematik x/z.
- Binalar kapalı: 22 çift koyu meşe giriş kapısı 1 blokluk bir girişe (vestibül) ve duvara açılır; içler erişilemez.
- Şehir değişmez: rastgele tick yok, düşen blok yok, pistonlar hareket etmez.
- Hafif kış sisi (12..110).
- ⚠️ Herkese açık paylaşmadan önce haritanın lisansı kontrol edilmeli.

## Kapılar
Koyu meşe kapılar serbestçe açılıp kapanır. Diğer tüm kapı/tuzak kapısı/çit kapıları kilitli. Varil ve çıkışın yangın kapıları kullanılabilir.

## Varış
(212,4,394)'ten doğuya doğru yan yana, kuzeye bakarak. Varil (216,4,391): oyuncu başına 1 el feneri + 1 pil; üstünde,
varışa dönük, beyaz parlayan "STAY TOGETHER" tabelası.

## Siren (Kerem)
Herkes Level 2'ye vardıktan 2 sn sonra çıkış merdiveninin tepesinden başlar; tüm haritada duyulur: uzakta çok kısık,
yaklaştıkça yüksek ve doğru yönden. Altyazı "Siren sesi". Merdiven odasının **içinde de** çalar (en yüksek orada), Level 3'e kadar.

## Çıkış
- Dünya başına tohumdan bir koyu meşe giriş seçilir (her karoda aynı yer). Aday listesi `exits.txt` (44 kapı yaprağı,
  `tools/make_level2_exits.py`; .schem değişirse yeniden çalıştır).
- Varışın ±40 (80x80, toroidal) karesinde çıkış yok (`Level2City.NO_EXIT_RADIUS`).
- Varışa en yakın apartmanda da çıkış yok (Kerem, 2026-12-18): en yakın giriş ve aynı cephede ona ≤40 blokla zincirlenen girişler (`Level2City.nearestBuilding`).
- Girişin arka duvarında yangın kapısı → duvarlı/çatılı 2x2 spiral (9 basamak) → girişin altında 3x3 bodrum → alt yangın kapısı → Level 3.
- Çıkışı seçmek ve "bir çıkış buldu" mesajı ilk kapı açılınca olur.

## Korkular (0.14.0)
Ayrıntı: [varliklar.md](../varliklar.md#korkular-ve-kovalamacalar-0140).
