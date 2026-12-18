# Backrooms (Fabric, Minecraft 26.3)

Çok oyunculu odaklı bir Backrooms modu. Oyun normal başlar; 2–5 dakika sonra **gerçeklik çöker** (dünya sallanır, bloklar
tek tek kaybolur, oyuncular zemine gömülüp geri fırlar, sonunda herkes boşluğa düşer) ve herkes **Level 0**'da uyanır.
Oradan her levelin tek bir ortak çıkışını bulup birlikte bir sonrakine geçersiniz. Geri dönüş yok.

> Yapay zekâ asistanları ve geliştiriciler için tam rehber: **[AGENTS.md](AGENTS.md)** ve **[docs/](docs/README.md)**.

## Leveller
| # | Level | Öne çıkanlar | Çıkış |
|---|---|---|---|
| 0 | **Sarı odalar** | Sarı duvar kâğıdı, nemli halı, uğuldayan floresanlar, sonsuz labirent/oda/salon bölgeleri, titreyen lambalar. STAY TOGETHER okları → hazmat takımı varili. | Kırmızı çember + oklarla işaretli, içinden geçilen duvar → doğrudan Level 1 |
| 1 | **Terk edilmiş otopark** | Hareket sensörlü lambalar (derin "klonk"), uzak damlalar, sonsuz park sıraları. | Yangın kapısı → sessiz aydınlık merdiven odası |
| 2 | **Sonsuz karlı şehir** | Her yöne tekrar eden Sovyet şehri, kış sisi, tüm haritada duyulan siren, el feneri + pil. | Bir apartman girişinin arkasında spiral merdiven |
| 3 | **Sığınak** | Elektrik kesintileri + hava saldırısı sireni, duvarlarda kanlı yazılar, **Ağlayan**: ışıkta donar, karanlıkta avlar. | Yeşil EXIT ışıklı yangın kapısı → STAFF kapısı |
| 4 | **Boş tren istasyonu** | Sonsuz peronlar, yağmur, anlaşılmaz anonslar, üst geçitler, 3:33'te durmuş saat. | Bir üst geçidin ucunda yangın kapısı → 30 basamak aşağı |
| 5 | **Metro tünelleri** | Granit tüneller, kırmızımsı kafesli lambalar, kirli sis, **hayalet trenler**. | Ortak koridordaki beş STAFF kapısından Level 6'ye geçilir. |
| 6 | **[Olimpik havuz](docs/levels/level6.md)** | Aynalı soyunma odaları ve 48 blok derinliğinde havuz. | Karşı taraftaki 12 kabinden birinde su sesi başlar. |
| 7 | **[Kırmızı havuz](docs/levels/level7.md)** | Aynı kabin, kırmızı floresanlar, kan lekeleri ve koyu kırmızı su. | Henüz yok. |

## Oynanış
- Her şey kırılamaz, dışarıdan eşya getirilemez. Ölünce eşya kaybolmaz, o levelin başında uyanırsın.
- Herkes aynı çıkışı kullanır ("<isim> bir çıkış buldu"); çıkış odasında **x/n** sayacı herkesi bekler.
- **Akıl sağlığı** barı (açlık yerine), **stamina** barı (XP yerine), kafa hareketi ve hareket bulanıklığı.
- **Korkular ve kovalamacalar:** Bekçi (L1), Ağlayan (L3), tren (L4), koşan (L5), kandaki el (L7); halüsinasyonlar
  akıl sağlığı düştükçe sıklaşır.
