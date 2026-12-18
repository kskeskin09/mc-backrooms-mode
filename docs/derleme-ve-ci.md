# Derleme ve CI

## Sürümler
| Şey | Değer |
|---|---|
| Minecraft | 26.3 (Mojang isimleri, obfuscation yok) |
| Fabric Loader | 0.20.1 |
| Fabric Loom | 1.19-SNAPSHOT |
| Fabric API | 0.169.0+26.3 |
| Java | 25 |
| Mod sürümü | `gradle.properties` → `version` (0.14.10) |

`fabric.mod.json` `"minecraft": "~26.3"` der. 26.2/26.4 gibi diğer sürümler ayrı build ister.

## Yerelde
```bash
./gradlew build          # build/libs/backrooms-<version>.jar
./gradlew checkModels    # entity modellerini pişirir (eksik parça = siyah ekran)
./gradlew runClient      # geliştirme istemcisi
./gradlew runServer
```
Kaynak kümeleri: `main` (ortak/sunucu), `client` (sadece istemci), `modelcheck` (CI'daki model kontrolü).

## Bulut sandbox uyarısı
Claude Code web gibi bulut ortamları genelde `maven.fabricmc.net` ve Mojang'a ulaşamaz, yani **orada derleme yapılamaz**.
Değişikliği push et, sonucu GitHub Actions'tan oku (`gh api repos/kskeskin09/mc-backrooms-mode/actions/runs`).

## GitHub Actions (`.github/workflows/build.yml`)
Her push'ta (tüm dallar), PR'da, `v*` tag'lerinde ve yayınlanan release'lerde:
1. Gradle wrapper doğrulama, Java 25 (Microsoft), `./gradlew build` (başarısızsa 60 sn bekleyip bir kez daha).
2. `./gradlew checkModels`.
3. `build/libs/` → **`backrooms-mod-jar`** artifact'ı (Kerem buradan indirir).
4. **Sunucu duman testi:** `runServer` başlatılır, konsola komutlar yazılır (forceload + `/backrooms debug ...`).
   Loglarda şu satırların hepsi aranır; biri eksikse iş başarısız:
   `SMOKE_*`, `items=12` (debug meeting 3), `L0_ROOM_OK`, `L1_SPAWN/FLOOR/LAMPS/STAIRWELL_OK`,
   `L2_SPAWN/WRAP/BE/EXIT/STAIRS/LOCKS/STEPS/BARREL/FLASHLIGHT_OK`,
   `L3_SPAWN/TUNNEL/LAMPS/POWER/BARREL/WRITING/WEEPER/EXIT_FAR/EXITROOM_OK`,
   `L4_SPAWN/TRACKS/HALL/EXITROOM_OK`, `L5_SPAWN/TUNNEL/LAMPS/EXIT_FAR/EXITROOM_OK`, `L6_POOL_OK`, `L7_POOL_OK`.
5. Tag `v*` ise jar release'e eklenir.

Yeni level eklerken: `LevelN.report()` / `exitReport()` yaz, `BackroomsCommands`'a debug komutlarını ekle, workflow'a
forceload + komut + `grep -q LN_..._OK` satırlarını ekle.

## Sürüm yayınlama
`gradle.properties` içindeki `version`'ı artır, commit mesajının sonuna sürümü yaz (ör. "...; 0.11.2"), `main`'e push et.
