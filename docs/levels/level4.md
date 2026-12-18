# Level 4 — Boş tren istasyonu

**Kod:** `world/Level4Layout` (saf Java, karakter hücreleri), `Level4ChunkGenerator`; `event/Level4`; istemci `StationAnnouncements`.
**Boyut:** `backrooms:level4` (min_y -32). Kerem'in planı proje klasöründe: `level4/level4-plan.png`, anons örneği `level4/anons-ornek.ogg`.

## Genel
- Sonsuz K-G hat; tren/insan/araba yok. Gece, gökyüzü ışığı yok. **Sürekli şiddetli yağmur** (en şiddetlinin %75'i, Kerem: biraz daha aydınlık görünsün), gök gürültüsü yok.
- Açık gri sisli hava (#a7acb3, 28..170, ambient 0.85; raylar görünsün diye 2026-12-14'te ve Kerem'in isteğiyle 2026-12-18'de daha da aydınlatıldı). Yanlar: y21'e kadar istinat duvarları + yeşil tel çit + karanlık sis.
- İstasyonda hiçbir şey kullanılamaz (el feneri sağ tıkı yine çalışır).

## Peronlar ve raylar
- Ana peron 7+7=14 geniş; ince doğu peronu 6 geniş (çatı/saat/tabela yok, banklar sadece raya bakar, yarısı kadar).
- Sütunlar kenardan 4. blokta, bank/lamba 5. blokta. Banklar 3 uzun: 3 kapalı ladin tuzak kapısı oturak; iki ucunun altında platforma bir blok gömülü zırh standı ayak olur (Kerem 2026-12-18; marker: vurulamaz, etkileşilemez, nişan alınamaz; sessiz, ölümsüz, yerçekimsiz; `Level4ChunkGenerator.spawnOriginalMobs`). Eski dünyalarda önceden oluşmuş bölümler demir parmaklıklı kalır.
- Kenar hücreler düz taş basamak + 1 derin kanal; kanalda raylara bakan taş merdivenler, boş kısımlarında yağmur suyu (su dolu merdiven); sarı çizgi. Ray yatağı peronun 1 altı.
- Raylar: enine "basamak, örs, basamak x3, örs, basamak"; örs her blokta, basamak her 2. blokta; örslerin altında koyu meşe kalas.
  Her yanda kenar, hat, 1 boşluk, hat, kenar (iki yanda çift hat). Hat aralarında her 24 blokta zincir telli katener direkleri.
- Çatı sadece üst geçidin etrafındaki yarıda (12 geniş, dış 2'şer blok daha alçak, sütunlarda durur); açık yarıda lamba direkleri
  (4 direk + deniz feneri). Çatı ışıkları enine "2 kapalı, 1 açık, 2 kapalı, 1 açık, 2 kapalı".
- Tabelalar "HAT 2 / HAT 3"; saat 3:33'te durmuş.

## Üst geçit
- ~her 400 blokta (±40). Merdivenler ana perondan, ortanın biraz sağından, **güneye** yükselir: çıkarken sağda koyu 2 geniş,
  solda gri 3 geniş (4 basamak, düzlük, 4 basamak), en solda cam korkuluklu duvar; yükseklik 8. Merdiven çatısı basamaklarla
  birlikte yükselir, yanları cam blok (çatıya çıkılmasın). Merdiven arası taş bölücü + cam.
- Merdivenler geçidin güney tarafındaki küçük bir çıkıntıda biter; çıkıntı boyunca turnike sırası (kapaklar = açık çarpık çit kapısı),
  sonra uzun koridor (55 uzun). Koridorda her iki duvarda 20 geniş pencere; uçlarda 4 geniş tam yükseklik **kepenkler**;
  kepenk yanında köşe sütunları (çıkış ucunda değil). Floresanlar her 4 blokta, enine kapalı-açık-kapalı-kapalı-açık-kapalı.
- Turnikelerin ötesindeki kısmın altında 6x6 blok; STAFF kapıları **asla açılmaz** (not da yok).

## Varış
STAFF kapısının önünde yan yana, **sırtı kapıya, dışarıya (güneye) bakarak** (Kerem 2026-12-14).

## Anonslar
PA gongu + anlaşılmaz boğuk anons; ilki 40–90 sn sonra, sonra her 1.5–3.5 dk, her seferinde başka yönden.

## Çıkış
- Bir üst geçidin bir ucunda, kepengin yanında (kuzey sıra) yangın kapısı. Her iki yönde rastgele: varıştaki geçitten sonraki ilk geçitte
  asla yok; ilki 3–4 üst geçit uzakta (varışla birlikte 4. ya da 5. geçit), sonra 2–3 üst geçitte bir, art arda değil, tek uçta.
- **Şifre (Kerem):** çıkış kapısının hemen yanındaki duvarda 4 haneli tuş takımı. Kod, o üst geçidin merdivenlerinin
  önünde (ilk basamaktan bir önceki sıra, iki merdiveni ayıran tutamakla aynı hizada) tavandan asılı analog peron saatinin
  gösterdiği saat: rastgele, 5'in katı, 00:00–11:55 (12 yok), örn. 03:15 → 0315. Saat yalnızca çıkışlı üst geçitlerde var.
  Doğru kod: tuş takımı kalıcı yeşil yanar, kapı açılabilir. Yanlış: 1 sn kırmızı yanıp söner, yazılan silinir.
- Arkada 1 blok sahanlık, aydınlık 3x3 sütun etrafında 30 basamak aşağı dönen merdiven (sütunda alttan 4 yukarıda tek ışık);
  alt sahanlığın hemen yanında kırmızı yangın kapısı. Oda yok. Aynı x/n + kilit kuralları → Level 5.

## Korkular (0.14.0)
Ayrıntı: [varliklar.md](../varliklar.md#korkular-ve-kovalamacalar-0140).
