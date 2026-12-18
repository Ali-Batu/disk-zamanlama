import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Disk Kolu Zamanlama Simülatörü
 * FCFS, SSTF, SCAN, C-SCAN ve LOOK algoritmalarını (Silberschatz tanımları) simüle eder.
 *
 * Derleme : javac -d out src/DiskZamanlama.java
 * Çalıştır: java -cp out DiskZamanlama
 * Test    : java -cp out DiskZamanlama --test
 * Görüntü : java -cp out DiskZamanlama --screenshot ekran-goruntusu.png
 */
public class DiskZamanlama {

    // ------------------------------------------------------------------
    // Model
    // ------------------------------------------------------------------

    enum Algoritma {
        FCFS("FCFS", new Color(0x2563EB)),
        SSTF("SSTF", new Color(0x059669)),
        SCAN("SCAN", new Color(0xD97706)),
        CSCAN("C-SCAN", new Color(0x7C3AED)),
        LOOK("LOOK", new Color(0xDB2777));

        final String ad;
        final Color renk;

        Algoritma(String ad, Color renk) {
            this.ad = ad;
            this.renk = renk;
        }

        @Override
        public String toString() {
            return ad;
        }
    }

    /** Kafanın uğradığı tek bir nokta. */
    static final class Adim {
        final int silindir;
        final boolean istek;     // gerçek bir istek mi (yoksa disk ucu mu)
        final boolean atlamaIle; // bu noktaya atlama ile mi gelindi (C-SCAN dönüşü)

        Adim(int silindir, boolean istek, boolean atlamaIle) {
            this.silindir = silindir;
            this.istek = istek;
            this.atlamaIle = atlamaIle;
        }
    }

    static final class Sonuc {
        final Algoritma algoritma;
        final List<Adim> yol = new ArrayList<>(); // ilk eleman başlangıç konumu
        final List<Integer> servisSirasi = new ArrayList<>();
        int toplam;
        int istekSayisi;

        Sonuc(Algoritma a) {
            this.algoritma = a;
        }

        double ortalama() {
            return istekSayisi == 0 ? 0 : (double) toplam / istekSayisi;
        }

        void git(int silindir, boolean istek, boolean atlama) {
            int onceki = yol.get(yol.size() - 1).silindir;
            toplam += Math.abs(silindir - onceki);
            yol.add(new Adim(silindir, istek, atlama));
            if (istek) servisSirasi.add(silindir);
        }
    }

    /**
     * Algoritmayı çalıştırır.
     * @param yukari true ise kafa başlangıçta büyük silindir numaralarına doğru hareket eder
     * @param diskBoyutu silindir sayısı (silindirler 0..diskBoyutu-1)
     */
    static Sonuc hesapla(Algoritma alg, int[] istekler, int bas, int diskBoyutu, boolean yukari) {
        Sonuc s = new Sonuc(alg);
        s.istekSayisi = istekler.length;
        s.yol.add(new Adim(bas, false, false));
        int max = diskBoyutu - 1;

        switch (alg) {
            case FCFS:
                for (int r : istekler) s.git(r, true, false);
                break;

            case SSTF: {
                List<Integer> kalan = new ArrayList<>();
                for (int r : istekler) kalan.add(r);
                int konum = bas;
                while (!kalan.isEmpty()) {
                    int enIyi = 0;
                    for (int i = 1; i < kalan.size(); i++) {
                        int d = Math.abs(kalan.get(i) - konum);
                        int dEn = Math.abs(kalan.get(enIyi) - konum);
                        // eşitlikte listede önce gelen (daha eski) istek seçilir
                        if (d < dEn) enIyi = i;
                    }
                    konum = kalan.remove(enIyi);
                    s.git(konum, true, false);
                }
                break;
            }

            case SCAN:
            case CSCAN:
            case LOOK: {
                int[] sirali = istekler.clone();
                Arrays.sort(sirali);
                List<Integer> ust = new ArrayList<>();  // >= bas, artan
                List<Integer> alt = new ArrayList<>();  // <  bas, azalan
                for (int r : sirali) if (r >= bas) ust.add(r);
                for (int i = sirali.length - 1; i >= 0; i--) if (sirali[i] < bas) alt.add(sirali[i]);
                if (!yukari) {
                    // aşağı yönde: önce <= bas olanlar azalan, sonra > bas olanlar
                    ust.clear();
                    alt.clear();
                    for (int i = sirali.length - 1; i >= 0; i--) if (sirali[i] <= bas) ust.add(sirali[i]);
                    for (int r : sirali) if (r > bas) alt.add(r);
                }
                List<Integer> ilk = ust;    // hareket yönündeki istekler
                List<Integer> ikinci = alt; // ters taraftaki istekler (yakından uzağa)
                int uc = yukari ? max : 0;
                int karsiUc = yukari ? 0 : max;

                for (int r : ilk) s.git(r, true, false);
                if (ikinci.isEmpty()) break;

                if (alg == Algoritma.SCAN) {
                    if (s.yol.get(s.yol.size() - 1).silindir != uc) s.git(uc, false, false);
                    for (int r : ikinci) s.git(r, true, false);
                } else if (alg == Algoritma.LOOK) {
                    for (int r : ikinci) s.git(r, true, false);
                } else { // C-SCAN
                    if (s.yol.get(s.yol.size() - 1).silindir != uc) s.git(uc, false, false);
                    s.git(karsiUc, false, true); // atlama: mesafe toplama dahil
                    // aynı yönde devam: karşı uçtan başlayarak
                    List<Integer> devam = new ArrayList<>(ikinci);
                    java.util.Collections.reverse(devam);
                    for (int r : devam) s.git(r, true, false);
                }
                break;
            }
        }
        return s;
    }

