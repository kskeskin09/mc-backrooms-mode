# Oyun içi komutlar

Hepsi `/backrooms` altında ve **op yetkisi** ister (`Commands.LEVEL_GAMEMASTERS`). Kaynak: `event/BackroomsCommands.java`.

## Oynanış / test
| Komut | Ne yapar |
|---|---|
| `/backrooms collapse` | Gerçeklik çöküşünü hemen başlatır. |
| `/backrooms enter` | Doğrudan Level 0'da uyanır. |
| `/backrooms level1` | Bir beyaz odadan geçmiş gibi Level 1'e geçer (`LevelTransition.forceStart`). |
| `/backrooms level2` | Level 1 merdiven odasından çıkmış gibi Level 2'ye geçer. |
| `/backrooms level3` | Level 2 çıkışından çıkmış gibi Level 3'e geçer. |
| `/backrooms level4` | Level 3 STAFF kapısından çıkmış gibi Level 4'e geçer. |
| `/backrooms level5` | Level 4 merdiven odasından çıkmış gibi Level 5'e geçer. |
| `/backrooms exit` | Level 0–5'te oyuncuyu yatay mesafeye göre en yakın çıkışın ilk kapısının bir blok önüne, kapıya bakacak şekilde ışınlar. Level 6'de doğru kabinin önüne götürür. Kapıyı açmaz, grup seçimini ve şifreyi değiştirmez. |
| `/backrooms release` | Overworld'e döner, Backrooms'a bağlılığı ve Level 0 doğma noktasını siler. |
| `/backrooms level6` | Girişteki boş bir kabine geçer. |
| `/backrooms level7` | Kırmızı havuzun ortak çıkış kabinine geçer. |
| `/backrooms debug level6` ve `/backrooms debug level7` | Suyu, ızgarayı, gideri, lamba rengini ve 24 kabini kontrol eder. |

## Debug (çoğu CI duman testi için)
| Komut | Çıktı |
|---|---|
| `/backrooms debug meeting <oyuncu 1-16>` | Buluşma odası/varil kurar ve takımları ekler (`MEETING barrel=... items=...`). |
| `/backrooms debug levels` | Level 0/1 kontrolleri (`L0_ROOM_OK`, `L1_*_OK`). |
| `/backrooms debug level2` | Level 2 kontrolleri (`L2_*_OK`). |
| `/backrooms debug level3` / `level3exit` / `level3where` | Level 3 kontrolleri / çıkış odası / en yakın çıkışın konumu (`L3_EXIT_AT x z`). |
| `/backrooms debug level4` / `level4exit` / `level4where` | Level 4 için aynısı (`L4_EXIT_AT x z`). |
| `/backrooms debug level5` / `level5exit` / `level5where` | Level 5 için aynısı (`L5_EXIT_AT x z`). |
| `/backrooms debug train` | Level 5'te hemen bir hayalet tren gönderir. |
| `/backrooms sanity <0-100> [oyuncular]` | Akıl sağlığını yüzde olarak ayarlar (op); sonra normal şekilde değişmeye devam eder. |
| `/backrooms debug scares` | Yeni varlıklar oluşturulabiliyor mu (`SCARES_OK`, CI duman testi). |
| `/backrooms scare big` / `scare cabin_door` | Herkesin göreceği olay: levelin büyük olayı (Bekçi, tren, koşan, el, jumpscare / sönen koridor) ya da Level 6'de çarpan kabin kapısı. |
| `/backrooms hallucination <isim>` | Sadece komutu yazanın gördüğü/duyduğu olaylar (Tab ile isimler çıkar): jumpscare, figure, steps_behind, fake_exit_note, dark_corridor, corridor_figure, wall_knock, car_alarm, roof_figure, window_face, writing, bench_figure, lamp_glare, rumble, light_row, mirror, stains, bubbles. O levelde yoksa ya da yer bulunamazsa olmaz. |
| `/backrooms debug scare big` | Bulunduğun levelin büyük olayını hemen başlatır (Bekçi, tren, koşan, el, jumpscare...). |
| `/backrooms debug scare <no>` | Tek bir korku: 0 jumpscare, 1 figür, 2 arkada adım, 10 sönen koridor, 11 koridor figürü, 12 duvar vuruşu, 20 araba alarmı, 30 çatı figürü, 31 camda yüz, 40 yazı, 50 bank figürü, 51 tren anonsu, 61 lamba, 62 sarsıntı, 70 kabin kapısı, 71 lamba sırası, 72 ayna, 80 leke, 81 kabarcık, -1 sahte çıkış notu. |

İpucu: `*where` komutları test için koordinat verir. Kendi konumundan en yakın çıkışa gitmek için `/backrooms exit` kullan.
