package game.ui.components;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** 컴포넌트가 아닌 곳(직접 그리는 화면)에서 손그림 석판 틀을 그릴 때 쓴다. 같은 크기는 한 번만 만든다. */
public final class StoneSkin {

    private static final int MAX_CACHED = 24;

    private final SketchAssets assets;
    private final String file;
    private final Map<String, BufferedImage> cache = new HashMap<>();
    private boolean tiled;

    public StoneSkin(SketchAssets assets) {
        this(assets, SketchAssets.STONE_PANEL);
    }

    public StoneSkin(SketchAssets assets, String file) {
        this.assets = assets;
        this.file = file;
    }

    /** true이면 가운데·가장자리를 늘리지 않고 원본 비율로 반복해 채운다 (세로로 긴 판 등). 기본은 늘리는 기존 방식. */
    public StoneSkin tiled(boolean tiled) {
        this.tiled = tiled;
        cache.clear();
        return this;
    }

    /** 석판 그림이 있는지 (없으면 호출하는 쪽이 대체 그림을 쓴다) */
    public boolean available() {
        return assets.loader().get(file).isPresent();
    }

    /** (x, y)에 w×h 석판을 그린다. 테두리 두께는 edge px. 그림이 없으면 false. */
    public boolean paint(Graphics2D g, int x, int y, int w, int h, int edge) {
        if (w <= 0 || h <= 0) {
            return false;
        }
        String key = w + "x" + h + "e" + edge;
        BufferedImage img = cache.get(key);
        if (img == null) {
            Optional<BufferedImage> src = assets.loader().get(file);
            if (src.isEmpty()) {
                return false;
            }
            img = tiled ? StonePanel.nineSliceTiled(src.get(), w, h, edge) : StonePanel.nineSlice(src.get(), w, h, edge);
            if (cache.size() >= MAX_CACHED) {
                cache.clear();
            }
            cache.put(key, img);
        }
        g.drawImage(img, x, y, null);
        return true;
    }
}
