package game.ui.components;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Optional;

import javax.swing.JComponent;

/**
 * 석판(stone_panel.png)을 칸 크기에 맞춰 보여 주는 컴포넌트. 모서리는 비율을 지키고 가장자리와 가운데만 늘리는
 * 9분할(9-slice)이라서 가로로 긴 상단 바에 써도 테두리 굵기가 변하지 않는다. 같은 크기는 한 번만 만들어 기억한다.
 */
public class StonePanel extends JComponent {

    private static final long serialVersionUID = 1L;

    /** 원본(813×289)에서 테두리로 보는 두께 */
    private static final int SRC_EDGE = 18;
    /** 원본에서 테두리 안쪽에 있는 어두운 음영 띠의 두께(px): 반복 타일에는 쓰지 않는다 */
    private static final int INNER_SHADE = 20;
    /** 화면 1280×720 기준 테두리 표시 두께(px) */
    private static final double EDGE_DESIGN = 5.0;

    private final transient SketchAssets assets;
    private final String file;
    private transient BufferedImage cache;
    private int cacheW = -1;
    private int cacheH = -1;

    public StonePanel(SketchAssets assets) {
        this(assets, SketchAssets.STONE_PANEL);
    }

    public StonePanel(SketchAssets assets, String file) {
        this.assets = assets;
        this.file = file;
        setOpaque(false);
        setFocusable(false);
    }

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        BufferedImage img = build(w, h);
        if (img != null) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.drawImage(img, 0, 0, null);
            g2.dispose();
        }
    }

    private BufferedImage build(int w, int h) {
        if (cache != null && cacheW == w && cacheH == h) {
            return cache;
        }
        Optional<BufferedImage> loaded = assets.loader().get(file);
        if (loaded.isEmpty()) {
            return null;
        }
        BufferedImage src = loaded.get();
        double scale = SketchLayout.scaleFor(getParentWidth(), getParentHeight());
        int de = (int) Math.round(Math.max(2.0, EDGE_DESIGN * scale));
        BufferedImage out = nineSlice(src, w, h, de);
        cache = out;
        cacheW = w;
        cacheH = h;
        return out;
    }

    /** 석판 원본을 9분할해 w×h로 만든다 (테두리 두께 de px). 컴포넌트가 아닌 곳에서 직접 그릴 때도 쓴다. */
    public static BufferedImage nineSlice(BufferedImage src, int w, int h, int de) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        int se = Math.min(SRC_EDGE, Math.min(sw, sh) / 3);
        de = Math.max(1, Math.min(de, Math.min(w, h) / 3));

        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        int[] sx = {0, se, sw - se, sw};
        int[] sy = {0, se, sh - se, sh};
        int[] dx = {0, de, w - de, w};
        int[] dy = {0, de, h - de, h};
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int pw = dx[col + 1] - dx[col];
                int ph = dy[row + 1] - dy[row];
                if (pw <= 0 || ph <= 0) {
                    continue;
                }
                BufferedImage piece = src.getSubimage(sx[col], sy[row], sx[col + 1] - sx[col], sy[row + 1] - sy[row]);
                g2.drawImage(SketchAssets.scale(piece, pw, ph), dx[col], dy[row], null);
            }
        }
        g2.dispose();
        return out;
    }

    /**
     * 9분할이지만 가운데·가장자리를 늘리지 않고 원본 비율(테두리 두께 de ÷ 원본 테두리 = 배율) 그대로 반복해 채운다.
     * 반복할 때 한 칸씩 좌우·상하로 뒤집어 이어 붙여 이음새가 보이지 않게 한다. 한쪽 방향으로 매우 긴 모양(예: 세로로 긴 사이드 메뉴)에서
     * 질감이 한 방향으로 늘어나 왜곡되는 것을 막는다. 모서리는 배율만 맞춰 그대로 쓴다.
     */
    public static BufferedImage nineSliceTiled(BufferedImage src, int w, int h, int de) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        int se = Math.min(SRC_EDGE, Math.min(sw, sh) / 3);
        de = Math.max(1, Math.min(de, Math.min(w, h) / 3));
        double k = (double) de / se;
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        int cw = sw - se * 2;
        int ch = sh - se * 2;
        // 가운데: 원본 가운데에서 가장자리의 어두운 음영 띠(테두리 안쪽 약 16px)를 뺀 안쪽 질감만 k 배율로 줄여 거울 타일링
        int inset = Math.min(INNER_SHADE, Math.min(cw, ch) / 4);
        tile(g2, scaleBy(src.getSubimage(se + inset, se + inset, cw - inset * 2, ch - inset * 2), k), de, de, w - de * 2, h - de * 2);
        // 가장자리 띠 (위·아래는 가로로, 왼쪽·오른쪽은 세로로 반복)
        tile(g2, scaleBy(src.getSubimage(se, 0, cw, se), k, de), de, 0, w - de * 2, de);
        tile(g2, scaleBy(src.getSubimage(se, sh - se, cw, se), k, de), de, h - de, w - de * 2, de);
        tile(g2, scaleBy(src.getSubimage(0, se, se, ch), k, de, true), 0, de, de, h - de * 2);
        tile(g2, scaleBy(src.getSubimage(sw - se, se, se, ch), k, de, true), w - de, de, de, h - de * 2);
        // 모서리 (배율만 맞춘다)
        g2.drawImage(SketchAssets.scale(src.getSubimage(0, 0, se, se), de, de), 0, 0, null);
        g2.drawImage(SketchAssets.scale(src.getSubimage(sw - se, 0, se, se), de, de), w - de, 0, null);
        g2.drawImage(SketchAssets.scale(src.getSubimage(0, sh - se, se, se), de, de), 0, h - de, null);
        g2.drawImage(SketchAssets.scale(src.getSubimage(sw - se, sh - se, se, se), de, de), w - de, h - de, null);
        g2.dispose();
        return out;
    }

    private static BufferedImage scaleBy(BufferedImage piece, double k) {
        return SketchAssets.scale(piece, Math.max(1, (int) Math.round(piece.getWidth() * k)),
                Math.max(1, (int) Math.round(piece.getHeight() * k)));
    }

    /** 띠 조각의 두께 방향을 정확히 de 픽셀로 맞추고 길이 방향은 k 배율로 줄인다. vertical이면 왼쪽·오른쪽 띠(가로가 두께). */
    private static BufferedImage scaleBy(BufferedImage piece, double k, int de) {
        return SketchAssets.scale(piece, Math.max(1, (int) Math.round(piece.getWidth() * k)), de);
    }

    private static BufferedImage scaleBy(BufferedImage piece, double k, int de, boolean vertical) {
        return SketchAssets.scale(piece, de, Math.max(1, (int) Math.round(piece.getHeight() * k)));
    }

    /** (x, y, w, h) 영역을 타일로 채운다. 이웃한 칸은 뒤집어 그려 경계가 이어져 보이게 한다. */
    private static void tile(Graphics2D g2, BufferedImage t, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0 || t.getWidth() <= 0 || t.getHeight() <= 0) {
            return;
        }
        Graphics2D g = (Graphics2D) g2.create();
        g.clipRect(x, y, w, h);
        int tw = t.getWidth();
        int th = t.getHeight();
        for (int j = 0, ty = y; ty < y + h; j++, ty += th) {
            for (int i = 0, tx = x; tx < x + w; i++, tx += tw) {
                int dx = (i % 2 == 0) ? tx : tx + tw;
                int dw = (i % 2 == 0) ? tw : -tw;
                int dy = (j % 2 == 0) ? ty : ty + th;
                int dh = (j % 2 == 0) ? th : -th;
                g.drawImage(t, dx, dy, dw, dh, null);
            }
        }
        g.dispose();
    }

    private int getParentWidth() {
        return getParent() != null && getParent().getWidth() > 0 ? getParent().getWidth() : (int) SketchLayout.DESIGN_W;
    }

    private int getParentHeight() {
        return getParent() != null && getParent().getHeight() > 0 ? getParent().getHeight() : (int) SketchLayout.DESIGN_H;
    }
}
