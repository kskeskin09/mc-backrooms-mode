# Oyun içi komutlar

Hepsi `/backrooms` altında, **op yetkisi** ister (`Commands.LEVEL_GAMEMASTERS`) ve Tab ile tamamlanır.
Kaynak: `event/BackroomsCommands.java`. Kerem 2026-12-18'de sadeleştirildi (eski `enter`, `level1..7`, `release`,
`debug levelN...`, `debug train` kaldırıldı).

## Oynanış / test
| Komut | Ne yapar |
|---|---|
| `/backrooms collapse` | Gerçeklik çöküşünü hemen başlatır. |
| `/backrooms goto <0-7>` | O levele, girişi az önce kullanılmış gibi hemen geçer. 0: Level 0'da uyanır; 1: beyaz odadan geçer (`LevelTransition.forceStart`); 2–5: önceki levelin çıkışından çıkmış gibi; 6: girişteki boş bir kabin; 7: kırmızı havuzun ortak kabini. |
| `/backrooms exit` | Level 0–6'da yatay mesafeye göre en yakın çıkışın ilk kapısının bir blok önüne, kapıya bakacak şekilde ışınlar (Level 6'da doğru kabinin önü). Kapıyı açmaz, grup seçimini ve şifreyi değiştirmez. |
| `/backrooms leave` | Normal dünyaya döner, Backrooms'a bağlılığı ve Level 0 doğma noktasını siler. |
| `/backrooms sanity <0-100> [oyuncular]` | Akıl sağlığını yüzde olarak ayarlar; sonra normal şekilde değişmeye devam eder. |

## Korkular
| Komut | Ne yapar |
|---|---|
| `/backrooms scare big` | Bulunduğun levelin büyük olayı, herkes görür (Bekçi, tren, koşan, el, jumpscare / sönen koridor). |
| `/backrooms scare cabin_door` | Level 6'da çarpan kabin kapısı. |
| `/backrooms scare ghost_train` | Level 5'te hemen bir hayalet tren. |
| `/backrooms hallucination <isim>` | Sadece komutu yazanın gördüğü/duyduğu olay: jumpscare, figure, steps_behind, fake_exit_note, dark_corridor, corridor_figure, wall_knock, car_alarm, roof_figure, window_face, writing, bench_figure, lamp_glare, rumble, light_row, mirror, stains, bubbles. O levelde yoksa ya da yer bulunamazsa olmaz. |

## Debug (CI duman testi için)
| Komut | Çıktı |
|---|---|
| `/backrooms debug check <0-7>` | O levelin kontrolleri (`L0_..L7_*_OK`; 0 ve 1 birlikte kontrol edilir). |
| `/backrooms debug exitroom <3-5>` | Çıkış odasının kontrolü (`L3/L4/L5_EXITROOM_OK`). |
| `/backrooms debug exitpos <3-5>` | En yakın çıkışın konumu (`L3_EXIT_AT x z`). |
| `/backrooms debug meeting <oyuncu 1-16>` | Buluşma odası/varil kurar, takımları ekler (`MEETING barrel=... items=...`). |
| `/backrooms debug scares` | Yeni varlıklar oluşturulabiliyor mu (`SCARES_OK`). |
| `/backrooms debug scare <no>` | Numarayla tek korku: 0 jumpscare, 1 figür, 2 arkada adım, 10 sönen koridor, 11 koridor figürü, 12 duvar vuruşu, 20 araba alarmı, 30 çatı figürü, 31 camda yüz, 40 yazı, 50 bank figürü, 51 tren anonsu, 61 lamba, 62 sarsıntı, 70 kabin kapısı, 71 lamba sırası, 72 ayna, 80 leke, 81 kabarcık, -1 sahte çıkış notu. |
