# Level 3 — Savaş zamanı sığınağı

**Kod:** `world/Level3Layout`, `Level3ChunkGenerator`; `event/Level3`; `entity/WeeperEntity`; istemci `Level3Client`,
`Level3SirenSound`, `CaughtOverlay`, `WeeperVoice`, `FogRendererMixin`.
**Boyut:** `backrooms:level3` (min_y 0, yükseklik 16).

## Tüneller
- 5 geniş, 5 yüksek. Duvar: alt (y2–3) koyu yeşil, üst (y4–6) kirli beyaz; gri beton zemin.
- Tavanda her 4 blokta bir 3 tüplü armatür (ortadaki ışık verir, yanlar sadece parlar).
- Kavşak/dönüş ~her 92 blokta (68–116; Kerem 2026-12-18 "90 küsür"). Aralık ve titreşim 4'ün katı, böylece armatürler kavşaklardan geçerken de eşit aralıklı kalır (titreşimli grid, kenar açık olma şansı %65, her düğümde ≥2 tünel), bazen 4 yollu.
- Hedef oyun süresi 15–20 dk.

## Elektrik kesintisi (Kerem'in son hâli)
- Işıklar ~60 sn açık (30–100). Sonra ışıklar **önce** "pat" diye söner (titreme yok), **0.5 sn sonra** hava saldırısı sireni başlar.
- Siren karanlık boyunca her yerde eşit yükseklikte (konumsuz) çalar; elektrik gelince kısa bir fade ile durur.
- Karanlık ~25 sn (20–40).
- Işıklar açıkken: uğultu, akıl sağlığı düşmez. Karanlıkta: 5 blok görüş (sis), kendi fenerin açıksa 22; akıl sağlığı dakikada **%5** düşer.

## Varış
Güney tarafta yan yana, "IT CAN'T MOVE IN THE LIGHT" yazan kuzey duvarına bakarak. Batılarında STAY TOGETHER tabelalı varil, oyuncu başına 2 pil.

## Duvar yazıları
~üç tünelde bir (kısa tünellerle aynı yoğunluk), üst duvarda damlayan kırmızı boya: OUTSIDE IS SAFER THAN INSIDE / IT KILLED EVERYBODY / RUN AWAY /
IT'S COMING FOR YOU / I'D RATHER DIE BY THE BOMBS ("bombalarla ölmeyi tercih ederdim") / IT KILLED MY FAMILY.
Çıkışlara yakın yoğunlaşır (kapıda 3 kat, 120 blokta normal; tünel başına en fazla 6 yer).
Dokular `tools/make_level3_writing.py` (TEXTS, `Level3Layout.TEXTS` ile aynı olmalı).

## Ağlayan
Ayrıntı ve **yakalama kuralı (v0.12.1)**: [../varliklar.md](../varliklar.md).
Özet: ışıkta donar, karanlıkta 6 b/sn; yakalanınca ışıklar yanar, siren Ağlayan yiyene kadar sürer, sonra durur ve Ağlayan donar; kurtarma yok; kurban ~1,2 sn'lik toz/kırmızı/titreme sahnesinden sonra gerçekten ölür.

## Çıkış
- Tünellerin %2,5'inde (150 blokluk tünellerde %4'tü; kapılar arası mesafe aynı kalsın diye ölçeklendi) duvarda rastgele bir yerde yangın kapısı, varışın 800x800 karesinde yok.
- Üstünde parlak yeşil EXIT ışığı (`BUNKER_EXIT_LIGHT`, yumuşak ışık 6, yüzü parlar); karanlıkta 10 bloktan görünür
  (görüş hattındaysa istemci sisi ona doğru açar).
- Arkasında düz 3 geniş koridor (derinlik 12), sığınak duvarları, tavanın tamamı beyaz ışık. İçeride dış sesler/siren/uğultu/sis kesik;
  siren burada **kesik kalır**. Ağlayan giremez.
- x/n, kapı kilitlenir, ikinci kapı gri **STAFF** kapısı ("STAFF" plakalı, krem kulplu; `tools/make_staff_door.py`) → Level 4.

## Korkular (0.14.0)
Ayrıntı: [varliklar.md](../varliklar.md#korkular-ve-kovalamacalar-0140).