- **Ses barı** (sağ üst, 15 kademe): çıkardığın ses; yaratıklar seni bu sesle duyar. Sesler üst üste biner.
- **Yakın sesli sohbet** (V), **Eski TV** ekranı ve diğer ayarlar: Seçenekler → *Backrooms Settings* (Backrooms'tayken).

## Komutlar (op)
Hepsi `/backrooms` altında, Tab ile tamamlanır. `<N>` = level numarası (0–7); her level sadece kendinde olan olayları sunar.

| Komut | Ne yapar |
|---|---|
| `/backrooms collapse` | Gerçeklik çöküşünü hemen başlatır. |
| `/backrooms release` | Normal dünyaya döner, Backrooms bağını siler. |
| `/backrooms sanity <0-100> [oyuncular]` | Akıl sağlığını yüzde olarak ayarlar. |
| `/backrooms level<N> enter` | O levele hemen geçer (level0 = Level 0'da uyan). |
| `/backrooms level<N> exit` | O leveldeysen en yakın çıkışın önüne götürür. |
| `/backrooms level<N> scare <isim>` | Herkesin göreceği olay: `big` (levelin büyük olayı) her levelde; ayrıca level1 `watchman`, level4 `train`, level5 `runner` / `ghost_train`, level6 `cabin_door`, level7 `hand`. |
| `/backrooms level<N> hallucination <isim>` | Tek oyuncunun gördüğü/duyduğu olay. Her levelde: jumpscare, figure, steps_behind, fake_exit_note; ayrıca level0 dark_corridor / corridor_figure / wall_knock, level1 car_alarm, level2 roof_figure / window_face, level3 writing, level4 bench_figure, level5 lamp_glare / rumble, level6 light_row / mirror, level7 stains / bubbles / mirror. |
| `/backrooms debug …` | CI duman testi kontrolleri. |

**Komut durumu:** `scare` ve `hallucination` sadece o level **aktifken** (içinde oynayan biri varken) çalışır. Olay o
leveldeysen sana, değilsen orada oynayan birine olur. Levelde kimse yoksa level sırf komut için oluşturulmaz, komut
`Level N is not active` yazar. Olay o an mümkün değilse (yer yok, oyuncu yanlış yerde; ör. el için kanın kenarında
olmak gerekir) `not possible right now` yazar.

Ayrıntı: [docs/komutlar.md](docs/komutlar.md).

## Önemli kodlar
```
src/main/java/com/kskeskin/backrooms/
  BackroomsMod.java          ana init: kayıtlar, chunk generator'lar, ağ paketleri
  ModBlocks/ModItems/ModSounds/ModEntities/ModAttachments.java
  event/
    RealityCollapse.java     2-5 dk sonra gerçeklik çöküşü
    Backrooms.java           level boyutları, sendToLevelN, ortak çıkış seçimi, bind/release, doğma
    BackroomsCommands.java   /backrooms komutları (collapse, release, sanity, levelN enter/exit/scare/hallucination, debug)
    Scares.java, Noise.java  korku yönetmeni, ses ölçeği (yaratıkların duyması)
    LevelTransition.java     Level 0 -> 1 (içinden geçilen çıkış duvarı)
    Stairwell.java           Level 1 -> 2 merdiven odası
    Level2..Level5.java      her levelin sunucu mantığı (siren, kesinti, çıkış odası, tren ...)
    FlickerDriver.java       Level 0 lamba titremeleri
    MotionLightDriver.java   Level 1 sensörlü lambalar
  world/
    LevelNLayout.java        saf, tohumdan deterministik level düzeni (0,1,3,4,5; havuzlar PoolLayout)
    LevelNChunkGenerator.java düzeni bloklara çevirir
    CitySchematic/Level2City.java  Level 2 şehri (city.schem, sonsuz tekrar)
  entity/                    Ağlayan (L3), Bekçi (L1), tren (L4), koşan (L5), el (L7), hayaletler
  flashlight/                el feneri ve piller
  net/                       sunucu -> istemci paketleri
  mixin/                     hiçbir şey düşmez, Level 2 şehri değişmez
src/client/java/.../client/
  FlashlightLight.java       istemci tarafı dinamik el feneri ışığı (Sodium uyumlu)
  Stamina, SanityHud, SanityEffects, HeadMotion, NoticeQueue, NoiseMeter, OldTv, ClientScares
  voice/                     yakın sesli sohbet
  WakeUpOverlay, GlitchEffect, CaughtOverlay
  Level3Client, GhostTrainClient, StationAnnouncements, DripAmbience, *Sound*
  render/                    yaratık modelleri ve çiziciler
tools/*.py                   doku ve ses üreticileri (hum, siren, dokular, Ağlayan ...)
```
Ayrıntı: [docs/kod-yapisi.md](docs/kod-yapisi.md).

## Derleme
Java 25 gerekir. `./gradlew build` → `build/libs/backrooms-<version>.jar`.
Her push GitHub Actions'ta derlenir, model kontrolü ve adanmış sunucuda duman testi yapılır; jar çalışmanın
**backrooms-mod-jar** artifact'ı olarak eklenir. Ayrıntı: [docs/derleme-ve-ci.md](docs/derleme-ve-ci.md).

Sürüm: Minecraft 26.3 · Fabric Loader 0.20.1 · Fabric API 0.169.0+26.3 · mod 0.15.1.
