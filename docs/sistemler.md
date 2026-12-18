# Oyun sistemleri

## Gerçeklik çöküşü (`RealityCollapse`)
Yeni dünyada 2–5 dk sonra: müzik anında kesilir; ~12 sn dünya sallanır ve ekran bozulur (`GlitchEffect`), oyuncuların
etrafındaki bloklar giderek hızlanarak tek tek kaybolur, oyuncular aniden alttaki bloklara gömülüp geri çekilir (noclip),
sonunda herkesin altındaki zemin aynı anda çatlar ve boşluğa düşerler. Boşluk canı yavaşça azaltır; 4 kalpte ekran kararır,
tüm sesler kesilir (`BlackoutPayload`) ve herkes Level 0'da uyanır.

## Uyanma (`WakeUpOverlay`)
Göz kapakları (elips açıklık) yavaşça açılır, birkaç ağır kırpma, görüş bir süre loş. Her level varışında ve yakalanma sonrası.

## Backrooms'a bağlılık (`Backrooms.bind`)
Backrooms'ta ölüm gerçek ölüm ekranıyla olur (Kerem); respawn o levelin doğma noktasında (grup ileri geçtiyse yeni levelde), envanter kalır (ölümde kenara alınıp geri verilir). Girişte dışarıdan
eşyalar silinir, XP sıfırlanır. `/backrooms release` bağı çözer.
Çöküşün ilk anından Level 1'e geçene kadar doğma noktası oyuncunun Level 0'daki uyanma noktasıdır (Kerem, 2026-12-18).
Vanilla respawn yine de Backrooms dışına düşürürse `AFTER_RESPAWN` oyuncuyu hemen kendi levelinin doğma noktasına
taşır (eşyalar taşımadan sonra geri verilir). Bir levele varıştan sonraki 5 sn düşme hasarı yok (çöküşteki boşluk
düşüşü varışta öldürmesin). Ölümde Backrooms verileri (bağlılık, level, doğma noktaları) yeni oyuncuya geçmemişse
`AFTER_RESPAWN` bunları elle kopyalar; her respawn logda "respawned in ..." satırı bırakır.

## STAY TOGETHER ve varil
- Level 0: çöküşten sonra herkes buluşma odasına ~4–5 oda uzaklıkta uyanır. Sprey boyalı ok ve "STAY TOGETHER" yazıları
  (başlangıçta, dönüşlerde, dönüşten sonraki odada, düzlüklerde iki odada bir; her yerde 2 ok) bir odaya götürür.
  Oradaki varilde her oyuncuya bir sarı **hazmat takımı** (gaz maskesi, radyasyon işaretli ceket, pantolon, lastik bot; kırılamaz).
  Oyuncu başına ömür boyu bir takım (`GOT_SUIT`). Hazmat ceketle birinci şahıs kollar sarı kol + siyah eldiven.
- Level 2: varışta varil, oyuncu başına 1 el feneri + 1 pil; varilin üstünde parlayan beyaz "STAY TOGETHER" tabelası.
- Level 3: varışın batısında varil, oyuncu başına 2 pil.

## Akıl sağlığı (`SANITY`, 0–20 puan)
- Backrooms'ta açlık barının yerine 10 küçük beyin (`SanityHud`).
- Level 3'te karanlıkta çıkış odası dışında dakikada 1 puan (%5) azalır.
- Level 5'te her 3 dakikada bir 1 puan (%5, yarım beyin) azalır. Diğer levellerde düşüş yok.
- %70'in altında: ekran kenarları kararır + kulak çınlaması (`SanityEffects`), düştükçe güçlenir.

