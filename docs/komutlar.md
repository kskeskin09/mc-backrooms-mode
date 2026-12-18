# Oyun içi komutlar

Hepsi `/backrooms` altında, **op yetkisi** ister (`Commands.LEVEL_GAMEMASTERS`) ve Tab ile tamamlanır.
Kaynak: `event/BackroomsCommands.java`. Kerem 2026-12-18: levele göre düzenlendi (`/backrooms level<N> ...`).

## Genel
| Komut | Ne yapar |
|---|---|
| `/backrooms collapse` | Gerçeklik çöküşünü hemen başlatır. |
| `/backrooms release` | Normal dünyaya döner, Backrooms'a bağlılığı ve Level 0 doğma noktasını siler. |
| `/backrooms sanity <0-100> [oyuncular]` | Akıl sağlığını yüzde olarak ayarlar; sonra normal şekilde değişmeye devam eder. |

## Level komutları (`<N>` = 0–7)
| Komut | Ne yapar |
|---|---|
| `/backrooms level<N> enter` | O levele, girişi az önce kullanılmış gibi hemen geçer. 0: Level 0'da uyanır; 1: Level 0 çıkış duvarından geçmiş gibi otoparkta uyanır; 2–5: önceki levelin çıkışından çıkmış gibi; 6: girişteki boş bir kabin; 7: kırmızı havuzun ortak kabini. |
| `/backrooms level<N> exit` | O leveldeysen yatay mesafeye göre en yakın çıkışın ilk kapısının bir blok önüne, kapıya bakacak şekilde ışınlar (Level 6'da doğru kabinin önü). Kapıyı açmaz. Başka leveldeysen hata verir. |
| `/backrooms level<N> scare <isim>` | Herkesin göreceği olay. Her levelde `big` (levelin büyük olayı: L0 jumpscare/sönen koridor, L1 Bekçi, L2/L3/L6 jumpscare, L4 tren, L5 koşan, L7 el). Ayrıca: level1 `watchman`, level4 `train`, level5 `runner` ve `ghost_train`, level6 `cabin_door`, level7 `hand`. |
| `/backrooms level<N> hallucination <isim>` | Tek oyuncunun gördüğü/duyduğu olay. Her levelde: `jumpscare`, `figure`, `steps_behind`, `fake_exit_note`. Ayrıca: level0 `dark_corridor`, `corridor_figure`, `wall_knock`; level1 `car_alarm`; level2 `roof_figure`, `window_face`; level3 `writing`; level4 `bench_figure`; level5 `lamp_glare`, `rumble`; level6 `light_row`, `mirror`; level7 `stains`, `bubbles`, `mirror`. |

**Komut durumu:** `scare` ve `hallucination` sadece level aktifken (içinde yaşayan, izleyici olmayan bir oyuncu varken)
çalışır. Olay o leveldeysen sana, değilsen oradaki rastgele bir oyuncuya olur ve `<olay> -> <oyuncu>` yazar. Kimse
yoksa level sırf komut için oluşturulmaz: `Level N is not active`. Olay o an mümkün değilse (yer yok; el için kanın 3
blok yakınında olmak gerekir; tren/koşan için uygun ray/tünel) `<olay>: not possible right now`.

## Debug (CI duman testi için)
| Komut | Çıktı |
|---|---|
| `/backrooms debug check <0-7>` | O levelin kontrolleri (`L0_..L7_*_OK`; 0 ve 1 birlikte kontrol edilir). |
| `/backrooms debug exitroom <3-5>` | Çıkış odasının kontrolü (`L3/L4/L5_EXITROOM_OK`). |
| `/backrooms debug exitpos <3-5>` | En yakın çıkışın konumu (`L3_EXIT_AT x z`). |
| `/backrooms debug meeting <oyuncu 1-16>` | Buluşma odası/varil kurar, takımları ekler (`MEETING barrel=... items=...`). |
| `/backrooms debug scares` | Yeni varlıklar oluşturulabiliyor mu (`SCARES_OK`). |
| `/backrooms debug scare <no>` | Numarayla tek korku: 0 jumpscare, 1 figür, 2 arkada adım, 10 sönen koridor, 11 koridor figürü, 12 duvar vuruşu, 20 araba alarmı, 30 çatı figürü, 31 camda yüz, 40 yazı, 50 bank figürü, 51 tren anonsu, 61 lamba, 62 sarsıntı, 70 kabin kapısı, 71 lamba sırası, 72 ayna, 80 leke, 81 kabarcık, -1 sahte çıkış notu. |
