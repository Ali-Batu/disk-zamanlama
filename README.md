# Disk Kolu Zamanlama Simülatörü

İşletim Sistemleri dersi için Java Swing ile yazılmış bir masaüstü simülatörü. Bir disk istek kuyruğunu FCFS, SSTF, SCAN, C-SCAN ve LOOK algoritmalarıyla işler. Kafanın hareketini adım adım animasyonla çizer ve beş algoritmanın toplam kafa hareketini karşılaştırır.

![Ekran görüntüsü](ekran-goruntusu.png)

## Özellikler

- **Girdiler:** istek kuyruğu (virgülle ayrılmış), başlangıç kafa konumu, disk boyutu (200 için silindirler 0–199), başlangıç yönü (yukarı veya aşağı) ve algoritma.
- **Kafa hareketi grafiği:** üstte yatay silindir ekseni bulunur. Kafa her adımda bir satır aşağı iner ve her noktada silindir numarası yazar. Çizim `javax.swing.Timer` ile adım adım ilerler. C-SCAN'deki karşı uca atlama kesikli çizgiyle gösterilir.
- **Sonuçlar:** servis sırası, toplam kafa hareketi ve ortalama arama mesafesi (toplam hareket / istek sayısı).
- **Karşılaştırma:** "Tümünü Karşılaştır" düğmesi beş algoritmanın toplam hareketini yatay çubuk grafikte ve tabloda gösterir. En az hareket eden algoritma "EN İYİ" olarak vurgulanır.

## Gereksinim

JDK 17 veya üstü önerilir. Kaynak dosya UTF-8'dir; derleme komutundaki `-encoding UTF-8` seçeneği, eski JDK'larda ve Türkçe Windows'ta (Cp1254) Türkçe karakterlerin bozulmasını önler. Proje JDK 25 ile derlenip denendi. Yalnızca standart JDK kullanılır, harici kütüphane yoktur.

## Derleme ve çalıştırma

Proje klasöründe şu komutları çalıştırın:

```
javac -encoding UTF-8 -d out src/DiskZamanlama.java
java -cp out DiskZamanlama
```

Ek modlar:

```
java -cp out DiskZamanlama --test
java -cp out DiskZamanlama --screenshot ekran-goruntusu.png
```

- `--test` her algoritmayı varsayılan girdiyle çalıştırır ve sonucu beklenen değerle karşılaştırır. Bir sonuç eşleşmezse program 1 çıkış koduyla biter.
- `--screenshot DOSYA.png` pencereyi ekranda açmadan ana paneli varsayılan girdiyle (SCAN seçili, animasyon bitmiş hali) PNG dosyasına çizer.

## Algoritmalar

Tanımlar Silberschatz'ın *Operating System Concepts* kitabındaki gibidir.

| Algoritma | Kural |
|---|---|
| FCFS | İstekleri geliş sırasıyla işler. |
| SSTF | Her adımda kafaya en yakın isteği seçer. Eşitlikte kuyrukta önce gelen istek seçilir. |
| SCAN | Hareket yönündeki istekleri işleyerek diskin ucuna (199 veya 0) kadar gider, sonra döner ve kalan istekleri işler. |
| C-SCAN | Diskin ucuna kadar gider, karşı uca atlar ve aynı yönde devam eder. **Atlama mesafesi (ör. 199 → 0) toplam harekete dahildir.** |
| LOOK | SCAN gibidir, ancak disk ucuna değil yalnızca o yöndeki son isteğe kadar gider. |

Not: SCAN ve C-SCAN, ters tarafta bekleyen istek yoksa uca gitmez; son istekte durur.

## Örnek sonuç

Girdi: kuyruk `98, 183, 37, 122, 14, 124, 65, 67`, başlangıç 53, disk 0–199, yön yukarı.

| Algoritma | Servis sırası | Toplam kafa hareketi | Ortalama arama mesafesi |
|---|---|---:|---:|
| FCFS | 98, 183, 37, 122, 14, 124, 65, 67 | 640 | 80,00 |
| SSTF | 65, 67, 37, 14, 98, 122, 124, 183 | 236 | 29,50 |
| SCAN | 65, 67, 98, 122, 124, 183, (199), 37, 14 | 331 | 41,38 |
| C-SCAN | 65, 67, 98, 122, 124, 183, (199 → 0), 14, 37 | 382 | 47,75 |
| LOOK | 65, 67, 98, 122, 124, 183, 37, 14 | 299 | 37,38 |

Parantez içindeki değerler istek değil, kafanın uğradığı disk uçlarıdır.
