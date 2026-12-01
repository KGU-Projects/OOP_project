package game.ui.components;

import game.model.SaveData;
import game.common.GameConstants;
import game.model.GameState;
import game.model.Stage;
import game.model.StageType;
import game.model.object.GameObject;
import game.model.object.ObjectType;
import game.ui.GameFonts;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Supplier;

/** 왼쪽 위 미니맵(현재 스테이지 지형+플레이어)과 M 키 전체 방 목록. 픽셀 계산은 이 클래스(ui)에서만 한다. */
public final class MiniMap {

    /** 1280×720 기준 최대 크기: 스테이지마다 크기가 지나치게 달라지거나 맵을 많이 가리지 않게 한다. 실제 맵 비율은 유지한다. */
    private static final int MAX_W = 240;
    private static final int MAX_H = 120;
    private static final int MAX_TILE_PX = 6;
    private static final int PAD = 10;
    private static final int MINI_PAD = 0; // 미니맵은 테두리와 패널 사이 여백 없이 꽉 채운다
    private static final int DOT_SIZE = 8;
    private static final Color PANEL_BG = new Color(0, 0, 0, 120); // 반투명 어두운 배경
    private static final Color INK = new Color(20, 20, 20);
    private static final Color FRAME_OUTER = new Color(34, 30, 30);
    private static final Color FRAME_STONE = new Color(176, 170, 162);
    private static final Color WALL = new Color(255, 255, 255, 170);
    private static final Color PLAYER = new Color(255, 70, 70);
    private static final Color EXIT = new Color(80, 230, 120);
    private static final int EXIT_MIN_PX = 6;
    private static final Color CURRENT = new Color(255, 210, 60);
    private static final Color CLEARED = new Color(120, 220, 120);
    private static final Color LOCKED = new Color(160, 160, 160);
    private static final Color ARROW = new Color(60, 54, 50);
    private static final Color CARD_CURRENT = new Color(236, 196, 88);
    private static final Color CARD_CLEARED = new Color(160, 172, 156);
    private static final Color CARD_OTHER = new Color(176, 172, 166);
    private static final Color GOLD_INK = new Color(92, 62, 8);
    private static final int POPUP_MAX_W = 900;
    private static final int POPUP_MARGIN = 30;

    private final Supplier<List<Stage>> stagesSupplier;
    private boolean overviewVisible;
    private StoneSkin skin;
    /** 1280 기준 대비 현재 화면 배율 (draw 때마다 갱신) */
    private double sc = 1.0;

    private Stage cachedStage;
    private int cachedTilePx;
    private BufferedImage cachedTerrain;

    public MiniMap(Supplier<List<Stage>> stagesSupplier) {
        this.stagesSupplier = stagesSupplier;
    }

    /** M 키 팝업을 손그림 석판으로 그릴 때 쓰는 틀. 지정하지 않으면 단순한 도형으로 그린다. */
    public void setSkin(StoneSkin skin) {
        this.skin = skin;
    }

    public void toggleOverview() {
        overviewVisible = !overviewVisible;
    }

    public boolean isOverviewVisible() {
        return overviewVisible;
    }

    public void closeOverview() {
        overviewVisible = false;
    }

    /** 미니맵은 (x, y) 왼쪽 위에, 전체 진행 팝업은 뷰포트(vx, vy, vw, vh) 가운데에 그린다. */
    public void draw(Graphics2D g2, GameState state, int x, int y, int vx, int vy, int vw, int vh) {
        this.sc = Math.max(0.5, Math.min(1.6, vw / SketchLayout.DESIGN_W));
        drawMiniMap(g2, state, x, y);
        if (overviewVisible) {
            drawOverview(g2, state.getStage(), vx, vy, vw, vh);
        }
    }

