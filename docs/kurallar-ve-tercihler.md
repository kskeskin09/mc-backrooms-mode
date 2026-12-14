# Kerem'in kuralları ve tercihleri

Bunlar Kerem'in açıkça söylediği, **tüm leveller için geçerli** kalıcı kurallardır. Yeni bir şey yaparken önce bunlara uy.

## Çalışma şekli
- Kerem Türkçe yazar; ona Türkçe cevap ver. Kod/yorum/commit İngilizce.
- **Doğrudan `main`'e push.** PR yok, inceleme beklemek yok. (İstersen önce bir `wip` dalında CI'ı dene, sonra `main`'i ileri sar.)
- **Playtest akışı:** Kerem düzeltmeleri tek tek listeler. Topla, o "bitti" diyene kadar build alma; sonra tek build,
  `main`'e push ve Actions çalışmasının linkini ver.
- Kerem jar'ı Actions artifact'ından indirir (asistan release/tag oluşturamıyor olabilir; Kerem release yayınlarsa CI jar'ı ekler).
- Kerem'in istemcisi: Prism Launcher, Sodium, Iris + shaderpack (miniature-shader). Görsel/ışık işleri bunlarla uyumlu olmalı.
- Kerem bir şeyi tarif ettiğinde, belirsiz kısımlar için makul bir yorum yap, uygula ve **yorumunu söyle**.

## Oyun kuralları
- **Kırılamazlık:** Backrooms'taki tüm bloklar kırılamaz; kırma animasyonu da yok, yaratıcı modda da. Hiçbir şey eşya olarak düşmez (`BlockDropsMixin`).
- **Eşya:** Dışarıdan eşya getirilemez (girişte temizlenir, XP sıfırlanır). Ölünce eşya kaybı yok.
- **Ölüm/doğma:** Backrooms'ta her ölüm gerçek ölüm ekranıyla olur (Kerem, 2026-12-14); eşya düşmez, respawn'da geri verilir. Respawn asla normal dünyaya/önceki levellere değil; ölüyken grup leveli geçtiyse yeni levelde onların yanında uyanır. Çöküş sırasındaki boşluk düşüşü hâlâ ölüm ekranısız Level 0'a götürür. O levelin doğma noktasında uyanır:
  Level 0 = ilk indiği yer (`LEVEL0_SPAWN`), sonraki leveller = giriş kapısının açıldığı yer (`LEVELn_SPAWN`).
- **Kapılar:** Oyunun koyduğu çıkış kapıları (Level 0 çıkış kapısı, yangın kapıları, STAFF kapıları) açılınca açık kalır,
  elle kapatılamaz. Normal kapılar (ör. Level 2 koyu meşe giriş kapıları) serbestçe açılıp kapanır.
- **Çıkışlar:** herkes aynı çıkışı kullanır, arka taraf mühürlüdür, geri dönüş yok. Bkz. [cikislar-ve-gecisler.md](cikislar-ve-gecisler.md).
- **Varış:** her levelde bir STAY TOGETHER varili ve oyuncular yan yana duvara dizilir (o levelin kurallarına göre).
- **Kilitli kapı notu:** sadece "Kapı kilitli." ("şimdilik" yok).
- **Uğultu (hum):** sabittir, takılma/kesilme yok ("gerçek tüpler takılmaz"). Çıkış kapısının yanında uğultu değişmez.
- **Level 0:** sis yok (orijinaline sadık), akıl sağlığı düşmez.
- **Sesler:** hepsi `tools/` altındaki Python betikleriyle sentezlenir (`make_hum.py`, `make_siren.py` ...). Dışarıdan ses dosyası koyma
  (Kerem kendi ses örneğini verirse o kullanılabilir; proje klasöründe `level4/anons-ornek.ogg`, `sesler/nefes-gaz-maskesi-ornek.ogg` gibi).
- **Bildirimler:** kısa notlar hotbar üstünde (action bar), sırayla (`Notices` → istemci `NoticeQueue`).
- **Duraklatma:** oyun menüsü açıkken istemci zamanlayıcıları ve ortam sesleri de durur.

## Kerem'in dil tercihleri
- Oyuncu mesajları Türkçe (`lang/tr_tr.json`), İngilizce karşılıkları `en_us.json`'da.
- Sık geçen metinler: "%s bir çıkış buldu.", "Kapı kilitli.", "Diğerleri başka bir çıkış buldu... bu kapı açılmıyor.",
  "Level N yakında" (henüz yapılmamış levelin kapısında).
