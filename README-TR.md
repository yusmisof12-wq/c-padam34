# AI Draw & Create 2.0.0 (Spigot 1.21.x)

Bu sürüm, eski 1.0.0 sürümündeki tek tip eşya üretme davranışını genişletir. Yapay zekâ isteği üç moda ayırır:

- `ITEM`: Gerçek Minecraft aracı/eşyası. Örneğin kazma isteğinde `NETHERITE_PICKAXE`/`DIAMOND_PICKAXE` gibi gerçek kazma seçilir. `FAST_MINE` için Efficiency VIII ve Unbreaking V eklenir.
- `ABILITY`: Sağ tıklamayla çalışan güç. Örnekler: `HAND_GRAB` (bakılan canlıyı oyuncuya doğru çeker), `AREA_BLAST` (yakındaki canlılara hasar ve itme verir; blokları kırmaz), yıldırım, ışınlanma, iyileştirme, hız, zıplama, yavaş düşüş ve ateş topu.
- `STRUCTURE`: Sağ tıklamayla küçük, basit bir taş sığınak oluşturur. Güvenlik için `aidrawcreate.build` izni varsayılan olarak OP'dir.

## Kurulum

1. Java 21 ve Spigot 1.21.x / Paper 1.21.x kullanın.
2. Derlenen `AI-Draw-Create-2.0.0.jar` dosyasını sunucunun `plugins` klasörüne koyun.
3. Sunucuyu başlatıp kapatın.
4. `plugins/AIDrawCreate/config.yml` dosyasında `openai.api-key` alanına Groq anahtarınızı yazın.
5. `openai.model` varsayılanı `qwen/qwen3.8-27b`, endpoint `https://api.groq.com/openai/v1/responses` olarak ayarlıdır. Model erişimi Groq hesabınıza bağlıdır.
6. Sunucuyu yeniden başlatın ve oyunda `/ciz` yazın.

## Kullanım

- Çizim menüsünde alttaki yünlerden renk seçin.
- Ortadaki karelere tıklayarak çizim yapın.
- Yeşil zümrüt butonuna tıklayın.
- Sohbete isteğinizi yazın. Örnek: `Elim uzasın ve baktığım oyuncuyu kendime çeksin.`
- AI yanıtı gelince envanterinize bir yetenek tetikleyicisi gelir. Sağ tıklayın.

Örnek istekler:

- `Çok güçlü bir netherit kazma ver, taşları çok hızlı kırsın.`
- `Elim uzasın, baktığım canlıyı yakalayıp bana çeksin.`
- `Sağ tıklayınca etrafımda patlama dalgası oluştursun, blokları kırmasın.`
- `Önümde küçük bir taş sığınak oluştur.`

## Güvenlik sınırları

- Alan patlaması blok hasarı vermez; sadece yakındaki canlılara etki eder.
- Patlama yarıçapı config ile en fazla 6 blokla sınırlandırılır.
- Yapı oluşturma varsayılan olarak OP izni ister.
- Bu sürüm çizimi AI'ya analiz ettirir ancak çizimin piksellerini henüz Minecraft item model/texture dosyasına dönüştürmez. Bu, ayrı bir resource-pack/model üretim aşamasıdır.

## Derleme

Yerel derleme için proje klasöründe:

```bash
mvn clean package
```

Çıktı: `target/AI-Draw-Create-2.0.0.jar`

Maven kurulu değilse GitHub Actions iş akışı ile de derleyebilirsiniz: projeyi GitHub deposuna yükleyip **Actions → Build Minecraft Plugin → Run workflow** seçin. Oluşan `AI-Draw-Create-2.0.0` artifact'ini indirin.

## Test notu

Bu çalışma ortamında Maven ve Spigot API bağımlılıklarını indirmek için ağ erişimi bulunmadığından JAR burada derlenip sunucu üzerinde çalıştırılarak test edilemedi. Kaynak proje ve otomatik GitHub Actions derleme akışı sağlanmıştır. Sunucu konsolundaki ilk derleme/çalıştırma hatası paylaşılırsa uyumluluk düzeltilebilir.
