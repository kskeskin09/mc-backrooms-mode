# AGENTS.md — Backrooms modu (yapay zekâ asistanları için rehber)

Bu dosya, bu repoda çalışacak her yapay zekâ asistanı (Claude, Codex, Copilot, Cursor ...) ve Kerem için
**başlangıç noktasıdır**. Önce bunu, sonra ilgili `docs/` dosyasını oku.

## Proje bir bakışta
- **Ne:** Minecraft için çok oyunculu odaklı bir Backrooms modu. Oyun normal başlar, 2–5 dk sonra "gerçeklik
  çöküşü" olur, herkes Level 0'da uyanır ve level level ilerler (Level 0–7 var; havuzlar 6 ve 7, Kerem 2026-12-18 eski 7/8 adlarını sıraya soktu).
- **Platform:** Fabric, Minecraft **26.3** (Mojang isimleri, obfuscation yok), Fabric Loader 0.20.1,
  Loom 1.19-SNAPSHOT, Fabric API 0.169.0+26.3, **Java 25**. `fabric.mod.json` → `"minecraft": "~26.3"`.
- **Sürüm:** `gradle.properties` içindeki `version` (şu an 0.14.10). Her yayında artır.
- **Sahibi:** Kerem (GitHub `kskeskin09`). **Kerem Türkçe yazar — ona Türkçe cevap ver.** Kod, yorumlar ve
  commit mesajları İngilizce.

## Altın kurallar (Kerem'in kalıcı kuralları)
1. **Doğrudan `main`'e push et.** PR açma, inceleme bekleme.
2. **Playtest akışı:** Kerem düzeltmeleri tek tek yazar. Hepsini topla; "bitti" diyene kadar build alma. Sonra tek
   build + `main`'e push + Actions çalışmasının linkini ver.
3. **Tüm bloklar kırılamaz** (kırma animasyonu bile yok, yaratıcı modda da). Kerem aksini söylemedikçe.
4. Dışarıdan Backrooms'a eşya taşınamaz (girişte envanter temizlenir). Backrooms içinde **ölünce eşya düşmez**.
5. Backrooms'ta ölüm **gerçek ölüm ekranıyla** olur (Kerem, 2026-12-14). Respawn'da asla normal dünyaya ya da önceki
   levellere dönülmez: o levelin doğma noktasında uyanılır; ölüyken diğerleri leveli geçtiyse yeni levelde onların
   yanında. Eşyalar korunur (Ağlayan'ın kurbanı hariç: sadece hazmat + 1 fener + en dolu pil).
6. Oyunun koyduğu çıkış kapıları açılınca açık kalır; normal kapılar serbestçe açılıp kapanır.
7. Herkes **aynı çıkışı** kullanmak zorunda. Ayrıntı: [docs/cikislar-ve-gecisler.md](docs/cikislar-ve-gecisler.md).
8. Kerem'in tasarımını kendi kafana göre değiştirme. Belirsizse yorumunu yap, **Kerem'e söyle**.
9. Uydurma ses/doku yok: sesler ve dokular `tools/*.py` betikleriyle üretilir (aşağıya bak).

Tam liste: [docs/kurallar-ve-tercihler.md](docs/kurallar-ve-tercihler.md).

## Derleme ve test (önemli!)
- `./gradlew build` → `build/libs/backrooms-<version>.jar`. Java 25 gerekir.
- **Bulut sandbox'ları çoğu zaman `maven.fabricmc.net` / Mojang sunucularına ulaşamaz** → yerelde derleyemezsin.
  Derleme ve test **GitHub Actions** ile yapılır (`.github/workflows/build.yml`): build + `checkModels` + jar
  artifact + adanmış sunucuda duman testi (`/backrooms debug ...` komutlarını konsola yazıp `L0_..L5_, L6_ ve L7_` satırlarını arar).
- Maven Central bazen 429 verir → çalışmayı yeniden başlat.
- Kerem jar'ı Actions çalışmasının artifact'ından indirir (zip → jar). Prism Launcher + Sodium + Iris kullanır.
- Ayrıntı: [docs/derleme-ve-ci.md](docs/derleme-ve-ci.md).

## Dokümanlar
| Dosya | İçerik |
|---|---|
| [docs/README.md](docs/README.md) | Doküman dizini |
| [docs/kurallar-ve-tercihler.md](docs/kurallar-ve-tercihler.md) | Kerem'in kuralları, çalışma şekli |
| [docs/derleme-ve-ci.md](docs/derleme-ve-ci.md) | Build, CI, duman testi, sürüm |
| [docs/kod-yapisi.md](docs/kod-yapisi.md) | Paketler, önemli sınıflar, nasıl yeni level eklenir |
| [docs/komutlar.md](docs/komutlar.md) | Tüm `/backrooms` komutları |
| [docs/cikislar-ve-gecisler.md](docs/cikislar-ve-gecisler.md) | Çıkış/geçiş kuralları (tüm leveller) |
| [docs/sistemler.md](docs/sistemler.md) | Çöküş, uyanma, akıl sağlığı, stamina, el feneri, bildirimler, kafa hareketi |
| [docs/varliklar.md](docs/varliklar.md) | Ağlayan (Weeping), hayalet tren |
| [docs/levels/](docs/levels/) | Her level için tasarım kuralları (0–7) |
| [docs/fikirler.md](docs/fikirler.md) | Onaylanmamış level fikirleri |

## Dikkat: bilinen tuzaklar
- `git checkout -b probe-*` gibi bir dala **commit edilmemiş işle geçme**; iş o dala gider ve dal silinince kaybolur.
  Önce commit/stash. (0.11.1'de bu yüzden değişiklikler kayboldu, 0.11.2'de geri geldi.)
- Entity modelinde eksik parça = siyah ekran. CI'daki `checkModels` bunu yakalar; yeni model eklersen çalıştığından emin ol.
- Level düzenleri (`world/LevelNLayout.java`) Minecraft'tan bağımsız saf Java'dır; dünya tohumuna göre deterministiktir.
  Çok oyunculuda herkes aynı dünyayı görür. Rastgelelik için `Random`'u tohumdan türet.
- Level 2'nin şehir haritası (`city.schem`) Kerem'in indirdiği bir harita ("SIB_O25", IIIAxis). Herkese açık
  paylaşmadan önce lisansı kontrol edilmeli.
