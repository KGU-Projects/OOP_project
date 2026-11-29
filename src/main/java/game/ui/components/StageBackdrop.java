package game.ui.components;

import game.ui.ImageLoader;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Optional;

/**
 * 스테이지 번호별 배경을 창 크기에 맞춰(비율을 지킨 채 가득 채우는 cover) 만들어 두는 곳.
 * 스테이지 번호나 크기가 바뀔 때만 새로 만들고, 그릴 때마다 파일을 읽거나 다시 줄이지 않는다.
 * 맵 화면의 상단 바와 맵 캔버스가 하나를 같이 써서 배경이 이어져 보이게 한다.
 */
public final class StageBackdrop {

    private final ImageLoader loader;

    private int cachedStage = -1;
    private int cachedW = -1;
    private int cachedH = -1;
    private BufferedImage cached;

    public StageBackdrop(ImageLoader loader) {
        if (loader == null) {
            throw new IllegalArgumentException("loader is null");
        }
        this.loader = loader;
    }

    /**
     * 스테이지 배경을 w×h로 맞춘 그림. 지원하지 않는 번호이거나 파일을 못 읽으면 null(호출하는 쪽의 기존 배경을 쓴다).
     * 못 읽은 경우에도 같은 (번호, 크기)로 다시 불러도 파일을 또 읽지 않는다(ImageLoader가 결과를 기억한다).
     */
    public synchronized BufferedImage get(int stageNumber, int w, int h) {
        String file = StageBackgrounds.fileFor(stageNumber);
        if (file == null || w <= 0 || h <= 0) {
            return null;
        }
        if (cached != null && cachedStage == stageNumber && cachedW == w && cachedH == h) {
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
        cachedStage = stageNumber;
        cachedW = w;
        cachedH = h;
        return out;
    }
}