    // ------------------------------------------------------------------
    // Test modu
    // ------------------------------------------------------------------

    static final int[] VARSAYILAN_ISTEK = {98, 183, 37, 122, 14, 124, 65, 67};
    static final int VARSAYILAN_BAS = 53;
    static final int VARSAYILAN_BOYUT = 200;

    static int testCalistir() {
        int[][] beklenen = {{640}, {236}, {331}, {382}, {299}};
        Algoritma[] sira = {Algoritma.FCFS, Algoritma.SSTF, Algoritma.SCAN, Algoritma.CSCAN, Algoritma.LOOK};
        boolean hepsi = true;
        System.out.println("Girdi: istekler=" + Arrays.toString(VARSAYILAN_ISTEK)
                + " baslangic=" + VARSAYILAN_BAS + " disk=0-" + (VARSAYILAN_BOYUT - 1) + " yon=yukari");
        for (int i = 0; i < sira.length; i++) {
            Sonuc s = hesapla(sira[i], VARSAYILAN_ISTEK, VARSAYILAN_BAS, VARSAYILAN_BOYUT, true);
            boolean ok = s.toplam == beklenen[i][0];
            hepsi &= ok;
            StringBuilder yol = new StringBuilder();
            for (Adim a : s.yol) {
                if (yol.length() > 0) yol.append(a.atlamaIle ? " ~> " : " -> ");
                yol.append(a.silindir);
            }
            System.out.printf("%-7s toplam=%4d  beklenen=%4d  %s  | yol: %s%n",
                    sira[i].ad, s.toplam, beklenen[i][0], ok ? "TAMAM" : "HATA ", yol);
        }
        System.out.println(hepsi ? "SONUC: tum testler gecti" : "SONUC: test basarisiz");
        return hepsi ? 0 : 1;
    }

    // ------------------------------------------------------------------
    // Görünüm sabitleri
    // ------------------------------------------------------------------

    static final Color ZEMIN = new Color(0xF3F4F6);
    static final Color KART = Color.WHITE;
    static final Color CIZGI = new Color(0xE2E5EA);
    static final Color YAZI = new Color(0x1F2933);
    static final Color SOLUK = new Color(0x6B7280);
    static final Color VURGU = new Color(0x111827);
    static final String YAZI_TIPI = "Segoe UI";
    /** Servis sırasında C-SCAN atlaması; Segoe UI'ın çizebildiği karakterlerle yazılır. */
    static final String ATLAMA_OKU = "  » atlama »  ";

    static Font font(int stil, float boyut) {
        return new Font(YAZI_TIPI, stil, Math.round(boyut));
    }