    private void drawMiniMap(Graphics2D g2, GameState state, int x, int y) {
        Stage stage = state.getStage();
        int maxW = (int) Math.round(MAX_W * sc);
        int maxH = (int) Math.round(MAX_H * sc);
        int tilePx = Math.max(1, Math.min((int) Math.round(MAX_TILE_PX * sc),
                Math.min(maxW / stage.getWidth(), maxH / stage.getHeight())));
        int w = stage.getWidth() * tilePx;
        int h = stage.getHeight() * tilePx;

        g2.setColor(PANEL_BG);
        g2.fillRect(x, y, w + MINI_PAD * 2, h + MINI_PAD * 2);
        g2.drawImage(terrainImage(stage, tilePx), x + MINI_PAD, y + MINI_PAD, null);

        // 다음 스테이지로 넘어가는 문(EXIT)을 초록 표시로 그린다.
        for (GameObject obj : stage.getObjects()) {
            if (obj.getType() == ObjectType.EXIT) {
                int ex = x + MINI_PAD + obj.getX() * tilePx;
                int ey = y + MINI_PAD + obj.getY() * tilePx;
                int ew = Math.max(EXIT_MIN_PX, obj.getWidth() * tilePx);
                int eh = Math.max(EXIT_MIN_PX, obj.getHeight() * tilePx);
                g2.setColor(EXIT);
                g2.fillRect(ex, ey, ew, eh);
                g2.setColor(Color.WHITE);
                g2.drawRect(ex, ey, ew, eh);
            }
        }

        drawFrame(g2, x, y, w + MINI_PAD * 2, h + MINI_PAD * 2);

        // 플레이어 위치(타일 → 미니맵 픽셀)
        double px = state.getPlayer().getX() + GameConstants.PLAYER_WIDTH / 2;
        double py = state.getPlayer().getY() + GameConstants.PLAYER_HEIGHT / 2;
        int dot = Math.max(5, (int) Math.round(DOT_SIZE * sc));
        int dx = x + MINI_PAD + (int) (px * tilePx) - dot / 2;
        int dy = y + MINI_PAD + (int) (py * tilePx) - dot / 2;
        g2.setColor(PLAYER);
        g2.fillOval(dx, dy, dot, dot);
        g2.setColor(FRAME_OUTER);
        g2.drawOval(dx, dy, dot, dot);
    }

    /** 미니맵 테두리: 손그림 석판과 어울리는 돌색 띠와 짙은 윤곽선. 맵 영역 바깥쪽에 그린다. */
    private void drawFrame(Graphics2D g2, int x, int y, int w, int h) {
        int t = Math.max(2, (int) Math.round(3 * sc));
        g2.setColor(FRAME_STONE);
        g2.fillRect(x - t, y - t, w + t * 2, t);
        g2.fillRect(x - t, y + h, w + t * 2, t);
        g2.fillRect(x - t, y, t, h);
        g2.fillRect(x + w, y, t, h);
        g2.setColor(FRAME_OUTER);
        g2.drawRect(x - t - 1, y - t - 1, w + t * 2 + 1, h + t * 2 + 1);
        g2.drawRect(x, y, w - 1, h - 1);
    }

