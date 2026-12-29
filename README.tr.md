# MIIP

Arkadaşlarınla kendi Minecraft dünyanda oyna: port açmadan, sunucu kiralamadan.

## Hangi dosyayı indireceğim?
Dosya adı `MIIP-<yükleyici>-<Minecraft sürümü>-<mod sürümü>.jar` biçimindedir. İkinizin de Minecraft sürümü aynı olmalı.

| Yükleyici | Minecraft sürümleri |
|---|---|
| Forge | 1.12.2 ve 1.14.4 - 26.4.1 (Forge'un çıkmadığı 1.16, 1.17, 1.20.5, 1.21.2 hariç) |
| Fabric | 1.14.4 - 26.4.1 |
| NeoForge | 1.20.2 - 26.4.1 |

## Kullanım
1. İkiniz de aynı Minecraft sürümünü ve yukarıdaki yükleyicilerden birini kurun.
2. Uygun jar dosyasını `.minecraft/mods` klasörüne koyun. Başka dosya gerekmez (Fabric API dahil).
3. Ana menüde sağ üstteki **MIIP** düğmesine basın, **Kodumu kopyala** deyip kodu arkadaşınıza gönderin.
4. Arkadaşınız **Arkadaş ekle** ile kodu yapıştırsın; siz de isteği kabul edin.
5. Dünyanıza girin, ESC > MIIP > **Davet et**. Arkadaşınız **Katıl**'a bassın.

Gereksinim: 64 bit Windows ve 64 bit Java.

## Nasıl çalışır
Oyuncular [iroh](https://github.com/n0-computer/iroh) ile birbirine şifreli ve doğrudan bağlanır. Oyuncuların
birbirini bulması için iroh'un herkese açık buluşma sunucuları kullanılır. Doğrudan bağlantı kurulamazsa trafik
aynı sunuculardan aktarılır; bu yol yavaştır ve oyun için yeterli olmayabilir.

## Bilmeniz gerekenler
- Dünyanıza yalnızca eklediğiniz arkadaşlar MIIP üzerinden girebilir. Arkadaşlarınız IP adresinizi görebilir.
- **Lisanssız girebilir** açıkken Minecraft hesap doğrulaması kapanır: aynı ev ağındaki biri de LAN üzerinden
  istediği adla girebilir. Ortak ağlarda (okul, kafe) kapatın.
- `%APPDATA%\MIIP\miip.properties` içindeki `key` sizin kimliğinizdir, kimseyle paylaşmayın.

- Forge 1.16.3 ve 1.16.4, Java 8'in yeni güncellemelerinde (8u321 ve sonrası) modsuz da açılmaz. Oyun açılışta
  çökerse 1.16.5 kullanın ya da başlatıcının kendi Java'sını seçin.
- NeoForge 26.1 ve 26.1.1 gibi bazı NeoForge sürümleri hâlâ beta.

## Geliştirme
- `native/` P2P katmanı (Rust), `core/` ortak Java 8 çekirdeği ve arayüz.
- `versions/modern/` 1.14.4 ve sonrası: tek kaynak, `//#if MC >= 12005` satırlarıyla sürüme uyarlanır.
  Desteklenen hedefler `matrix.json` içindedir; `dev/matrix.py` bu dosyayı günceller.
- `versions/forge-1.12.2/` ayrı bir derleme düzeni kullanır.
- `native/build.sh`, sonra `./build-all.sh` bütün jar'ları `dist/` içine koyar; `dev/check-dist.py` onları denetler.
- `dev/build-target.sh 1.20.1 forge autotest` ve ardından `dev/playtest.py forge 1.20.1`: gerçek kurulumda iki
  Minecraft açıp arkadaşlık, davet, katılma ve sohbeti dener (macOS).

Lisans: MIT. Minecraft, Mojang/Microsoft'un ticari markasıdır; bu proje onlarla bağlantılı değildir.
