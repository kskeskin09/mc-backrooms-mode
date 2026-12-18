# Kod yapısı

Kök paket: `com.kskeskin.backrooms`. Mod kimliği: `backrooms` (`BackroomsMod.id("...")`).
`src/main/java` = ortak + sunucu, `src/client/java` = sadece istemci, `src/modelcheck` = CI model kontrolü.

## Giriş noktaları
| Sınıf | Ne yapar |
|---|---|
| `BackroomsMod` | Ana init: bloklar, eşyalar, sesler, attachment'lar, entity'ler, el feneri, havuzlarla birlikte 7 chunk generator (`backrooms:level0..5`, `backrooms:pool`), tüm ağ paketleri, `RealityCollapse`, `BackroomsCommands`, `LevelTransition`. |
| `client/BackroomsClient` | İstemci init: paket alıcıları, overlay'ler, sesler, HUD, renderer'lar. |

## Kayıtlar (`com.kskeskin.backrooms`)
- `ModBlocks` — tüm level blokları (hepsi kırılamaz, piston itemez).
- `ModItems` — hazmat takımı (kask=gaz maskesi, ceket, pantolon, bot; kırılamaz).
- `ModSounds`, `ModEntities` (Ağlayan), `ModAttachments` (oyuncu/level verileri, aşağıda).
- `flashlight/` — `Flashlight` (sunucu mantığı), `FlashlightItem`, pil, `FlashlightLightBlock` (eski görünmez ışık bloğu, yedek yol).

### Önemli attachment'lar (`ModAttachments`)
`COLLAPSE_COUNTDOWN`, `COLLAPSE_DONE`, `MEETING_BARREL`, `CHOSEN_EXIT` (levelin seçilmiş çıkışı), `LOCKED_STAIRWELLS`,
`SANITY` (0–20), `CURRENT_LEVEL`, `LEVEL0_SPAWN`..`LEVEL5_SPAWN` (+ `_YAW`), `LEVEL2_BARREL`, `LEVEL3_BARREL`,
`GOT_SUIT` (oyuncu başına bir takım), `BOUND_TO_BACKROOMS`, `SIREN_SILENCED` (artık kullanılmıyor).

## Olaylar ve level mantığı (`event/`)
| Sınıf | Ne yapar |
|---|---|
| `RealityCollapse` | Yeni dünyada 2–5 dk sonra çöküş: sarsıntı, bloklar kaybolur, noclip, boşluğa düşüş. |
| `Backrooms` | Boyut anahtarları `LEVEL_0..5`, `sendToLevelN`, `claimExit`/`isExitAllowed`, bind/unbind, eşya temizleme, doğma noktası, `release`. |
| `BackroomsCommands` | `/backrooms ...` komutları (bkz. [komutlar.md](komutlar.md)). |
| `ExitTeleport` | `/backrooms level<N> exit` için mevcut levelin düzeninden en yakın ilk kapıyı bulur ve önündeki alanı kontrol eder. |
| `LevelTransition` | Level 0 → 1: içinden geçilen çıkış duvarına girince doğrudan Level 1 (`Level1Arrival`). |
| `Stairwell` | Level 1 → 2: merdiven odası. |
| `Level2`..`Level5` | Her levelin sunucu mantığı (varış, varil, siren, elektrik kesintisi, çıkış odası, hayalet tren ...). Her birinin `report()`/`exitReport()` metodları CI için. |
| `FlickerDriver` | Level 0 lamba titremeleri. |
| `MotionLightDriver` | Level 1 hareket sensörlü lambalar. |
| `Notices` | Hotbar üstü notlar (sunucu tarafı). |
| `LevelDebug` | `/backrooms debug check 0` (Level 0/1) kontrolleri. |
| `SilentCommands` | Vanilla komutlarını sessizce çalıştırır. |

## Havuzlar
Level 6 ve 8 aynı PoolLayout ve PoolChunkGenerator sınıflarını kullanır. Boyut JSON'undaki red bayrağı görünümü seçer.
Pools sınıfı kabin atamasını (POOL_SLOT), ortak geçişi ve ses seviyesini (POOL_FLOW) yönetir.
İstemcide PoolFlow ses döngüsünü oynatır. tools/make_pool_assets.py doku, model ve sesi üretir.

