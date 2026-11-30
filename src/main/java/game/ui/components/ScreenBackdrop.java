package game.ui.components;

import game.ui.ImageLoader;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Optional;

/**
 * 벽돌 배경(창을 가득 채우는 cover)을 깔고 그 위에 자식을 놓는 바탕 패널. 시작 화면과 같은 배경을 쓰는
 * 미니게임·불러오기·조작 방법 화면이 같이 쓴다. 같은 크기는 한 번만 만들어 두고 그릴 때마다 다시 줄이지 않는다.
 */
public class ScreenBackdrop extends JPanel {

    private static final long serialVersionUID = 1L;
    public static final String DEFAULT_FILE = "title/title_background.png";

    private final transient ImageLoader loader;
    private final String file;
    private transient BufferedImage cached;
    private int cachedW = -1;
    private int cachedH = -1;

    public ScreenBackdrop(ImageLoader loader, LayoutManager layout) {
        this(loader, DEFAULT_FILE, layout);
    }

    public ScreenBackdrop(ImageLoader loader, String file, LayoutManager layout) {
        super(layout);
        this.loader = loader;
        this.file = file;
        setOpaque(true);
        setBackground(Color.BLACK);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        BufferedImage bg = background(getWidth(), getHeight());
        if (bg != null) {
            g.drawImage(bg, 0, 0, null);
        }
    }

    private BufferedImage background(int w, int h) {
        if (w <= 0 || h <= 0 || loader == null) {
            return null;
        }
        if (cached != null && cachedW == w && cachedH == h) {
            return cached;
        }
        Optional<BufferedImage> src = loader.get(file);
        if (src.isEmpty()) {
            return null;
        }
        BufferedImage img = src.get();
        double scale = Math.max((double) w / img.getWidth(), (double) h / img.getHeight());
        int dw = (int) Math.ceil(img.getWidth() * scale);
        int dh = (int) Math.ceil(img.getHeight() * scale);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = out.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(img, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
        g2.dispose();
        cached = out;
        cachedW = w;
        cachedH = h;
        return out;
    }
}