    static JPanel kart() {
        JPanel p = new JPanel();
        p.setBackground(KART);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CIZGI, 1),
                new EmptyBorder(12, 14, 12, 14)));
        return p;
    }

    static JLabel baslik(String t) {
        JLabel l = new JLabel(t);
        l.setFont(font(Font.BOLD, 14));
        l.setForeground(VURGU);
        return l;
    }

    static void antialias(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    // ------------------------------------------------------------------
    // Kafa hareketi grafiği
    // ------------------------------------------------------------------

    static final class HareketPaneli extends JPanel {
        private Sonuc sonuc;
        private int diskBoyutu = VARSAYILAN_BOYUT;
        private int[] istekler = VARSAYILAN_ISTEK;
        private double ilerleme; // çizilmiş segment sayısı (kesirli)
        private final Timer zamanlayici;

        HareketPaneli() {
            setBackground(KART);
            zamanlayici = new Timer(16, e -> {
                if (sonuc == null) return;
                int seg = sonuc.yol.size() - 1;
                ilerleme = Math.min(seg, ilerleme + 0.06);
                if (ilerleme >= seg) ((Timer) e.getSource()).stop();
                repaint();
            });
        }

        void goster(Sonuc s, int[] istekler, int diskBoyutu, boolean animasyon) {
            this.sonuc = s;
            this.istekler = istekler;
            this.diskBoyutu = diskBoyutu;
            zamanlayici.stop();
            if (animasyon) {
                ilerleme = 0;
                zamanlayici.start();
            } else {
                ilerleme = s.yol.size() - 1;
            }
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (sonuc == null) return;
            Graphics2D g = (Graphics2D) g0.create();
            antialias(g);

            int sol = 34, sag = 70, ust = 40, alt = 14;
            int w = getWidth() - sol - sag;
            int max = diskBoyutu - 1;
            int n = sonuc.yol.size();
            double satir = Math.max(14, Math.min(34, (getHeight() - ust - alt - 10) / Math.max(1, n - 1 + 1)));
            // Çok istek varsa son nokta panelin altından taşmasın: satır aralığını panele sığdır.
            double sigan = (getHeight() - ust - 18 - alt + 4) / (double) Math.max(1, n - 1);
            if (n > 1 && satir > sigan) satir = Math.max(1, sigan);
            // Satırlar sıkışınca etiketler üst üste binmesin: yalnız her k. noktaya etiket yaz.
            int etiketAraligi = (int) Math.ceil(14 / satir);
            double yaricap = Math.min(5, Math.max(2, satir * 0.4));

            // eksen
            g.setColor(CIZGI);
            g.setStroke(new BasicStroke(1f));
            g.drawLine(sol, ust, sol + w, ust);
            g.setFont(font(Font.PLAIN, 12));
            FontMetrics fm = g.getFontMetrics();
            int adim = tikAdimi(max, w);
            for (int c = 0; c <= max; c += adim) {
                if (max - c < adim * 0.45 && c != 0) continue; // sona çok yakın tiki atla
                tik(g, fm, c, x(c, sol, w, max), ust, true);
            }
            tik(g, fm, max, x(max, sol, w, max), ust, true);

            // isteklerin eksen üzerindeki işaretleri
            g.setColor(new Color(0x9CA3AF));
            for (int r : istekler) {
                int xr = x(r, sol, w, max);
                g.fillPolygon(new int[]{xr - 3, xr + 3, xr}, new int[]{ust + 2, ust + 2, ust + 7}, 3);
            }

            // dikey kılavuz çizgileri
            g.setColor(new Color(0xF1F2F4));
            int altY = (int) Math.round(ust + 12 + (n - 1) * satir);
            for (int c = 0; c <= max; c += adim) {
                int xc = x(c, sol, w, max);
                g.drawLine(xc, ust + 9, xc, altY);
            }

            Color renk = sonuc.algoritma.renk;
            int tam = (int) Math.floor(ilerleme);
            double kesir = ilerleme - tam;

            // segmentler
            for (int i = 0; i < n - 1 && i <= tam; i++) {
                Adim a = sonuc.yol.get(i), b = sonuc.yol.get(i + 1);
                double x1 = x(a.silindir, sol, w, max), y1 = y(i, ust, satir);
                double x2 = x(b.silindir, sol, w, max), y2 = y(i + 1, ust, satir);
                double t = (i < tam) ? 1.0 : kesir;
                if (t <= 0) break;
                double xe = x1 + (x2 - x1) * t, ye = y1 + (y2 - y1) * t;
                if (b.atlamaIle) {
                    g.setColor(new Color(0x9CA3AF));
                    g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                            1f, new float[]{5f, 5f}, 0f));
                } else {
                    g.setColor(renk);
                    g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                }
                g.draw(new Line2D.Double(x1, y1, xe, ye));
            }

            // noktalar ve etiketler
            g.setStroke(new BasicStroke(2f));
            int gorunen = Math.min(n - 1, tam + (kesir > 0.999 ? 1 : 0));
            if (tam >= n - 1) gorunen = n - 1;
            for (int i = 0; i <= gorunen; i++) {
                Adim a = sonuc.yol.get(i);
                double xp = x(a.silindir, sol, w, max), yp = y(i, ust, satir);
                double r = yaricap;
                Ellipse2D daire = new Ellipse2D.Double(xp - r, yp - r, 2 * r, 2 * r);
                if (i == 0) {
                    g.setColor(VURGU);
                    g.fill(daire);
                } else if (a.istek) {
                    g.setColor(renk);
                    g.fill(daire);
                } else {
                    g.setColor(KART);
                    g.fill(daire);
                    g.setColor(new Color(0x6B7280));
                    g.draw(daire);
                }
                if (i != 0 && i != n - 1 && i % etiketAraligi != 0) continue;
                String et = String.valueOf(a.silindir);
                if (i == 0) et = et + "  başlangıç";
                else if (!a.istek) et = et + "  uç";
                g.setFont(font(i == 0 || a.istek ? Font.BOLD : Font.PLAIN, 12));
                FontMetrics f2 = g.getFontMetrics();
                int tw = f2.stringWidth(et);
                // etiketi gelen çizginin karşı tarafına koy
                boolean sagaKoy;
                if (i == 0) sagaKoy = true;
                else sagaKoy = sonuc.yol.get(i - 1).silindir > a.silindir ? false : true;
                if (sagaKoy && xp + 9 + tw > getWidth() - 4) sagaKoy = false;
                if (!sagaKoy && xp - 9 - tw < 4) sagaKoy = true;
                int lx = (int) (sagaKoy ? xp + 9 : xp - 9 - tw);
                int ly = (int) yp + f2.getAscent() / 2 - 1;
                g.setColor(new Color(255, 255, 255, 220));
                g.fillRect(lx - 2, ly - f2.getAscent() + 1, tw + 4, f2.getAscent() + 1);
                g.setColor(i == 0 ? VURGU : (a.istek ? YAZI : SOLUK));
                g.drawString(et, lx, ly);
            }
            g.dispose();
        }

        private static int tikAdimi(int max, int w) {
            int[] adaylar = {1, 2, 5, 10, 20, 25, 50, 100, 200, 250, 500, 1000, 2000, 5000};
            for (int a : adaylar) if ((double) w / (max / (double) a) >= 48) return a;
            return 10000;
        }

        private static void tik(Graphics2D g, FontMetrics fm, int c, int xc, int ust, boolean etiket) {
            g.setColor(new Color(0xC9CDD3));
            g.drawLine(xc, ust - 4, xc, ust);
            if (etiket) {
                String s = String.valueOf(c);
                g.setColor(SOLUK);
                g.drawString(s, xc - fm.stringWidth(s) / 2, ust - 8);
            }
        }

        private static int x(int c, int sol, int w, int max) {
            return sol + (int) Math.round((double) c / max * w);
        }

        private static double y(int i, int ust, double satir) {
            return ust + 18 + i * satir;
        }
    }

    // ------------------------------------------------------------------
    // Karşılaştırma çubuk grafiği
    // ------------------------------------------------------------------

    static final class CubukPaneli extends JPanel {
        private List<Sonuc> sonuclar = new ArrayList<>();

        CubukPaneli() {
            setBackground(KART);
        }

        void goster(List<Sonuc> s) {
            this.sonuclar = s;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (sonuclar.isEmpty()) return;
            Graphics2D g = (Graphics2D) g0.create();
            antialias(g);
            int enKucuk = Integer.MAX_VALUE, enBuyuk = 1;
            for (Sonuc s : sonuclar) {
                enKucuk = Math.min(enKucuk, s.toplam);
                enBuyuk = Math.max(enBuyuk, s.toplam);
            }
            int etiketW = 62, degerW = 92;
            int n = sonuclar.size();
            int satir = Math.max(18, (getHeight() - 4) / n);
            int cubukH = Math.min(18, satir - 8);
            int w = getWidth() - etiketW - degerW;
            for (int i = 0; i < n; i++) {
                Sonuc s = sonuclar.get(i);
                boolean enIyi = s.toplam == enKucuk;
                int yMerkez = 2 + i * satir + satir / 2;
                g.setFont(font(enIyi ? Font.BOLD : Font.PLAIN, 13));
                FontMetrics fm = g.getFontMetrics();
                g.setColor(YAZI);
                g.drawString(s.algoritma.ad, 0, yMerkez + fm.getAscent() / 2 - 2);
                g.setColor(new Color(0xF1F2F4));
                g.fillRoundRect(etiketW, yMerkez - cubukH / 2, w, cubukH, 6, 6);
                int bw = Math.max(4, (int) Math.round((double) s.toplam / enBuyuk * w));
                Color c = s.algoritma.renk;
                g.setColor(enIyi ? c : new Color(c.getRed(), c.getGreen(), c.getBlue(), 150));
                g.fillRoundRect(etiketW, yMerkez - cubukH / 2, bw, cubukH, 6, 6);
                String deger = String.valueOf(s.toplam);
                g.setColor(YAZI);
                int dx = etiketW + bw + 8;
                g.drawString(deger, dx, yMerkez + fm.getAscent() / 2 - 2);
                if (enIyi) {
                    int rx = dx + fm.stringWidth(deger) + 8;
                    g.setFont(font(Font.BOLD, 11));
                    FontMetrics f2 = g.getFontMetrics();
                    String rozet = "EN İYİ";
                    int rw = f2.stringWidth(rozet) + 12;
                    g.setColor(new Color(0xDCFCE7));
                    g.fillRoundRect(rx, yMerkez - 9, rw, 18, 9, 9);
                    g.setColor(new Color(0x166534));
                    g.drawString(rozet, rx + 6, yMerkez + f2.getAscent() / 2 - 2);
                }
            }
            g.dispose();
        }
    }

    // ------------------------------------------------------------------
    // Ana pencere içeriği
    // ------------------------------------------------------------------

    static final class AnaPanel extends JPanel {
        final JTextField istekAlani = new JTextField("98, 183, 37, 122, 14, 124, 65, 67");
        final JSpinner basAlani = new JSpinner(new SpinnerNumberModel(53, 0, 100000, 1));
        final JSpinner boyutAlani = new JSpinner(new SpinnerNumberModel(200, 2, 100000, 1));
        final JRadioButton yukariSec = new JRadioButton("Yukarı (büyük silindire)", true);
        final JRadioButton asagiSec = new JRadioButton("Aşağı (küçük silindire)");
        final JComboBox<Algoritma> algSec = new JComboBox<>(Algoritma.values());

        final HareketPaneli hareket = new HareketPaneli();
        final CubukPaneli cubuk = new CubukPaneli();
        final DefaultTableModel tabloModel = new DefaultTableModel(
                new Object[]{"Algoritma", "Toplam hareket", "Ortalama arama"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        final JTable tablo = new JTable(tabloModel);

        final JLabel grafikBaslik = baslik("Kafa hareketi");
        final JLabel toplamDeger = new JLabel("-");
        final JLabel ortalamaDeger = new JLabel("-");
        final JLabel istekDeger = new JLabel("-");
        final JLabel siraDeger = new JLabel("-");
        final JLabel notEtiketi = new JLabel(" ");
        int enIyiSatir = -1;

        AnaPanel() {
            super(new BorderLayout(14, 0));
            setBackground(ZEMIN);
            setBorder(new EmptyBorder(14, 14, 14, 14));
            add(solPanel(), BorderLayout.WEST);
            add(sagPanel(), BorderLayout.CENTER);
        }

        private JPanel solPanel() {
            JPanel k = kart();
            k.setLayout(new BoxLayout(k, BoxLayout.Y_AXIS));
            k.setPreferredSize(new Dimension(280, 10));

            JLabel uyg = new JLabel("Disk Kolu Zamanlama");
            uyg.setFont(font(Font.BOLD, 18));
            uyg.setForeground(VURGU);
            JLabel alt = new JLabel("İşletim Sistemleri simülatörü");
            alt.setFont(font(Font.PLAIN, 13));
            alt.setForeground(SOLUK);
            ekle(k, uyg, 2);
            ekle(k, alt, 18);

            ekle(k, alanEtiketi("İstek kuyruğu (virgülle)"), 5);
            ekle(k, istekAlani, 12);
            ekle(k, alanEtiketi("Başlangıç kafa konumu"), 5);
            ekle(k, basAlani, 12);
            ekle(k, alanEtiketi("Disk boyutu (silindir sayısı)"), 5);
            ekle(k, boyutAlani, 12);

            ekle(k, alanEtiketi("Başlangıç yönü"), 3);
            ButtonGroup bg = new ButtonGroup();
            bg.add(yukariSec);
            bg.add(asagiSec);
            for (JRadioButton r : new JRadioButton[]{yukariSec, asagiSec}) {
                r.setOpaque(false);
                r.setFont(font(Font.PLAIN, 13));
                r.setForeground(YAZI);
            }
            ekle(k, yukariSec, 0);
            ekle(k, asagiSec, 12);

            ekle(k, alanEtiketi("Algoritma"), 5);
            algSec.setSelectedItem(Algoritma.SCAN);
            ekle(k, algSec, 18);

            JButton simule = dugme("Simüle Et", true);
            JButton karsilastir = dugme("Tümünü Karşılaştır", false);
            simule.addActionListener(e -> simuleEt(true));
            karsilastir.addActionListener(e -> karsilastir());
            ekle(k, simule, 8);
            ekle(k, karsilastir, 16);

            JTextArea bilgi = new JTextArea(
                    "SCAN disk ucuna kadar gider, sonra döner.\n"
                            + "C-SCAN uca gider, karşı uca atlar; atlama mesafesi toplama dahildir.\n"
                            + "LOOK yalnız son isteğe kadar gider.");
            bilgi.setEditable(false);
            bilgi.setFocusable(false);
            bilgi.setLineWrap(true);
            bilgi.setWrapStyleWord(true);
            bilgi.setOpaque(false);
            bilgi.setFont(font(Font.PLAIN, 12));
            bilgi.setForeground(SOLUK);
            ekle(k, bilgi, 0);
            k.add(Box.createVerticalGlue());

            for (JComponent c : new JComponent[]{istekAlani, basAlani, boyutAlani, algSec}) {
                c.setFont(font(Font.PLAIN, 14));
                c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
                c.setPreferredSize(new Dimension(240, 30));
            }
            return k;
        }

        private JPanel sagPanel() {
            JPanel sag = new JPanel(new BorderLayout(0, 12));
            sag.setOpaque(false);

            // sonuç kartı
            JPanel sonucKart = kart();
            sonucKart.setLayout(new BorderLayout(0, 8));
            JPanel ozet = new JPanel(new GridLayout(1, 3, 12, 0));
            ozet.setOpaque(false);
            ozet.add(metrik("Toplam kafa hareketi", toplamDeger, "silindir"));
            ozet.add(metrik("Ortalama arama mesafesi", ortalamaDeger, "silindir / istek"));
            ozet.add(metrik("İstek sayısı", istekDeger, ""));
            sonucKart.add(ozet, BorderLayout.NORTH);
            JPanel siraP = new JPanel(new BorderLayout(8, 2));
            siraP.setOpaque(false);
            JLabel sl = new JLabel("Servis sırası");
            sl.setFont(font(Font.BOLD, 13));
            sl.setForeground(SOLUK);
            siraDeger.setFont(font(Font.PLAIN, 13));
            siraDeger.setForeground(YAZI);
            notEtiketi.setFont(font(Font.PLAIN, 12));
            notEtiketi.setForeground(new Color(0x6D28D9));
            siraP.add(sl, BorderLayout.WEST);
            siraP.add(siraDeger, BorderLayout.CENTER);
            siraP.add(notEtiketi, BorderLayout.SOUTH);
            sonucKart.add(siraP, BorderLayout.CENTER);

            // grafik kartı
            JPanel grafikKart = kart();
            grafikKart.setLayout(new BorderLayout(0, 4));
            JPanel gb = new JPanel(new BorderLayout());
            gb.setOpaque(false);
            gb.add(grafikBaslik, BorderLayout.WEST);
            JLabel lejant = new JLabel("● başlangıç   ● istek   ○ disk ucu   - - - atlama");
            lejant.setFont(font(Font.PLAIN, 12));
            lejant.setForeground(SOLUK);
            gb.add(lejant, BorderLayout.EAST);
            grafikKart.add(gb, BorderLayout.NORTH);
            grafikKart.add(hareket, BorderLayout.CENTER);

            // karşılaştırma kartı
            JPanel karsKart = kart();
            karsKart.setLayout(new BorderLayout(0, 8));
            karsKart.add(baslik("Karşılaştırma: toplam kafa hareketi"), BorderLayout.NORTH);
            JPanel icerik = new JPanel(new GridLayout(1, 2, 16, 0));
            icerik.setOpaque(false);
            icerik.add(cubuk);
            tabloAyarla();
            JScrollPane sp = new JScrollPane(tablo,
                    ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                    ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            sp.setBorder(BorderFactory.createLineBorder(CIZGI));
            sp.getViewport().setBackground(KART);
            icerik.add(sp);
            karsKart.add(icerik, BorderLayout.CENTER);
            karsKart.setPreferredSize(new Dimension(10, 228));

            JPanel ustBlok = new JPanel(new BorderLayout(0, 12));
            ustBlok.setOpaque(false);
            ustBlok.add(sonucKart, BorderLayout.NORTH);
            ustBlok.add(grafikKart, BorderLayout.CENTER);
            sag.add(ustBlok, BorderLayout.CENTER);
            sag.add(karsKart, BorderLayout.SOUTH);
            return sag;
        }

        private void tabloAyarla() {
            tablo.setFont(font(Font.PLAIN, 13));
            tablo.setRowHeight(25);
            tablo.setShowVerticalLines(false);
            tablo.setGridColor(new Color(0xEEF0F2));
            tablo.setFocusable(false);
            tablo.setRowSelectionAllowed(false);
            tablo.getTableHeader().setFont(font(Font.BOLD, 12));
            tablo.getTableHeader().setReorderingAllowed(false);
            tablo.getTableHeader().setBackground(new Color(0xF8F9FA));
            tablo.getTableHeader().setForeground(SOLUK);
            DefaultTableCellRenderer r = new DefaultTableCellRenderer() {
                @Override
                public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                               boolean foc, int row, int col) {
                    super.getTableCellRendererComponent(t, v, false, false, row, col);
                    boolean iyi = row == enIyiSatir;
                    setFont(font(iyi ? Font.BOLD : Font.PLAIN, 13));
                    setBackground(iyi ? new Color(0xF0FDF4) : KART);
                    setForeground(YAZI);
                    setBorder(new EmptyBorder(0, 10, 0, 10));
                    setHorizontalAlignment(col == 0 ? LEFT : RIGHT);
                    if (col == 0 && v != null) {
                        Algoritma a = null;
                        for (Algoritma x : Algoritma.values()) if (x.ad.equals(v)) a = x;
                        Color c = a == null ? SOLUK : a.renk;
                        String hex = String.format("#%06X", c.getRGB() & 0xFFFFFF);
                        setText("<html><span style='color:" + hex + "'>&#9632;</span>&nbsp;" + v
                                + (iyi ? "&nbsp;&nbsp;<span style='color:#166534;font-size:9px'>EN İYİ</span>" : "")
                                + "</html>");
                    }
                    return this;
                }
            };
            for (int i = 0; i < 3; i++) tablo.getColumnModel().getColumn(i).setCellRenderer(r);
        }

        private static JPanel metrik(String ad, JLabel deger, String birim) {
            JPanel p = new JPanel();
            p.setOpaque(false);
            p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
            JLabel a = new JLabel(ad);
            a.setFont(font(Font.PLAIN, 12));
            a.setForeground(SOLUK);
            deger.setFont(font(Font.BOLD, 22));
            deger.setForeground(VURGU);
            JLabel b = new JLabel(birim.isEmpty() ? " " : birim);
            b.setFont(font(Font.PLAIN, 11));
            b.setForeground(SOLUK);
            p.add(a);
            p.add(deger);
            p.add(b);
            return p;
        }

        private static JLabel alanEtiketi(String t) {
            JLabel l = new JLabel(t);
            l.setFont(font(Font.BOLD, 13));
            l.setForeground(YAZI);
            return l;
        }

        private static JButton dugme(String t, boolean birincil) {
            JButton b = new JButton(t) {
                @Override
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    antialias(g);
                    Color z = birincil ? new Color(0x111827) : KART;
                    if (getModel().isPressed()) z = birincil ? new Color(0x374151) : new Color(0xE5E7EB);
                    else if (getModel().isRollover()) z = birincil ? new Color(0x1F2937) : new Color(0xF3F4F6);
                    g.setColor(z);
                    g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                    if (!birincil) {
                        g.setColor(new Color(0xCBD0D6));
                        g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                    }
                    g.setFont(getFont());
                    FontMetrics fm = g.getFontMetrics();
                    g.setColor(birincil ? Color.WHITE : VURGU);
                    g.drawString(getText(), (getWidth() - fm.stringWidth(getText())) / 2,
                            (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                    g.dispose();
                }
            };
            b.setFont(font(Font.BOLD, 14));
            b.setContentAreaFilled(false);
            b.setBorderPainted(false);
            b.setFocusPainted(false);
            b.setRolloverEnabled(true);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            b.setPreferredSize(new Dimension(240, 36));
            return b;
        }

        private static void ekle(JPanel p, JComponent c, int bosluk) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            p.add(c);
            if (bosluk > 0) p.add(Box.createVerticalStrut(bosluk));
        }

        /** Girdileri okur; hata varsa mesaj gösterir ve null döner. */
        private Object[] girdiler() {
            int boyut = (Integer) boyutAlani.getValue();
            int bas = (Integer) basAlani.getValue();
            String metin = istekAlani.getText().trim();
            List<Integer> l = new ArrayList<>();
            for (String p : metin.split("[,;\\s]+")) {
                if (p.isEmpty()) continue;
                try {
                    l.add(Integer.parseInt(p.trim()));
                } catch (NumberFormatException ex) {
                    if (p.trim().matches("[+-]?\\d+")) {
                        // sayı ama int sınırını aşıyor: disk aralığı dışında
                        hata("İstek " + p.trim() + " çok büyük; disk aralığının dışında (0–" + (boyut - 1) + ").");
                    } else {
                        hata("İstek kuyruğunda sayı olmayan bir değer var: " + ex.getMessage());
                    }
                    return null;
                }
            }
            if (l.isEmpty()) {
                hata("En az bir istek girin.");
                return null;
            }
            for (int r : l) {
                if (r < 0 || r >= boyut) {
                    hata("İstek " + r + " disk aralığının dışında (0–" + (boyut - 1) + ").");
                    return null;
                }
            }
            if (bas < 0 || bas >= boyut) {
                hata("Başlangıç konumu disk aralığının dışında (0–" + (boyut - 1) + ").");
                return null;
            }
            int[] dizi = l.stream().mapToInt(Integer::intValue).toArray();
            return new Object[]{dizi, bas, boyut, yukariSec.isSelected()};
        }

        private void hata(String m) {
            if (isShowing()) JOptionPane.showMessageDialog(this, m, "Geçersiz girdi", JOptionPane.WARNING_MESSAGE);
            else System.err.println(m);
        }

        void simuleEt(boolean animasyon) {
            Object[] g = girdiler();
            if (g == null) return;
            int[] ist = (int[]) g[0];
            Algoritma a = (Algoritma) algSec.getSelectedItem();
            Sonuc s = hesapla(a, ist, (Integer) g[1], (Integer) g[2], (Boolean) g[3]);
            toplamDeger.setText(String.valueOf(s.toplam));
            toplamDeger.setForeground(a.renk);
            ortalamaDeger.setText(String.format("%.2f", s.ortalama()));
            istekDeger.setText(String.valueOf(s.istekSayisi));
            StringBuilder sb = new StringBuilder();
            for (Adim ad : s.yol) {
                if (sb.length() > 0) sb.append(ad.atlamaIle ? ATLAMA_OKU : "  →  ");
                sb.append(ad.istek || sb.length() == 0 ? String.valueOf(ad.silindir) : "(" + ad.silindir + ")");
            }
            siraDeger.setText(sb.toString());
            siraDeger.setToolTipText(sb.toString());
            boolean atlamaVar = s.yol.stream().anyMatch(x -> x.atlamaIle);
            notEtiketi.setText(a == Algoritma.CSCAN
                    ? (atlamaVar ? "Not: C-SCAN'de karşı uca atlama mesafesi toplam harekete dahildir. Parantezli değerler disk ucudur."
                    : "Not: C-SCAN'de atlama mesafesi toplam harekete dahildir (bu girdide atlama gerekmedi).")
                    : (a == Algoritma.SCAN ? "Not: Parantezli değer, SCAN'in döndüğü disk ucudur." : " "));
            grafikBaslik.setText("Kafa hareketi: " + a.ad + "  (" + ((Boolean) g[3] ? "yukarı" : "aşağı") + ")");
            hareket.goster(s, ist, (Integer) g[2], animasyon);
        }

        void karsilastir() {
            Object[] g = girdiler();
            if (g == null) return;
            List<Sonuc> l = new ArrayList<>();
            for (Algoritma a : Algoritma.values())
                l.add(hesapla(a, (int[]) g[0], (Integer) g[1], (Integer) g[2], (Boolean) g[3]));
            int enKucuk = l.stream().mapToInt(x -> x.toplam).min().orElse(0);
            tabloModel.setRowCount(0);
            enIyiSatir = -1;
            for (int i = 0; i < l.size(); i++) {
                Sonuc s = l.get(i);
                if (s.toplam == enKucuk && enIyiSatir < 0) enIyiSatir = i;
                tabloModel.addRow(new Object[]{s.algoritma.ad, s.toplam, String.format("%.2f", s.ortalama())});
            }
            cubuk.goster(l);
        }
    }

    // ------------------------------------------------------------------
    // Giriş noktası
    // ------------------------------------------------------------------

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--test")) {
            System.exit(testCalistir());
        }
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // varsayılan görünümle devam
        }

        if (args.length > 0 && args[0].equals("--screenshot")) {
            String yol = args.length > 1 ? args[1] : "ekran-goruntusu.png";
            final File hedef = new File(yol);
            final Exception[] hataTut = new Exception[1];
            SwingUtilities.invokeAndWait(() -> {
                try {
                    JFrame f = new JFrame("Disk Kolu Zamanlama Simülatörü");
                    AnaPanel p = new AnaPanel();
                    f.setContentPane(p);
                    f.pack(); // pencere gösterilmeden yerleşim yapılır
                    f.setSize(1100, 720);
                    f.validate();
                    p.simuleEt(false); // animasyon bitmiş hali
                    p.karsilastir();
                    p.validate();
                    Dimension d = p.getSize();
                    BufferedImage img = new BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = img.createGraphics();
                    antialias(g);
                    p.printAll(g);
                    g.dispose();
                    ImageIO.write(img, "png", hedef);
                    f.dispose();
                } catch (Exception ex) {
                    hataTut[0] = ex;
                }
            });
            if (hataTut[0] != null) throw hataTut[0];
            System.out.println("Ekran goruntusu kaydedildi: " + hedef.getAbsolutePath());
            System.exit(0);
        }

        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Disk Kolu Zamanlama Simülatörü");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            AnaPanel p = new AnaPanel();
            f.setContentPane(p);
            f.setSize(1100, 720);
            f.setMinimumSize(new Dimension(960, 640));
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            p.karsilastir();
            p.simuleEt(true);
        });
    }
}