## Stamina (`client/Stamina`, tüm leveller)
10 sn kesintisiz koşu, 5 sn'de dolar (bu sürede nefes nefese). Tamamen biterse 1 sn 0'da kalır, sonra dolmaya başlar (Kerem, 2026-12-18); %30'un üstüne çıkana kadar koşamazsın. Bar XP barının yerinde, doluyken de görünür (dolu beyaz bar)
(Backrooms'ta XP barı gizli; son 3 sn kırmızı). Dolarken nefes nefese (1/3 ses). 0.11.2'den beri nefes sesleri gaz maskesinin içinden
nefes gibi (Kerem'in örneği: proje klasöründe `sesler/nefes-gaz-maskesi-ornek.ogg`; `tools/make_player_sounds.py`).

## El feneri (`flashlight/`, `client/FlashlightLight`)
- Sağ tık aç/kapa (kol sallanmaz), her iki elde çalışır. Tık sesi 12 bloktan duyulur.
- En az şarjlı pilden çalışır; her pil 150 sn. Pil bitince yenisi 3 sn'de takılır (bu sürede karanlık); hotbar üstünde "Battery is changing, 3 / 2 / 1" (Türkçe: "Pil değiştiriliyor, 3 / 2 / 1") geri sayımı (Kerem, 2026-12-18). %20'nin altında dakikada ~3 kez titrer (titreme anında Ağlayan hareket edebilir).
  Pil açıklamasında "Şarj: %N".
- Işık **istemci tarafında dinamik** (LambDynamicLights tarzı), Sodium ile çalışır; köşelerden döner, duvardan geçmez.
  Sunucu sadece açık/titreme durumunu yayar ve Ağlayan için ışın yönünü tutar. Iris'te hook ışık bulamazsa
  istemci ışık bloklarına geri düşer (logda "Flashlight:" satırları).
- **Koni (Kerem):** merkez + 3 halka ışın (6°, 12°, 18°); her ışın gerçekten düştüğü yeri aydınlatır, bu yüzden yere
  paralele yakın tutunca zeminde uzun bir alan aydınlanır. Hüzme boyunca havada hafif ışık (tozlu hava). Hüzmedeki uçuşan toz
  zerreleri 2026-12-18'de kaldırıldı (Kerem).
- Level 4/5'te hiçbir blok kullanılamaz (Level 4 tuş takımı hariç) ama el feneriyle sağ tık yine çalışır.

## Bildirimler (`Notices` → `NoticeQueue`)
Hotbar üstünde sırayla kısa notlar; biri beklerken ekrandaki iki kat hızlı biter. Aynı kanaldaki notlar (x/n sayacı) yerinde güncellenir.

## Kafa hareketi ve bulanıklık (`HeadMotion`, 0.11.1+)
Etrafa bakarken kafa dönüşe hafifçe yatar; yürürken/koşarken adımlarla sallanır (birkaç derece; 0.14.4'te Kerem isteğiyle ~%40 artırıldı: yürüme 1.0°, koşu 2.1°, dönüşte en çok 3.6°). Hızlı dönüşlerde
vanilla `box_blur` tabanlı hareket bulanıklığı (`backrooms:motion_blur_*`).

## Lambalar ve uğultu
- Lamba yüzleri tam parlak ve gölgesiz çizilir (`light_emission` 15, `shade: false`); tavan lambalarının (Level 0/4 floresan, Level 1 sensörlü, Level 3 sığınak) çevresinde tavanda yarı saydam yumuşak bir parlama var (`tools/make_lamp_glow.py`, Kerem 2026-12-18). 26.3'te yarı saydamlık dokunun alfa'sından otomatik gelir (render layer kaydı yok).
- Tüm floresanlar ışık seviyesi 15, blok başına 1 azalır (~6–7 blok gerçekten parlak).
- Uğultu (`HumSoundInstance`) sabit, takılmaz. Level 0 titremeleri: bkz. [levels/level0.md](levels/level0.md).

## Duraklatma
Oyun menüsü açıkken istemci zamanlayıcıları (anonslar, trenler, nefes ...) ve ortam sesleri durur.

## Havuz geçişi
[Level 6](levels/level6.md) çıkışında su şırıltısı tüm oyunculara aynı şiddette ulaşır. Ses içerideki oyuncu oranıyla artar. [Level 7](levels/level7.md) başladığında kesilir.

## Ayarlar, sesli sohbet, Eski TV (0.14.0)
- **Backrooms Ayarları** düğmesi Seçenekler ekranında Telemetri Verileri'nin altında, sadece Backrooms'a düştükten sonra görünür (`client/config`); ayarlar `config/backrooms.json`'da.
- **Sesli sohbet** (`client/voice/VoiceChat`, sunucu `event/Voice`): V'ye basılı tut ya da V ile aç/kapa (tuş
  değiştirilebilir). 16 kHz mono, μ-law, sunucu 48 blok içindekilere iletir; ses uzaklıkla azalır, sağ/sol yönlü.
  Konuşanın akıl sağlığı düşükse ses cızırtılı/bozuk gelir. Ölüler konuşamaz (mikrofon kapanır). Mikrofon ve ses düzeyi ayarlı.
- **Eski TV Kamerası** ekranı (sadece Backrooms'ta çalışır) (`client/OldTv`, `shaders/post/old_tv.fsh`, `post_effect/old_tv_0..3`): ekranı dolduran
  Kerem'in referans görseli gibi: yuvarlak köşeli, kenarları hafif bombeli tüp, çevresi siyah, kırmızı/mavi renk kayması, gren, güçlü vinyet, kahverengimsi soluk renk, aşağı kayan dalgalı bant. İki geçiş (Kerem 2026-12-18): tüp/bombe/vinyet HUD'dan önce sadece dünyaya (`GuiRenderer.render` öncesi), sonra renk/tarama çizgisi/gren HUD dahil her şeye (`old_tv_style`). Böylece sohbet, altyazı, ses barı, envanter stile uyar ama siyah köşelerde kaybolmaz. Oyun durunca da titreşim sürer (`GlobalSettingsUniformMixin`: duraklatmada GameTime gerçek saatle akar). Biraz daha parlak. Akıl azaldıkça cızırtı/yırtılma artar.

## Ses barı (Kerem 2026-12-18)
- Backrooms'ta ekranın sağ üst köşesinde 15 kademeli bar (sarıdan kırmızıya): çıkardığın ses. Eğilerek yürüme 1–2,
  yürüme 3–4, koşma 7–8, zıplama 6–7, koşarak zıplama 10–11; konuşma ses şiddetine göre (fısıltı ~2, bağırma ~9).
  Diğer sesler: kapı/kapak/çit kapısı/düğme/şalter 5, yüksekten düşüş 3–10 (yüksekliğe göre), hasar alma 6, yüzme 4–5.
- Sesler toplanmaz, üst üste biner (Kerem): desibel gibi katmanlanır (`Noise.layer`, 1 bar = 2 dB). İki eşit ses
  tek sesten ~1.5 bar yüksek; yüksek bir sesin altındaki kısık ses neredeyse hiçbir şey değiştirmez.
- Aynı sayı yaratıkların seni ne kadar uzaktan duyduğunu belirler (`event/Noise.blocks`): 1.5 bar = 4 blok, 3.5 = 10,
  7.5 = 18, 15 = 30. Kod: `event/Noise.java` (sunucu), `client/NoiseMeter.java` (HUD).

## Can yenilenmesi (Kerem 2026-12-18)
- Backrooms'ta açlık yok (bar akıl sağlığını gösterir) ama doygunluk artık 0: can vanilla gibi yavaş dolar (dolu açlıkla
  ~4 sn'de yarım kalp). Önceden doygunluk 5'ti ve kaybedilen can anında geri doluyordu (havuzdaki kan bir anlam taşımıyordu).
