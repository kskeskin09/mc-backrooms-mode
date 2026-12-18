# Çıkışlar ve level geçişleri

## Tüm levellerde geçerli kurallar (Kerem)
- **Herkes aynı çıkışı kullanır.** Bir çıkışın **ilk kapısını** ilk açan kişi o çıkışı grup için seçer
  (`CHOSEN_EXIT` level attachment'ı, `Backrooms.claimExit`). Diğer herkese "**<isim> bir çıkış buldu.**" yazar.
  Diğer çıkış kapıları artık açılmaz ("Diğerleri başka bir çıkış buldu... bu kapı açılmıyor.").
- **x/n sayacı** (Level 0 hariç: orada oda ve sayaç yok, herkes tek tek geçer) sadece seçilen çıkış odasında görünür (hotbar üstünde, "counter" kanalı, yerinde güncellenir).
  Odadakiler tekrar dışarı çıkabilir.
- Tek oyunculu: bekleme yok, doğrudan geçer.
- Kapı yaprağı oynanabilir taraftadır; arkadaki oda **tamamen mühürlüdür** (başka yerden çıkıntı görünmez).
- Oyunun koyduğu çıkış kapıları açılınca açık kalır. **Geri dönüş yok.**
- Varışa yakın çıkış yoktur (her levelin kendi yarıçapı var, aşağıda).
- Kilitli kapı: "Kapı kilitli."
- Level 6'de doğru kabin dünya tohumuyla seçilir. Ekip, doluluğu tüm oyunculara ulaşan su sesinden anlar. Tek oyuncuda da iki saniyelik kapanış gerçekleşir.

## Çıkış odaları (Level 1–5)
1. İlk kapı (yangın kapısı / STAFF kapısı) açılır → çıkış seçilir.
2. İçeride x/n. Son oyuncu da kapıdan geçince ilk kapı **kendiliğinden sessizce kapanır ve sonsuza dek kilitlenir**.
3. Ardından Level 1–4'te ikinci kapı, Level 5'te beş iç kapı açılabilir. Açılan kapı açık kalır. Sonraki level hazırsa oyuncular teker teker geçer.
4. Odanın içinde dış sesler (siren, uğultu, damla, ışık tıkırtısı) ve sis kesilir.

## Geçiş tablosu
| Geçiş | Çıkış nerede / nasıl | Varış |
|---|---|---|
| **0 → 1** | (Kerem, 2026-12-18) Duvarda kapı boyutunda, **içinden geçilen** duvar kâğıdı parçası; etrafında kırmızı çember (altı açık) ve ona dönük bir sürü kırmızı ok. ~her 3 bölgede 1; varışın 3x3 bölgesinde yok. Baktığı taraftaki 5 lamba sürekli titrer (2–3 / 4–5 / 9–10 sn). İçine girilen an "arazi yükleniyor" ekranı → Level 1. Bekleme/sayaç/beyazlaşma yok; herkes tek tek geçer. İlk geçen çıkışı seçer; diğer çıkışlar oyuncuyu geri iter ("buradan geçilmiyor"). | Otoparkta, arka duvardaki 1x2 Level 0 duvar kâğıdı parçasının önünde (geçilemez), yan yana. |
| **1 → 2** | Garaj duvarındaki yangın kapısı → sessiz, aydınlık merdiven odası (Level 1 duvarları): 3 uzun sahanlık, sağda 2 geniş **5 basamak yukarı**, üstte 3x4 alan ve solda kapı. Level 2 oyuncuları bu odayı görmez. | Şehirde (212,4,394)'ten doğuya yan yana, kuzeye bakarak. |
| **2 → 3** | Dünya başına seçilen bir koyu meşe apartman girişinin arkasında, girişin arka duvarında yangın kapısı → çatılı 2x2 spiral merdiven (9 basamak) → 3x3 bodrum → alt yangın kapısı. Varışın ±40 karesinde yok. | Sığınak tünelinin güneyinde yan yana, "IT CAN'T MOVE IN THE LIGHT" yazan kuzey duvarına bakarak. |
| **3 → 4** | Tünel duvarında yangın kapısı (tünellerin %4'ünde, varışın 800x800 karesinde yok), üstünde parlak yeşil EXIT ışığı (karanlıkta 10 bloktan görünür). Arkada düz 3 geniş koridor (12 derin), tavan tamamen beyaz ışık; Ağlayan giremez. İkinci kapı gri **STAFF** kapısı (krem kulp). | Üst geçit bloğundaki STAFF kapısının önünde, duvara yan yana. |
| **4 → 5** | Bir üst geçidin bir ucunda, kepengin yanında yangın kapısı. Varıştan sonraki ilk geçitte yok; ilk çıkış her iki yönde 3–4 üst geçit uzakta, sonra 2–3'te bir (art arda değil). Kapı, merdiven önündeki saatin gösterdiği 4 haneli kodla açılır. Arkada 1 blok sahanlık + aydınlık sütun etrafında 30 basamak aşağı inen merdiven; alt sahanlığın yanında kırmızı yangın kapısı. | Level 5'te aynı kırmızı kapının önünde, bir çıkıntıda (kapı arkada kapalı kalır). |
| **5 → 7** | Bazı düz tünellerde, yükseltilmiş çıkıntıda yeşil EXIT ışıklı STAFF kapısı (tüm tünellerin 10'da 1'i), varışın 500x500 karesinde yok. [3×15×4 granit koridorda](levels/level5.md) karşılıklı iki kırmızı lamba ve beş iç STAFF kapısı var. | İlk altı oyuncu farklı kabinlere, sonrakiler bitişik odaya geçer. |
| **7 → 8** | Havuzun karşı ucundaki 12 kabinden birinde grup toplanır. Su sesi en yüksek seviyeye gelir, kapı kapanır. | İki saniye sonra herkes aynı kabinin kırmızı hâlinde uyanır. |

## Doğma noktaları
Level 6 ve 8'de oyuncunun kaydedilmiş kabini kullanılır.

Level 0: ilk indiğin yer (`LEVEL0_SPAWN`); çöküşün ilk anından Level 1'e kadar. Level 1: Level 0 duvar kâğıdı parçasının önü (`Level1Arrival`). Diğerleri: o levelin varış noktası (`LEVELn_SPAWN`). Level 3'te Ağlayan'a yakalanınca da buraya dönülür.
