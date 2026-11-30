package game.ui.screens;

import game.ui.ImageLoader;
import game.ui.components.SketchAssets;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 스테이지 화면(지형·오브젝트)에 쓰는 그림 모음. 그림 파일은 투명 여백을 잘라 낸 뒤 화면 크기에 맞춰 줄여(같은 크기는 기억)
 * 쓰고, 파일이 없으면 손그림 느낌의 단순한 대체 그림을 그린다(흰 사각형을 쓰지 않는다).
 *
 * 정상 상자 그림은 아직 없다: {@link #CHEST_CLOSED}/{@link #CHEST_OPEN} 파일을 resources에 넣으면 자동으로 그 그림을 쓰고,
 * 그전까지는 일반 상자와 미믹 모두 같은 임시 상자 그림을 쓴다 (미믹 그림은 전투 화면 전용).
 */
final class StageArt {

    static final String TILE = "stage/stone_tile.png";
    static final String PLATFORM = "stage/moving_platform.png";
    static final String DOOR = "stage/exit_door.png";
    static final String GOLEM = "escape_quiz_assets/golem.png";
    static final String CHEST_CLOSED = "stage/chest_closed.png";
    static final String CHEST_OPEN = "stage/chest_open.png";

    private static final Color OUTLINE = new Color(34, 30, 30);
    private static final Color STONE = new Color(176, 170, 162);
    private static final Color STONE_DARK = new Color(128, 122, 118);
    private static final Color WOOD = new Color(150, 98, 56);
    private static final Color WOOD_DARK = new Color(104, 66, 38);
    private static final Color GOLD = new Color(224, 184, 72);

    private final SketchAssets assets;
    private final Map<Integer, BufferedImage> tileCache = new HashMap<>();

    StageArt(ImageLoader loader) {
        this.assets = new SketchAssets(loader);
    }

    boolean hasTile() {
        return assets.trimmed(TILE).isPresent();
    }

    /** 타일 한 칸(ts×ts). 이미지가 있으면 그 그림, 없으면 대체 그림. 칸끼리 빈틈 없이 붙도록 가장자리까지 채운다. */
    BufferedImage tile(int ts) {
        if (ts <= 0) {
            return null;
        }
        BufferedImage cached = tileCache.get(ts);
        if (cached != null) {
            return cached;
        }
        BufferedImage out;
        Optional<BufferedImage> img = assets.scaled(TILE, ts, ts);
        if (img.isPresent()) {
            out = img.get();
        } else {
            out = new BufferedImage(ts, ts, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = out.createGraphics();
            smooth(g);
            g.setColor(STONE);
            g.fillRect(0, 0, ts, ts);
            g.setColor(STONE_DARK);
            g.fillRect(0, ts - Math.max(2, ts / 8), ts, Math.max(2, ts / 8));
            g.setColor(OUTLINE);
            g.setStroke(new BasicStroke(Math.max(1f, ts / 16f)));
            g.drawRect(0, 0, ts - 1, ts - 1);
            g.dispose();
        }
        if (tileCache.size() > 16) {
            tileCache.clear();
        }
        tileCache.put(ts, out);
        return out;
    }

    /** 골렘: 몬스터 칸(1×2) 높이에 맞추고 비율은 유지, 가로는 가운데, 아래는 바닥에 닿게. */
    void drawGolem(Graphics2D g2, int x, int y, int w, int h) {
        if (!drawFit(g2, GOLEM, x, y, w, h, 2.0, 1.0, false)) {
            drawFallbackGolem(g2, x, y, w, h);
        }
    }

    /** 출구: 출구 칸(1×3) 높이에 맞추고 비율은 유지, 가로는 가운데, 아래는 칸 바닥에. */
    void drawDoor(Graphics2D g2, int x, int y, int w, int h) {
        if (!drawFit(g2, DOOR, x, y, w, h, 2.0, 1.0, false)) {
            drawFallbackDoor(g2, x, y, w, h);
        }
    }

    /**
     * 이동 발판: 실제 충돌 칸(x,y,w,h)은 그대로 두고, 그림의 위쪽을 발판 윗면(y)에 맞춘다. 가로는 충돌 폭(1칸)이고
     * 세로는 그림의 가로세로 비율을 그대로 따른다(잘라 쓰지 않는다).
     */
    void drawPlatform(Graphics2D g2, int x, int y, int w, int h) {
        Optional<BufferedImage> trimmed = assets.trimmed(PLATFORM);
        if (trimmed.isPresent() && w > 0) {
            BufferedImage src = trimmed.get();
            int dh = Math.max(3, (int) Math.round(w * (double) src.getHeight() / src.getWidth()));
            Optional<BufferedImage> img = assets.scaled(PLATFORM, w, dh);
            if (img.isPresent()) {
                g2.drawImage(img.get(), x, y, null);
                return;
            }
        }
        int th = Math.max(4, h / 3);
        g2.setColor(STONE);
        g2.fillRect(x, y, w, th);
        g2.setColor(STONE_DARK);
        g2.fillRect(x, y + th - Math.max(2, th / 3), w, Math.max(2, th / 3));
        g2.setColor(OUTLINE);
        g2.drawRect(x, y, w - 1, th - 1);
    }

    /** 타일(32px 기준) 대비 상자 본체 너비 비율: 약 30px */
    private static final double CHEST_WIDTH_RATIO = 0.94;

    /**
     * 상자(일반 상자·미믹 공통): 닫힘/열림 그림을 같은 배율(본체 너비 약 타일의 94%)로 그리고, 가로는 칸 가운데, 아래는 칸 바닥에
     * 맞춘다. 열린 그림은 뚜껑이 위로 열려 세로가 더 길다(너비·본체 크기는 같다). 그림이 없으면 대체 그림.
     */
    void drawChest(Graphics2D g2, int x, int y, int w, int h, boolean open) {
        Optional<BufferedImage> closed = assets.trimmed(CHEST_CLOSED);
        Optional<BufferedImage> shown = assets.trimmed(open ? CHEST_OPEN : CHEST_CLOSED);
        if (closed.isPresent() && shown.isPresent()) {
            double scale = (w * CHEST_WIDTH_RATIO) / closed.get().getWidth();
            int dw = Math.max(1, (int) Math.round(shown.get().getWidth() * scale));
            int dh = Math.max(1, (int) Math.round(shown.get().getHeight() * scale));
            Optional<BufferedImage> img = assets.scaled(open ? CHEST_OPEN : CHEST_CLOSED, dw, dh);
            if (img.isPresent()) {
                g2.drawImage(img.get(), x + (w - dw) / 2, y + h - dh, null);
                return;
            }
        }
        drawFallbackChest(g2, x, y, w, h, open);
    }

    /**
     * 그림을 높이 h×maxHeightRatio / 너비 w×maxWidthRatio 안에 비율을 지켜 넣고, 가로 가운데·아래쪽(y+h)에 맞춰 그린다.
     * 그림 파일이 없으면 false.
     */
    private boolean drawFit(Graphics2D g2, String file, int x, int y, int w, int h,
            double maxWidthRatio, double heightRatio, boolean shrinkInset) {
        Optional<BufferedImage> trimmed = assets.trimmed(file);
        if (trimmed.isEmpty()) {
            return false;
        }
        double aspect = (double) trimmed.get().getWidth() / trimmed.get().getHeight();
        double boxW = w * maxWidthRatio;
        double boxH = h * heightRatio;
        if (shrinkInset) {
            boxW *= 0.86;
            boxH *= 0.86;
        }
        int dh = (int) Math.round(boxH);
        int dw = (int) Math.round(dh * aspect);
        if (dw > boxW) {
            dw = (int) Math.round(boxW);
            dh = (int) Math.round(dw / aspect);
        }
        Optional<BufferedImage> img = assets.scaled(file, Math.max(1, dw), Math.max(1, dh));
        if (img.isEmpty()) {
            return false;
        }
        g2.drawImage(img.get(), x + (w - dw) / 2, y + h - dh, null);
        return true;
    }

    private static void smooth(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private static void drawFallbackChest(Graphics2D g2, int x, int y, int w, int h, boolean open) {
        Graphics2D g = (Graphics2D) g2.create();
        smooth(g);
        int bw = (int) Math.round(w * 0.78);
        int bh = (int) Math.round(h * 0.5);
        int bx = x + (w - bw) / 2;
        int by = y + h - bh - 1;
        g.setStroke(new BasicStroke(Math.max(1.5f, w / 16f)));
        g.setColor(WOOD);
        g.fillRoundRect(bx, by, bw, bh, 4, 4);
        g.setColor(OUTLINE);
        g.drawRoundRect(bx, by, bw, bh, 4, 4);
        int lidH = Math.max(3, bh / 2);
        if (open) {
            g.setColor(WOOD_DARK);
            g.fillRect(bx + 2, by + 2, bw - 4, Math.max(2, bh / 3));
            g.setColor(OUTLINE);
            g.drawRect(bx + 2, by + 2, bw - 4, Math.max(2, bh / 3));
            g.setColor(WOOD_DARK);
            g.fillRoundRect(bx, by - lidH + 2, bw, lidH, 4, 4);
            g.setColor(OUTLINE);
            g.drawRoundRect(bx, by - lidH + 2, bw, lidH, 4, 4);
        } else {
            g.setColor(WOOD_DARK);
            g.fillRoundRect(bx, by, bw, lidH, 4, 4);
            g.setColor(OUTLINE);
            g.drawRoundRect(bx, by, bw, lidH, 4, 4);
            g.setColor(GOLD);
            int lw = Math.max(3, bw / 6);
            g.fillRect(bx + (bw - lw) / 2, by + lidH - lw / 2, lw, lw);
            g.setColor(OUTLINE);
            g.drawRect(bx + (bw - lw) / 2, by + lidH - lw / 2, lw, lw);
        }
        g.dispose();
    }

    private static void drawFallbackGolem(Graphics2D g2, int x, int y, int w, int h) {
        Graphics2D g = (Graphics2D) g2.create();
        smooth(g);
        g.setStroke(new BasicStroke(Math.max(1.5f, w / 16f)));
        int bw = (int) Math.round(w * 0.9);
        int bx = x + (w - bw) / 2;
        g.setColor(STONE_DARK);
        g.fillRoundRect(bx, y + h / 4, bw, h * 3 / 4 - 1, 8, 8);
        g.fillRoundRect(bx + bw / 6, y + 2, bw * 2 / 3, h / 3, 8, 8);
        g.setColor(OUTLINE);
        g.drawRoundRect(bx, y + h / 4, bw, h * 3 / 4 - 1, 8, 8);
        g.drawRoundRect(bx + bw / 6, y + 2, bw * 2 / 3, h / 3, 8, 8);
        g.fillOval(bx + bw / 3 - 2, y + h / 8, 4, 4);
        g.fillOval(bx + bw * 2 / 3 - 2, y + h / 8, 4, 4);
        g.dispose();
    }

    private static void drawFallbackDoor(Graphics2D g2, int x, int y, int w, int h) {
        Graphics2D g = (Graphics2D) g2.create();
        smooth(g);
        g.setStroke(new BasicStroke(Math.max(1.5f, w / 16f)));
        int dw = (int) Math.round(Math.min(w * 1.4, h * 0.6));
        int dx = x + (w - dw) / 2;
        g.setColor(STONE);
        g.fillRect(dx, y, dw, h - 1);
        g.setColor(OUTLINE);
        g.drawRect(dx, y, dw, h - 1);
        int in = Math.max(3, dw / 5);
        g.setColor(WOOD);
        g.fillRect(dx + in, y + in, dw - in * 2, h - in - 2);
        g.setColor(OUTLINE);
        g.drawRect(dx + in, y + in, dw - in * 2, h - in - 2);
        g.dispose();
    }
}