## Dünya üretimi (`world/`)
Her level için iki sınıf: **`LevelNLayout`** (Minecraft'tan bağımsız, tohumdan deterministik saf düzen) ve
**`LevelNChunkGenerator`** (düzeni bloklara çevirir). Level 2'de düzen yerine `CitySchematic` + `Level2City` var.
- `LayoutHolder` — çalışan sunucunun düzenlerini tutar (tohuma bağlı).
- `MeetingPoint` — Level 0 varış noktaları + STAY TOGETHER varili.
- `WhiteRoom` — Level 0 çıkış duvarının arkasındaki eski beyaz oda (0.15.5'ten beri işlevsiz, Kerem yine de kalsın dedi).
- Boyut JSON'ları: `src/main/resources/data/backrooms/{dimension,dimension_type,worldgen/biome}/levelN.json`
  (sis, ışık tonu `minecraft:visual/block_light_tint`, min_y, yükseklik burada).

## Bloklar (`block/`)
`ExitDoorBlock` (eski L0 kapısı, artık konmuyor), `ExitMarkBlock` (L0 çıkışının kırmızı okları/çemberi; `EXIT_WALL` içinden geçilen duvar), `FireDoorBlock` (L1–L4 çıkışları, kilit mantığı), `FlickeringLightBlock`, `MotionLightBlock`,
`BunkerLightBlock`, `BunkerWritingBlock`, `MetroLampBlock`, `StationClockBlock`, `StationSignBlock`, `WallDecalBlock`
(STAY TOGETHER okları), `WallDecalLikeBlock`, `WhiteRoomShellBlock` (içi beyaz, dışı normal duvar), `MirrorBlock` (havuz aynası:
sadece cam yüz), `WallFaceBlock` (`pool_tile_skin`: sadece oda tarafında duvar yüzü), `PoolSinkBlock` (`backed`: aynalı lavabo).

## Entity
`entity/WeeperEntity` (sunucu) + `client/render/WeeperModel`, `WeeperRenderer`. Bkz. [varliklar.md](varliklar.md).

## Ağ paketleri (`net/`, hepsi sunucu → istemci)
`GlitchPayload`, `BlackoutPayload`, `WakeUpPayload`, `TransitionPayload`, `NoticePayload`, `SirenPayload` (L2),
`StairwellPayload` (L1), `CaughtPayload` (L3), `Level3LightsPayload`, `FlashlightStatePayload`, `GhostTrainPayload` (L5).

## Mixin'ler
Sunucu (`backrooms.mixins.json`): `BlockDropsMixin` (hiçbir şey düşmez), `FallingBlockMixin` ve `PistonBaseBlockMixin`
(L2 şehri değişmez), `ServerLevelMixin` (L2'de rastgele tick yok).
İstemci (`backrooms.client.mixins.json`): `LightCoordsUtilMixin` + `EntityRendererLightMixin` (el feneri ışığı, Sodium uyumlu),
`LevelRendererFrameMixin`, `FogRendererMixin` (L3 karanlık), `CameraHeadMixin` (kafa hareketi), `GameRendererBlurMixin`
(hareket bulanıklığı), `AvatarRendererMixin` (hazmat kolları), `LocalPlayerMixin` (stamina), `HudAccessor`.
**Yeni mixin eklerken json'a kaydetmeyi unutma** (0.11.1'de unutulmuştu).

## İstemci (`client/`)
Overlay'ler: `GlitchEffect`, `WakeUpOverlay`, `CaughtOverlay`, `SanityHud`, `SanityEffects`, `Stamina`, `NoticeQueue`.
Sesler: `HumSoundInstance`, `SirenSoundInstance` (L2), `Level3SirenSound`, `WeeperVoice`, `DripAmbience` (L1),
`StationAnnouncements` (L4), `DistantTrains`, `GhostTrainClient` (L5). Diğer: `FlashlightLight`, `HeadMotion`, `Level3Client`.

Gerçek aynalar (L6/L7): `entity/ReflectionEntity` (sadece istemci) + `client/Mirrors` (her oyuncuya bir yansıma) +
`client/render/ReflectionRenderer` (oyuncunun AvatarRenderState'ini ayna düzlemine taşır) + mixin'ler `AvatarRenderStateMixin`,
`AvatarRendererMirrorMixin` (yansımayı modelin kendi uzayında sağ-sol çevirir).

## Kaynaklar ve araçlar
- `assets/backrooms/` — blockstate, model, doku, `sounds.json`, `lang/en_us.json` + `tr_tr.json`, `post_effect/motion_blur_*`.
- `backrooms/level2/city.schem` + `exits.txt` (`tools/make_level2_exits.py` ile; .schem değişirse yeniden çalıştır).
- `tools/*.py` — doku ve ses üreticileri: `make_textures.py`, `make_hum.py`, `make_flicker.py`, `make_siren.py`,
  `make_level1..5_*.py`, `make_level3_writing.py` (metinler `Level3Layout.TEXTS` ile aynı kalmalı; yazı korkusunun harf harf karelerini ve `world/Level3WritingFrames.java`'yı da üretir), `make_mirror_assets.py` (havuz aynası camı, duvar yüzü, aynalı lavabo, önlüklü figür), `make_weeper.py`,
  `make_staff_door.py`, `make_suit_textures.py`, `make_flashlight_textures.py`, `make_player_sounds.py`, `make_tinnitus.py`.

## Yeni level eklemek (kontrol listesi)
1. `world/LevelNLayout.java` (saf) + `LevelNChunkGenerator.java`; `BackroomsMod`'da generator kaydı.
2. `data/backrooms/dimension/levelN.json`, `dimension_type/levelN.json`, `worldgen/biome/levelN.json`.
3. `Backrooms.LEVEL_N`, `isInLevelN`, `sendToLevelN`; `ModAttachments.LEVELN_SPAWN(_YAW)`.
4. `event/LevelN.java`: varış, varil, çıkış odası (x/n, kilit, ikinci kapı), `report()`/`exitReport()`.
5. Önceki levelin ikinci çıkış kapısını ("Level N yakında") `LevelN.arrive`'a bağla.
6. `BackroomsCommands`: `goTo`, `dimension`, `scares`, `LEVEL_HALLUCINATIONS` ve init'teki level döngüsüne + `debug check/exitroom/exitpos` dallarına yeni leveli ekle; workflow duman testi.
7. Doku/ses için `tools/make_levelN_*.py`; `lang` dosyaları; bu dokümanlar.