    /** 지형 이미지는 스테이지/배율이 바뀔 때만 다시 만든다. */
    private BufferedImage terrainImage(Stage stage, int tilePx) {
        if (stage == cachedStage && tilePx == cachedTilePx && cachedTerrain != null) {
            return cachedTerrain;
        }
        BufferedImage img = new BufferedImage(stage.getWidth() * tilePx, stage.getHeight() * tilePx,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(WALL);
        for (int ty = 0; ty < stage.getHeight(); ty++) {
            for (int tx = 0; tx < stage.getWidth(); tx++) {
                if (stage.isSolidTile(tx, ty)) {
                    // 맵 가장자리 타일은 두께를 절반으로 그려 테두리를 얇게 보이게 한다(바깥 쪽에 붙여서).
                    // 모서리에서도 선이 끊기지 않도록 가로 띠와 세로 띠를 각각 그린다.
                    int half = Math.max(1, tilePx / 2);
                    int rx = tx * tilePx;
                    int ry = ty * tilePx;
                    boolean sideX = tx == 0 || tx == stage.getWidth() - 1;
                    boolean sideY = ty == 0 || ty == stage.getHeight() - 1;
                    if (!sideX && !sideY) {
                        g.fillRect(rx, ry, tilePx, tilePx);
                    }
                    if (sideY) {
                        g.fillRect(rx, (ty == 0) ? ry : ry + tilePx - half, tilePx, half);
                    }
                    if (sideX) {
                        g.fillRect((tx == 0) ? rx : rx + tilePx - half, ry, half, tilePx);
                    }
                }
            }
        }
        g.dispose();
        cachedStage = stage;
        cachedTilePx = tilePx;
        cachedTerrain = img;
        return img;
    }

    /**
     * 가운데 팝업: 손그림 석판 위에 방(스테이지)을 같은 크기의 카드로 놓고 순서대로 화살표로 잇는다. 카드 아래에는 학습 주제.
     * 줄이 넘치면 뱀 모양으로 이어 화살표가 항상 이웃한 방을 잇게 한다. 보기 전용이다(스테이지 선택 기능 아님).
     */
    private void drawOverview(Graphics2D g2, Stage current, int vx, int vy, int vw, int vh) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        List<Stage> stages = stagesSupplier.get();
        int total = stages.size();
        if (total == 0) {
            return;
        }

        double k = Math.max(0.5, Math.min(1.2, sc));
        int roomSize = (int) Math.round(96 * k);
        int roomGap = (int) Math.round(64 * k);
        int labelH = (int) Math.round(34 * k);
        int pad = (int) Math.round(18 * k);
        int popupMargin = (int) Math.round(POPUP_MARGIN * k);

        int availW = Math.min((int) Math.round(POPUP_MAX_W * k), vw - popupMargin * 2);
        int perRow = Math.max(1, (availW - pad * 2 + roomGap) / (roomSize + roomGap));
        int rows = (total + perRow - 1) / perRow;
        // 팝업 폭은 카드 줄의 폭에 맞춘다 (좌우로 남는 빈 석판이 없게)
        int popupW = Math.min(availW, Math.min(perRow, total) * roomSize + (Math.min(perRow, total) - 1) * roomGap + pad * 4);
        int titleH = (int) Math.round(54 * k);
        int popupH = titleH + rows * (roomSize + labelH) + (rows - 1) * roomGap + pad * 2;
        int px = vx + (vw - popupW) / 2;
        int py = vy + (vh - popupH) / 2;

        int edge = Math.max(2, (int) Math.round(5 * k));
        if (skin == null || !skin.paint(g2, px, py, popupW, popupH, edge)) {
            g2.setColor(FRAME_STONE);
            g2.fillRoundRect(px, py, popupW, popupH, 18, 18);
            g2.setColor(FRAME_OUTER);
            g2.drawRoundRect(px, py, popupW, popupH, 18, 18);
        }
        g2.setFont(GameFonts.hand((float) (30 * k)));
        FontMetrics tfm = g2.getFontMetrics();
        String title = "STAGES  [M]";
        g2.setColor(INK);
        g2.drawString(title, px + (popupW - tfm.stringWidth(title)) / 2, py + pad + tfm.getAscent());

        int usedCols = Math.min(perRow, total);
        int gridW = usedCols * roomSize + (usedCols - 1) * roomGap;
        int gridX = px + (popupW - gridW) / 2;
        int gridY = py + titleH + pad / 2;

        for (int i = 0; i + 1 < total; i++) {
            drawArrow(g2, roomOrigin(i, perRow, gridX, gridY, roomSize, roomGap, labelH),
                    roomOrigin(i + 1, perRow, gridX, gridY, roomSize, roomGap, labelH), roomSize, k);
        }
        for (int i = 0; i < total; i++) {
            int[] pos = roomOrigin(i, perRow, gridX, gridY, roomSize, roomGap, labelH);
            drawRoom(g2, stages.get(i), current, pos[0], pos[1], roomSize, labelH, k);
        }
    }

    private static int[] roomOrigin(int index, int perRow, int gridX, int gridY, int roomSize, int roomGap, int labelH) {
        int row = index / perRow;
        int col = index % perRow;
        if (row % 2 == 1) {
            col = perRow - 1 - col; // 홀수 줄은 오른쪽에서 왼쪽으로
        }
        return new int[] {gridX + col * (roomSize + roomGap),
                gridY + row * (roomSize + labelH + roomGap)};
    }

