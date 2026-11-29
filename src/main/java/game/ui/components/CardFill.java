package game.ui.components;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Optional;

import javax.swing.JComponent;

/**
 * 손그림 틀(안쪽이 투명한 PNG)의 안쪽을 색으로 채우는 컴포넌트. 틀 이미지의 윤곽을 따라 채우므로(바깥에서 flood fill 한 나머지)
 * 틀 선 바깥으로 색이 삐져나오지 않는다. 어두운 배경 위에서도 틀 안의 글자가 읽히게 하려고, 틀 이미지({@link SketchImage})와 같은
 * 칸에 같은 방식(비율 유지, 가운데 맞춤)으로 놓아 그 바로 아래에 둔다. 같은 크기는 한 번만 계산한다.
 */
public class CardFill extends JComponent {

    private static final long serialVersionUID = 1L;
    private static final int ALPHA_LIMIT = 24;

    private final transient SketchAssets assets;
    private final String frameFile;
    private final Color color;
    private transient BufferedImage cache;
    private int cacheW = -1;
    private int cacheH = -1;

    public CardFill(SketchAssets assets, String frameFile, Color color) {
        this.assets = assets;
        this.frameFile = frameFile;
        this.color = color;
        setOpaque(false);
        setFocusable(false);
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        double aspect = assets.aspect(frameFile);
        int dw = getWidth();
        int dh = (int) Math.round(dw / aspect);
        if (dh > getHeight()) {
            dh = getHeight();
            dw = (int) Math.round(dh * aspect);
        }
        BufferedImage fill = fill(Math.max(1, dw), Math.max(1, dh));
        if (fill != null) {
            g.drawImage(fill, Math.round((getWidth() - dw) / 2f), Math.round((getHeight() - dh) / 2f), null);
        }
    }

    private BufferedImage fill(int w, int h) {
        if (cache != null && cacheW == w && cacheH == h) {
            return cache;
        }
        Optional<BufferedImage> frame = assets.scaled(frameFile, w, h);
        if (frame.isEmpty()) {
            return null;
        }
        BufferedImage src = frame.get();
        boolean[] outside = new boolean[w * h];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (int x = 0; x < w; x++) {
            seed(src, outside, queue, x, 0, w);
            seed(src, outside, queue, x, h - 1, w);
        }
        for (int y = 0; y < h; y++) {
            seed(src, outside, queue, 0, y, w);
            seed(src, outside, queue, w - 1, y, w);
        }
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            for (int[] s : steps) {
                seed(src, outside, queue, p[0] + s[0], p[1] + s[1], w);
            }
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int rgb = color.getRGB() | 0xFF000000;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!outside[y * w + x]) {
                    out.setRGB(x, y, rgb);
                }
            }
        }
        cache = out;
        cacheW = w;
        cacheH = h;
        return out;
    }

    /** (x, y)가 틀 바깥(투명)이고 아직 칠하지 않았으면 바깥으로 표시하고 퍼져 나갈 목록에 넣는다. */
    private static void seed(BufferedImage src, boolean[] outside, ArrayDeque<int[]> queue, int x, int y, int w) {
        int h = outside.length / w;
        if (x < 0 || y < 0 || x >= w || y >= h || outside[y * w + x]) {
            return;
        }
        if ((src.getRGB(x, y) >>> 24) > ALPHA_LIMIT) {
            return;
        }
        outside[y * w + x] = true;
        queue.add(new int[] {x, y});
    }
}
