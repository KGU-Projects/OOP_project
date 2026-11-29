package game.ui.screens;

import game.common.GameConstants;
import game.model.GameState;
import game.model.ItemType;
import game.model.Player;
import game.model.Stage;
import game.model.object.GameObject;
import game.ui.Camera;
import game.ui.GameFonts;
import game.ui.components.MiniMap;
import game.ui.components.SketchAssets;
import game.ui.components.SketchLayout;
import game.ui.components.StageBackdrop;
import game.ui.components.StoneSkin;

import javax.swing.JPanel;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * 40 x 20 타일 뷰포트를 렌더링하는 캔버스.
 */
final class MapCanvas extends JPanel {

    /** 플레이어 스프라이트(384×384 투명 PNG) 기준값: 모든 프레임이 같은 배율·같은 발 기준선(행 352)을 쓴다. */
    private static final double SPRITE_CANVAS = 384.0;
    private static final double SPRITE_FOOT_ROW = 352.0;
    /** 정지 자세에서 캐릭터가 그림에서 차지하는 세로 길이: 이것이 히트박스 높이와 같아지도록 배율을 정한다 */
    private static final double SPRITE_REF_HEIGHT = 259.0;
    private static final Font NOTICE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 20);
    private static final Font PLACEHOLDER_TAG_FONT = new Font(Font.MONOSPACED, Font.BOLD, 10);
    private static final Color PLACEHOLDER_TAG_BG = new Color(0, 0, 0, 190);
    private static final long MAX_TERRAIN_BUFFER_PIXELS = 16_777_216L;

    private final Camera camera;
    private final ObjectRendererRegistry rendererRegistry;
    private final Supplier<GameState> stateSupplier;
    private final Supplier<Optional<GameObject>> nearbySupplier;
    private final Supplier<String> statusSupplier;
    private final BufferedImage placeholderTexture;
    private final PlayerAnimator playerAnimator;
    private final Map<Long, BufferedImage> terrainSpriteCache = new HashMap<>();
    private final Map<Long, BufferedImage> playerSpriteCache = new HashMap<>();

    private MiniMap miniMap;
    private String clearNotice;
    private StageBackdrop stageBackdrop;
    private StageArt stageArt;
    private StoneSkin noticeSkin;
    private BooleanSupplier introActive = () -> false;

    private Stage cachedTerrainStage;
    private int cachedTerrainTileSize = -1;
    private boolean cachedTerrainTransparent;
    private BufferedImage cachedTerrainLayer;

    private int cachedBgW = -1;
    private int cachedBgH = -1;
    private BufferedImage cachedBg;

    MapCanvas(Camera camera,
            ObjectRendererRegistry rendererRegistry,
            Supplier<GameState> stateSupplier,
            Supplier<Optional<GameObject>> nearbySupplier,
            Supplier<String> statusSupplier) {
        this(camera, rendererRegistry, stateSupplier, nearbySupplier, statusSupplier, null, null);
    }

    MapCanvas(Camera camera,
            ObjectRendererRegistry rendererRegistry,
            Supplier<GameState> stateSupplier,
            Supplier<Optional<GameObject>> nearbySupplier,
            Supplier<String> statusSupplier,
            BufferedImage placeholderTexture) {
        this(camera, rendererRegistry, stateSupplier, nearbySupplier, statusSupplier, placeholderTexture, null);
    }

    MapCanvas(Camera camera,
            ObjectRendererRegistry rendererRegistry,
            Supplier<GameState> stateSupplier,
            Supplier<Optional<GameObject>> nearbySupplier,
            Supplier<String> statusSupplier,
            BufferedImage placeholderTexture,
            PlayerAnimator playerAnimator) {
        this.camera = camera;
        this.rendererRegistry = rendererRegistry;
        this.stateSupplier = stateSupplier;
        this.nearbySupplier = nearbySupplier;
        this.statusSupplier = statusSupplier;
        this.placeholderTexture = placeholderTexture;
        this.playerAnimator = playerAnimator;

        setFocusable(true);
        setBackground(Color.BLACK);
    }

    void setMiniMap(MiniMap miniMap) {
        this.miniMap = miniMap;
    }

    /** 클리어 때 가운데에 띄울 문구. null이면 기본 문구 */
    void setClearNotice(String clearNotice) {
        this.clearNotice = clearNotice;
    }

    /** 스테이지 번호별 공통 배경. 지정하지 않으면(또는 해당 번호의 배경이 없으면) 기존 배경을 쓴다. */
    void setStageBackdrop(StageBackdrop stageBackdrop) {
        this.stageBackdrop = stageBackdrop;
    }

    /** 지형 타일·오브젝트 그림. 지정하면 지형은 이 타일 그림을 칸마다 반복해 그린다. */
    void setStageArt(StageArt stageArt) {
        this.stageArt = stageArt;
    }

    /** 스테이지 진입 안내를 석판 모양으로 그릴 때 쓰는 틀과, 지금 안내 중인지 알려 주는 함수. */
    void setIntroNotice(StoneSkin skin, BooleanSupplier active) {
        this.noticeSkin = skin;
        this.introActive = active != null ? active : () -> false;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        GameState state = stateSupplier.get();
        if (state == null) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        int panelW = getWidth();
        int panelH = getHeight();
        camera.updateViewportMetrics(panelW, panelH);

        int vx = camera.getOriginX();
        int vy = camera.getOriginY();
        int vw = camera.getViewportPixelW();
        int vh = camera.getViewportPixelH();

        BufferedImage stageBg = stageBackground(state.getStage());
        if (stageBg != null) {
            // 위쪽 상단 바와 이어지는 하나의 배경: 바 높이만큼 위에서부터 그린다
            g2.drawImage(stageBg, 0, -getY(), null);
        } else if (placeholderTexture != null) {
            BufferedImage bg = getOrBuildBackground(panelW, panelH);
            if (bg != null) {
                g2.drawImage(bg, 0, 0, null);
            }
        }

        g2.setClip(vx, vy, vw, vh);
        drawVisibleTerrain(g2, state.getStage());
        drawObjects(g2, state);
        drawPlayer(g2, state.getPlayer());
        g2.setClip(null);

        drawHud(g2, state, vx, vy, vw, vh);
        g2.dispose();
        Toolkit.getDefaultToolkit().sync();
    }

    /** 지금 스테이지 번호의 공통 배경(상단 바 높이를 포함한 영역 크기). 없으면 null. 스테이지가 바뀌면 StageBackdrop이 다시 만든다. */
    private BufferedImage stageBackground(Stage stage) {
        if (stageBackdrop == null || stage == null) {
            return null;
        }
        return stageBackdrop.get(stage.getNumber(), getWidth(), getHeight() + getY());
    }

    private BufferedImage getOrBuildBackground(int w, int h) {
        if (placeholderTexture == null || w <= 0 || h <= 0) {
            return null;
        }
        if (w == cachedBgW && h == cachedBgH && cachedBg != null) {
            return cachedBg;
        }
        cachedBgW = w;
        cachedBgH = h;

        BufferedImage bg = createOpaqueImage(w, h);
        Graphics2D g = bg.createGraphics();
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(placeholderTexture, 0, 0, w, h, null);
        g.dispose();

        cachedBg = bg;
        return cachedBg;
    }

    private void drawVisibleTerrain(Graphics2D g2, Stage stage) {
        int ts = camera.getTileSize();
        if (ts <= 0) {
            return;
        }

        BufferedImage terrainLayer = getOrBuildTerrainLayer(stage, ts, stageBackground(stage) != null);
        if (terrainLayer != null) {
            int stageScreenX = camera.worldToScreenX(0);
            int stageScreenY = camera.worldToScreenY(0);
            g2.drawImage(terrainLayer, stageScreenX, stageScreenY, null);
            return;
        }

        int startCol = camera.getFirstVisibleCol();
        int endCol = camera.getLastVisibleCol(stage.getWidth());
        int startRow = camera.getFirstVisibleRow();
        int endRow = camera.getLastVisibleRow(stage.getHeight());
        BufferedImage tileSprite = terrainTile(ts);

        for (int y = startRow; y <= endRow; y++) {
            for (int x = startCol; x <= endCol; x++) {
                if (stage.isSolidTile(x, y)) {
                    int px = camera.worldToScreenX(x);
                    int py = camera.worldToScreenY(y);
                    if (tileSprite != null) {
                        g2.drawImage(tileSprite, px, py, null);
                    } else {
                        g2.setColor(Color.WHITE);
                        g2.fillRect(px, py, ts, ts);
                        g2.setColor(Color.BLACK);
                        g2.drawRect(px, py, ts - 1, ts - 1);
                    }
                }
            }
        }
    }

    private BufferedImage getOrBuildTerrainLayer(Stage stage, int ts, boolean stageBackgroundDrawn) {
        // 배경이 있으면 지형 레이어는 투명 바탕이어야 배경이 보인다 (지형 타일 그림은 placeholderTexture 그대로)
        boolean transparent = placeholderTexture != null || stageBackgroundDrawn || stageArt != null;
        if (stage == cachedTerrainStage && ts == cachedTerrainTileSize && transparent == cachedTerrainTransparent) {
            return cachedTerrainLayer;
        }
        cachedTerrainStage = stage;
        cachedTerrainTileSize = ts;
        cachedTerrainTransparent = transparent;

        int w = stage.getWidth() * ts;
        int h = stage.getHeight() * ts;
        if (w <= 0 || h <= 0 || (long) w * h > MAX_TERRAIN_BUFFER_PIXELS) {
            cachedTerrainLayer = null;
            return null;
        }

        boolean hasBackground = transparent;
        BufferedImage layer = stageArt != null ? createTranslucentImage(w, h)
                : hasBackground ? createBitmaskImage(w, h) : createOpaqueImage(w, h);
        Graphics2D g = layer.createGraphics();
        if (hasBackground) {
            g.setComposite(AlphaComposite.Clear);
            g.fillRect(0, 0, w, h);
            g.setComposite(AlphaComposite.SrcOver);
        } else {
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, w, h);
        }

        BufferedImage tileSprite = terrainTile(ts);
        for (int y = 0; y < stage.getHeight(); y++) {
            for (int x = 0; x < stage.getWidth(); x++) {
                if (stage.isSolidTile(x, y)) {
                    int px = x * ts;
                    int py = y * ts;
                    if (tileSprite != null) {
                        g.drawImage(tileSprite, px, py, null);
                    } else {
                        g.setColor(Color.WHITE);
                        g.fillRect(px, py, ts, ts);
                        g.setColor(Color.BLACK);
                        g.drawRect(px, py, ts - 1, ts - 1);
                    }
                }
            }
        }
        g.dispose();

        cachedTerrainLayer = layer;
        return layer;
    }

    private void drawObjects(Graphics2D g2, GameState state) {
        Stage stage = state.getStage();
        int startCol = camera.getFirstVisibleCol() - 1;
        int endCol = camera.getLastVisibleCol(stage.getWidth()) + 1;
        int startRow = camera.getFirstVisibleRow() - 1;
        int endRow = camera.getLastVisibleRow(stage.getHeight()) + 1;

        GameObject nearby = nearbySupplier.get().orElse(null);
        for (GameObject obj : stage.getObjects()) {
            double ox = obj.getEffectiveX(state);
            double oy = obj.getEffectiveY(state);
            if (ox + obj.getWidth() < startCol || ox > endCol
                    || oy + obj.getHeight() < startRow || oy > endRow) {
                continue;
            }
            rendererRegistry.render(g2, obj, state, camera, obj == nearby);
        }
    }

    private void drawPlayer(Graphics2D g2, Player player) {
        int px = camera.worldToScreenX(player.getX());
        int py = camera.worldToScreenY(player.getY());
        int pw = camera.toPixels(GameConstants.PLAYER_WIDTH);
        int ph = camera.toPixels(GameConstants.PLAYER_HEIGHT);

        if (drawAnimatedPlayer(g2, px, py, pw, ph, !player.isFacingRight())) {
            return;
        }

        BufferedImage playerSprite = getScaledPlayerSprite(pw, ph, !player.isFacingRight());
        if (playerSprite != null) {
            g2.drawImage(playerSprite, px, py, null);
            return;
        }

        g2.setColor(Color.WHITE);
        g2.fillRect(px, py, pw, ph);
        g2.setColor(Color.BLACK);
        g2.drawRect(px, py, pw - 1, ph - 1);

        int eyeSize = Math.max(3, pw / 5);
        int eyeX = player.isFacingRight() ? px + pw - eyeSize - 3 : px + 3;
        int eyeY = py + Math.max(3, ph / 6);
        g2.fillRect(eyeX, eyeY, eyeSize, eyeSize);
    }

    /**
     * 투명 PNG 스프라이트를 히트박스(px,py,pw,ph)에 맞춰 그린다. 그림은 정사각형이라 히트박스에 늘리지 않고,
     * 모든 프레임에 같은 배율을 쓰며 발 기준선을 히트박스 바닥에, 가로 중심을 히트박스 중심에 맞춘다.
     * (프레임마다 크기나 발 위치가 달라지지 않는다. 히트박스·물리는 그대로.) 실제 이미지가 없으면 false.
     */
    private boolean drawAnimatedPlayer(Graphics2D g2, int px, int py, int pw, int ph, boolean flipX) {
        if (playerAnimator == null || ph <= 0) {
            return false;
        }
        PlayerAnimator.Frame frame = playerAnimator.getCurrentFrame();
        if (playerAnimator.isFallback(frame)) {
            return false;
        }
        BufferedImage source = playerAnimator.getTexture(frame);
        if (source == null) {
            return false;
        }
        int size = Math.max(1, (int) Math.round(ph * SPRITE_CANVAS / SPRITE_REF_HEIGHT));
        long key = (1L << 40) | ((long) frame.ordinal() << 33) | ((flipX ? 1L : 0L) << 32) | (size & 0xFFFFFFFFL);
        BufferedImage sprite = playerSpriteCache.get(key);
        if (sprite == null) {
            BufferedImage scaled = SketchAssets.scale(source, size, size);
            if (flipX) {
                BufferedImage mirrored = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = mirrored.createGraphics();
                g.drawImage(scaled, size, 0, -size, size, null);
                g.dispose();
                scaled = mirrored;
            }
            sprite = scaled;
            playerSpriteCache.put(key, sprite);
        }
        int dx = px + pw / 2 - size / 2;
        int dy = py + ph - (int) Math.round(size * SPRITE_FOOT_ROW / SPRITE_CANVAS);
        g2.drawImage(sprite, dx, dy, null);
        return true;
    }

    /** 고정 지형 한 칸 그림: 스테이지 타일 그림이 있으면 그것(칸 크기와 같게), 없으면 기존 텍스처. */
    private BufferedImage terrainTile(int ts) {
        if (stageArt != null) {
            return stageArt.tile(ts);
        }
        return getScaledTerrainTile(ts, ts);
    }

    private BufferedImage getScaledTerrainTile(int w, int h) {
        if (placeholderTexture == null || w <= 0 || h <= 0) {
            return null;
        }
        long key = (((long) w & 0xFFFFL) << 16) | (h & 0xFFFFL);
        BufferedImage cached = terrainSpriteCache.get(key);
        if (cached != null) {
            return cached;
        }

        BufferedImage scaled = createOpaqueImage(w, h);
        Graphics2D g = scaled.createGraphics();
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(placeholderTexture, 0, 0, w, h, null);
        g.dispose();

        terrainSpriteCache.put(key, scaled);
        return scaled;
    }

    private BufferedImage getScaledPlayerSprite(int w, int h, boolean flipX) {
        if (w <= 0 || h <= 0) {
            return null;
        }
        PlayerAnimator.Frame frame = (playerAnimator != null)
                ? playerAnimator.getCurrentFrame()
                : PlayerAnimator.Frame.IDLE;
        BufferedImage source = (playerAnimator != null)
                ? playerAnimator.getTexture(frame)
                : placeholderTexture;
        if (source == null) {
            return null;
        }

        long key = ((long) frame.ordinal() << 33)
                | ((flipX ? 1L : 0L) << 32)
                | (((long) w & 0xFFFFL) << 16)
                | (h & 0xFFFFL);
        BufferedImage cached = playerSpriteCache.get(key);
        if (cached != null) {
            return cached;
        }

        BufferedImage scaled = createOpaqueImage(w, h);
        Graphics2D g = scaled.createGraphics();
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (flipX) {
            g.drawImage(source, w, 0, -w, h, null);
        } else {
            g.drawImage(source, 0, 0, w, h, null);
        }

        if (playerAnimator != null && playerAnimator.isFallback(frame)) {
            drawPlaceholderBadge(g, frame.placeholderTag, w, h);
        }
        g.dispose();

        playerSpriteCache.put(key, scaled);
        return scaled;
    }

    private static void drawPlaceholderBadge(Graphics2D g, String tag, int w, int h) {
        g.setFont(PLACEHOLDER_TAG_FONT);
        FontMetrics fm = g.getFontMetrics();
        int padX = 2;
        int badgeW = Math.min(w, fm.stringWidth(tag) + padX * 2);
        int badgeH = fm.getHeight();
        int x = (w - badgeW) / 2;
        int y = Math.max(0, h - badgeH);

        g.setColor(PLACEHOLDER_TAG_BG);
        g.fillRect(x, y, badgeW, badgeH);
        g.setColor(Color.WHITE);
        int textX = (w - fm.stringWidth(tag)) / 2;
        g.drawString(tag, textX, y + fm.getAscent());
    }

    private static BufferedImage createOpaqueImage(int w, int h) {
        if (GraphicsEnvironment.isHeadless()) {
            return new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        }
        GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice()
                .getDefaultConfiguration();
        return gc.createCompatibleImage(w, h, Transparency.OPAQUE);
    }

    private static BufferedImage createTranslucentImage(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
    }

    private static BufferedImage createBitmaskImage(int w, int h) {
        if (GraphicsEnvironment.isHeadless()) {
            return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        }
        GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice()
                .getDefaultConfiguration();
        return gc.createCompatibleImage(w, h, Transparency.BITMASK);
    }

    private void drawHud(Graphics2D g2, GameState state, int vx, int vy, int vw, int vh) {
        // STAGE·HP·회복·열쇠 표시는 맵 위쪽의 StageHudBar가 맡는다 (이 캔버스 바깥, 별도 영역).
        // 미니맵과 안내는 카메라 뷰포트가 아니라 캔버스의 위쪽(= HUD 바로 아래)을 기준으로 둔다:
        // 세로로 긴 창에서 뷰포트가 가운데로 내려가도 HUD와의 간격이 변하지 않는다.
        double s = uiScale();
        int top = Math.max(4, (int) Math.round(8 * s));
        if (miniMap != null) {
            // 가로는 HUD 석판 왼쪽 끝(디자인 x=12)에 맞춘다. 테두리 두께만큼 안쪽으로 들인다.
            int left = (int) Math.round((getWidth() - SketchLayout.DESIGN_W * s) / 2.0 + 12 * s) + Math.max(3, (int) Math.round(3 * s));
            miniMap.draw(g2, state, left, top + Math.max(3, (int) Math.round(3 * s)), vx, vy, vw, vh);
        }

        String statusText = statusSupplier.get();
        if (statusText != null && !statusText.isBlank()) {
            boolean intro = introActive.getAsBoolean();
            if (!drawNotice(g2, statusText, top, s, intro)) {
                ObjectRendererRegistry.drawPrompt(g2, statusText, vx + vw / 2, vy + 52);
            }
        }

        if (state.isStageCleared()) {
            drawCenterNotice(g2, vx, vy, vw, vh, clearNotice != null ? clearNotice : "STAGE CLEAR [ESC]");
        } else if (state.isDead()) {
            drawCenterNotice(g2, vx, vy, vw, vh, "GAME OVER [ESC]");
        }
    }

    /** 1280×720 기준 배율. 상단 바(StageHudBar)와 같은 값을 쓴다. */
    private double uiScale() {
        java.awt.Component parent = getParent();
        int pw = parent != null && parent.getWidth() > 0 ? parent.getWidth() : getWidth();
        int ph = parent != null && parent.getHeight() > 0 ? parent.getHeight() : getHeight();
        return SketchLayout.scaleFor(Math.max(1, pw), Math.max(1, ph));
    }

    /** 손글씨 글꼴에 없는 글자가 있으면 기본 라벨 글꼴로 대신한다. */
    private static Font noticeFont(String text, float size) {
        Font hand = GameFonts.hand(size);
        return hand.canDisplayUpTo(text) == -1 ? hand : GameFonts.label(size);
    }

    /**
     * 위쪽 가운데 석판 알림. 진입 안내(intro)는 크게, 일반 진행 알림(열쇠·회복·조건 미충족·클리어 등)은 작게. 너비는 글자 길이에 맞추고
     * 칸보다 길면 글꼴을 줄인다. 석판 그림이 없으면 false(호출하는 쪽이 기존 상자로 그린다).
     */
    private boolean drawNotice(Graphics2D g2, String text, int top, double s, boolean intro) {
        if (noticeSkin == null || !noticeSkin.available()) {
            return false;
        }
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float size = (float) ((intro ? 28 : 20) * s);
        int padX = (int) Math.round((intro ? 36 : 24) * s);
        int h = (int) Math.round((intro ? 56 : 40) * s);
        int maxW = (int) Math.round(getWidth() * (intro ? 0.5 : 0.56));
        Font font = noticeFont(text, size);
        FontMetrics fm = g.getFontMetrics(font);
        while (fm.stringWidth(text) + padX * 2 > maxW && size > 10f) {
            size -= 1f;
            font = noticeFont(text, size);
            fm = g.getFontMetrics(font);
        }
        int w = Math.min(maxW, Math.max((int) Math.round((intro ? 200 : 120) * s), fm.stringWidth(text) + padX * 2));
        int x = (getWidth() - w) / 2;
        noticeSkin.paint(g, x, top, w, h, Math.max(2, (int) Math.round(4 * s)));
        g.setFont(font);
        g.setColor(new Color(20, 20, 20));
        java.awt.geom.Rectangle2D ink = font.createGlyphVector(g.getFontRenderContext(), text).getVisualBounds();
        g.drawString(text, (float) (x + (w - ink.getWidth()) / 2.0 - ink.getX()), (float) (top + h / 2.0 - ink.getCenterY()));
        g.dispose();
        return true;
    }

    /** 화면 가운데 알림(STAGE CLEAR / ALL CLEAR / GAME OVER): 석판 위에 손글씨. 석판 그림이 없으면 기존 검은 상자. */
    private void drawCenterNotice(Graphics2D g2, int vx, int vy, int vw, int vh, String text) {
        if (noticeSkin != null && noticeSkin.available()) {
            double s = uiScale();
            Graphics2D g = (Graphics2D) g2.create();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            float size = (float) (34 * s);
            int padX = (int) Math.round(44 * s);
            int h = (int) Math.round(76 * s);
            int maxW = (int) Math.round(vw * 0.8);
            Font font = noticeFont(text, size);
            FontMetrics fm = g.getFontMetrics(font);
            while (fm.stringWidth(text) + padX * 2 > maxW && size > 12f) {
                size -= 1f;
                font = noticeFont(text, size);
                fm = g.getFontMetrics(font);
            }
            int w = Math.max((int) Math.round(260 * s), fm.stringWidth(text) + padX * 2);
            int x = vx + (vw - w) / 2;
            int y = vy + (vh - h) / 2;
            noticeSkin.paint(g, x, y, w, h, Math.max(2, (int) Math.round(5 * s)));
            g.setFont(font);
            g.setColor(new Color(20, 20, 20));
            java.awt.geom.Rectangle2D ink = font.createGlyphVector(g.getFontRenderContext(), text).getVisualBounds();
            g.drawString(text, (float) (x + (w - ink.getWidth()) / 2.0 - ink.getX()), (float) (y + h / 2.0 - ink.getCenterY()));
            g.dispose();
            return;
        }
        g2.setFont(NOTICE_FONT);
        FontMetrics fm = g2.getFontMetrics();
        int w = fm.stringWidth(text) + 40;
        int h = 50;
        int x = vx + (vw - w) / 2;
        int y = vy + (vh - h) / 2;

        g2.setColor(Color.BLACK);
        g2.fillRect(x, y, w, h);
        g2.setColor(Color.WHITE);
        g2.drawRect(x, y, w, h);
        g2.drawString(text, x + 20, y + 32);
    }
}