    private void drawRoom(Graphics2D g2, Stage stage, Stage current, int x, int y, int size, int labelH, double k) {
        boolean isCurrent = stage.getNumber() == current.getNumber();
        boolean cleared = stage.getNumber() < current.getNumber();
        Color fill = isCurrent ? CARD_CURRENT : (cleared ? CARD_CLEARED : CARD_OTHER);
        Color ink = isCurrent ? GOLD_INK : INK;
        int arc = (int) Math.round(12 * k);

        g2.setColor(fill);
        g2.fillRoundRect(x, y, size, size, arc, arc);
        g2.setColor(FRAME_OUTER);
        g2.setStroke(new BasicStroke((float) (isCurrent ? 4 * k : 2.5 * k)));
        g2.drawRoundRect(x, y, size, size, arc, arc);
        g2.setStroke(new BasicStroke(1f));

        int cx = x + size / 2;
        int cy = y + size / 2;
        if (stage.getType() == StageType.BOSS) {
            drawBossIcon(g2, cx, cy, ink, fill, k);
        } else {
            g2.setFont(GameFonts.hand((float) (56 * k)));
            FontMetrics fm = g2.getFontMetrics();
            String num = String.valueOf(SaveData.displayStageNo(stage.getNumber()));
            g2.setColor(ink);
            g2.drawString(num, cx - fm.stringWidth(num) / 2, cy + (fm.getAscent() - fm.getDescent()) / 2);
        }

        g2.setFont(GameFonts.hand((float) (20 * k)));
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(isCurrent ? GOLD_INK : INK);
        String label = stage.getConcept() != null && !stage.getConcept().isBlank() ? stage.getConcept() : stage.getTitle();
        int maxLabelW = size + (int) Math.round(48 * k);
        while (label.length() > 3 && fm.stringWidth(label) > maxLabelW) {
            label = label.substring(0, label.length() - 2).trim() + "…";
        }
        g2.drawString(label, cx - fm.stringWidth(label) / 2, y + size + (labelH + fm.getAscent() - fm.getDescent()) / 2);
    }

    private static void drawArrow(Graphics2D g2, int[] from, int[] to, int roomSize, double k) {
        int half = roomSize / 2;
        int ax = from[0] + half;
        int ay = from[1] + half;
        int bx = to[0] + half;
        int by = to[1] + half;
        double len = Math.hypot(bx - ax, by - ay);
        double ux = (bx - ax) / len;
        double uy = (by - ay) / len;
        int margin = half + (int) Math.round(8 * k); // 방 가장자리 바깥에서 시작/끝
        int sx = (int) (ax + ux * margin);
        int sy = (int) (ay + uy * margin);
        int ex = (int) (bx - ux * margin);
        int ey = (int) (by - uy * margin);

        g2.setColor(ARROW);
        g2.setStroke(new BasicStroke((float) (3 * k)));
        g2.drawLine(sx, sy, ex, ey);
        g2.setStroke(new BasicStroke(1f));
        int head = (int) Math.round(10 * k);
        Polygon tip = new Polygon();
        tip.addPoint(ex + (int) (ux * head), ey + (int) (uy * head));
        tip.addPoint(ex - (int) (uy * head * 0.7), ey + (int) (ux * head * 0.7));
        tip.addPoint(ex + (int) (uy * head * 0.7), ey - (int) (ux * head * 0.7));
        g2.fillPolygon(tip);
    }

    /** 보스 아이콘: 해골. */
    private static void drawBossIcon(Graphics2D g2, int cx, int cy, Color color, Color hole, double k) {
        java.awt.geom.AffineTransform old = g2.getTransform();
        g2.translate(cx, cy);
        g2.scale(k, k);
        g2.setColor(color);
        g2.fillOval(-26, -30, 52, 46);
        g2.fillRoundRect(-15, 8, 30, 24, 8, 8);
        g2.setColor(hole);
        g2.fillOval(-17, -12, 14, 16);
        g2.fillOval(3, -12, 14, 16);
        g2.fillPolygon(new int[] {0, -4, 4}, new int[] {4, 14, 14}, 3);
        for (int t = -8; t <= 8; t += 8) {
            g2.fillRect(t - 1, 20, 2, 12);
        }
        g2.setTransform(old);
    }
}
