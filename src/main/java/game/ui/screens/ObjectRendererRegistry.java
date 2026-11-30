package game.ui.screens;

import game.model.GameState;
import game.model.object.GameObject;
import game.model.object.ObjectType;
import game.ui.Camera;
import game.ui.ImageLoader;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * ObjectType별 렌더러 전략.
 */
final class ObjectRendererRegistry {

    private static final Font TAG_FONT = new Font(Font.MONOSPACED, Font.BOLD, 12);
    private static final String MONSTER_TEXTURE = "monster.png";
    private static final String BOX_TEXTURE = "block-box.png";
    private static final String TERRAIN_TEXTURE = "block-terrain.png";
    private static final String BUTTON_TEXTURE = "text-bg.png";
    private static final String BOSS_TEXTURE = "portrait_king.png";

    @FunctionalInterface
    interface Renderer {
        void render(Graphics2D g2, GameObject obj, GameState state, Camera camera, boolean nearby);
    }

    private final Map<ObjectType, Renderer> renderers = new EnumMap<>(ObjectType.class);

    static ObjectRendererRegistry createMonochromeDefault() {
        return createTexturedDefault(new ImageLoader());
    }

    static ObjectRendererRegistry createTexturedDefault(ImageLoader loader) {
        return createTexturedDefault(loader, null);
    }

    /**
     * art가 있으면 몬스터(골렘)·상자·미믹(같은 외형)·출구·이동 발판을 StageArt의 실제 그림으로, 함정은 화면에 그리지 않는다.
     * (임시 글자 M/S/D/A는 그리지 않는다. 함정 발동·상호작용 등 규칙은 모델이 하므로 그대로다.)
     */
    static ObjectRendererRegistry createTexturedDefault(ImageLoader loader, StageArt art) {
        ImageLoader imgLoader = (loader != null) ? loader : new ImageLoader();
        BufferedImage monsterTexture = imgLoader.get(MONSTER_TEXTURE).orElse(null);
        BufferedImage boxTexture = imgLoader.get(BOX_TEXTURE).orElse(null);
        BufferedImage platformTexture = imgLoader.get(TERRAIN_TEXTURE).orElse(null);
        BufferedImage buttonTexture = imgLoader.get(BUTTON_TEXTURE).orElse(null);
        BufferedImage bossTexture = imgLoader.get(BOSS_TEXTURE).orElse(null);

        ObjectRendererRegistry registry = new ObjectRendererRegistry();
        Map<ObjectType, Map<Long, BufferedImage>> caches = new EnumMap<>(ObjectType.class);
        for (ObjectType type : ObjectType.values()) {
            caches.put(type, new HashMap<>());
        }

        registry.register(ObjectType.MONSTER,
                (g2, obj, state, camera, nearby) -> renderMonster(g2, obj, state, camera, nearby, monsterTexture,
                        caches.get(ObjectType.MONSTER)));
        registry.register(ObjectType.CHEST,
                (g2, obj, state, camera, nearby) -> renderBox(g2, obj, state, camera, nearby, boxTexture,
                        caches.get(ObjectType.CHEST)));
        registry.register(ObjectType.MIMIC,
                (g2, obj, state, camera, nearby) -> renderBox(g2, obj, state, camera, nearby, boxTexture,
                        caches.get(ObjectType.MIMIC)));
        registry.register(ObjectType.TRAP,
                (g2, obj, state, camera, nearby) -> renderTrap(g2, obj, state, camera));
        registry.register(ObjectType.EXIT,
                (g2, obj, state, camera, nearby) -> renderExit(g2, obj, state, camera));
        registry.register(ObjectType.MOVE_PLATFORM,
                (g2, obj, state, camera, nearby) -> renderMovePlatform(g2, obj, state, camera, platformTexture,
                        caches.get(ObjectType.MOVE_PLATFORM)));

        registry.register(ObjectType.BUTTON,
                (g2, obj, state, camera, nearby) -> renderButton(g2, obj, state, camera, nearby, buttonTexture,
                        caches.get(ObjectType.BUTTON)));
        registry.register(ObjectType.DOOR,
                (g2, obj, state, camera, nearby) -> renderDoor(g2, obj, state, camera));
        registry.register(ObjectType.KEY,
                (g2, obj, state, camera, nearby) -> renderKey(g2, obj, state, camera));
        registry.register(ObjectType.ITEM,
                (g2, obj, state, camera, nearby) -> renderItem(g2, obj, state, camera));
        registry.register(ObjectType.BOSS,
                (g2, obj, state, camera, nearby) -> renderBoss(g2, obj, state, camera, nearby, bossTexture,
                        caches.get(ObjectType.BOSS)));
        if (art != null) {
            registerArt(registry, art);
        }
        return registry;
    }

    private static void registerArt(ObjectRendererRegistry registry, StageArt art) {
        registry.register(ObjectType.MONSTER, (g2, obj, state, camera, nearby) -> {
            int px = camera.worldToScreenX(obj.getEffectiveX(state));
            int py = camera.worldToScreenY(obj.getEffectiveY(state));
            int pw = camera.toPixels(obj.getWidth());
            art.drawGolem(g2, px, py, pw, camera.toPixels(obj.getHeight()));
            if (nearby) { // main의 몬스터 렌더링과 같은 접근 안내
                drawPrompt(g2, obj.getInteractPrompt(), px + pw / 2, py - 6);
            }
        });
        Renderer chest = (g2, obj, state, camera, nearby) -> {
            int px = camera.worldToScreenX(obj.getEffectiveX(state));
            int py = camera.worldToScreenY(obj.getEffectiveY(state));
            int pw = camera.toPixels(obj.getWidth());
            int ph = camera.toPixels(obj.getHeight());
            art.drawChest(g2, px, py, pw, ph, state.isObjectResolved(obj.getId()));
            if (nearby) {
                drawPrompt(g2, obj.getInteractPrompt(), px + pw / 2, py - 6);
            }
        };
        // 일반 상자와 미믹은 전투 전에 구분할 수 없도록 완전히 같은 그림·같은 코드로 그린다
        registry.register(ObjectType.CHEST, chest);
        registry.register(ObjectType.MIMIC, chest);
        registry.register(ObjectType.TRAP, (g2, obj, state, camera, nearby) -> {
        });
        registry.register(ObjectType.EXIT, (g2, obj, state, camera, nearby) -> art.drawDoor(g2,
                camera.worldToScreenX(obj.getEffectiveX(state)), camera.worldToScreenY(obj.getEffectiveY(state)),
                camera.toPixels(obj.getWidth()), camera.toPixels(obj.getHeight())));
        registry.register(ObjectType.MOVE_PLATFORM, (g2, obj, state, camera, nearby) -> art.drawPlatform(g2,
                camera.worldToScreenX(obj.getEffectiveX(state)), camera.worldToScreenY(obj.getEffectiveY(state)),
                camera.toPixels(obj.getWidth()), camera.toPixels(obj.getHeight())));
    }


    void register(ObjectType type, Renderer renderer) {
        renderers.put(type, renderer);
    }

    void render(Graphics2D g2, GameObject obj, GameState state, Camera camera, boolean nearby) {
        if (!obj.isVisible(state)) {
            return;
        }
        Renderer renderer = renderers.get(obj.getType());
        if (renderer != null) {
            renderer.render(g2, obj, state, camera, nearby);
        }
    }

    private static BufferedImage getScaledOpaque(BufferedImage src, Map<Long, BufferedImage> cache,
            int w, int h, int alphaPercent) {
        if (src == null || w <= 0 || h <= 0) {
            return null;
        }
        long key = (((long) w & 0xFFFFL) << 32) | (((long) h & 0xFFFFL) << 16) | (alphaPercent & 0xFFFFL);
        BufferedImage cached = cache.get(key);
        if (cached != null) {
            return cached;
        }

        BufferedImage scaled;
        if (GraphicsEnvironment.isHeadless()) {
            scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        } else {
            GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice()
                    .getDefaultConfiguration();
            scaled = gc.createCompatibleImage(w, h, Transparency.OPAQUE);
        }

        Graphics2D g = scaled.createGraphics();
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (alphaPercent < 100) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alphaPercent / 100f));
        }
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();

        cache.put(key, scaled);
        return scaled;
    }

    private static BufferedImage getScaledTranslucent(BufferedImage src, Map<Long, BufferedImage> cache,
            int w, int h) {
        if (src == null || w <= 0 || h <= 0) {
            return null;
        }
        long key = (1L << 48) | (((long) w & 0xFFFFL) << 32) | (((long) h & 0xFFFFL) << 16);
        BufferedImage cached = cache.get(key);
        if (cached != null) {
            return cached;
        }

        BufferedImage scaled;
        if (GraphicsEnvironment.isHeadless()) {
            scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        } else {
            GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice()
                    .getDefaultConfiguration();
            scaled = gc.createCompatibleImage(w, h, Transparency.TRANSLUCENT);
        }

        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();

        cache.put(key, scaled);
        return scaled;
    }

    private static void drawTexture(Graphics2D g2, BufferedImage src, Map<Long, BufferedImage> cache,
            int x, int y, int w, int h, int alphaPercent) {
        BufferedImage scaled = getScaledOpaque(src, cache, w, h, alphaPercent);
        if (scaled != null) {
            g2.drawImage(scaled, x, y, null);
        }
    }

    private static void drawTranslucentSprite(Graphics2D g2, BufferedImage src, Map<Long, BufferedImage> cache,
            int x, int y, int w, int h) {
        BufferedImage scaled = getScaledTranslucent(src, cache, w, h);
        if (scaled != null) {
            g2.drawImage(scaled, x, y, null);
        }
    }

    private static void renderMonster(Graphics2D g2, GameObject obj, GameState state, Camera camera, boolean nearby,
            BufferedImage texture, Map<Long, BufferedImage> cache) {
        int px = camera.worldToScreenX(obj.getEffectiveX(state));
        int py = camera.worldToScreenY(obj.getEffectiveY(state));
        int pw = camera.toPixels(obj.getWidth());
        int ph = camera.toPixels(obj.getHeight());

        if (texture != null) {
            drawTranslucentSprite(g2, texture, cache, px, py, pw, ph);
        } else {
            g2.setColor(new Color(220, 70, 70));
            g2.fillRect(px + 2, py + 2, pw - 4, ph - 4);
            g2.setColor(Color.WHITE);
            g2.drawRect(px + 2, py + 2, pw - 5, ph - 5);
        }
        if (nearby) {
            drawPrompt(g2, obj.getInteractPrompt(), px + pw / 2, py - 6);
        }
    }

    private static void renderBox(Graphics2D g2, GameObject obj, GameState state, Camera camera, boolean nearby,
            BufferedImage texture, Map<Long, BufferedImage> cache) {
        int px = camera.worldToScreenX(obj.getEffectiveX(state));
        int py = camera.worldToScreenY(obj.getEffectiveY(state));
        int pw = camera.toPixels(obj.getWidth());
        int ph = camera.toPixels(obj.getHeight());

        if (texture != null) {
            int alpha = state.isObjectResolved(obj.getId()) ? 35 : 100;
            drawTexture(g2, texture, cache, px + 4, py + 4, pw - 8, ph - 8, alpha);
        } else {
            g2.setColor(Color.WHITE);
            if (state.isObjectResolved(obj.getId())) {
                g2.drawRect(px + 4, py + 4, pw - 9, ph - 9);
            } else {
                g2.fillRect(px + 4, py + 4, pw - 8, ph - 8);
            }
        }
        if (nearby) {
            drawPrompt(g2, obj.getInteractPrompt(), px + pw / 2, py - 6);
        }
    }

    private static void renderTrap(Graphics2D g2, GameObject obj, GameState state, Camera camera) {
        int px = camera.worldToScreenX(obj.getEffectiveX(state));
        int py = camera.worldToScreenY(obj.getEffectiveY(state));
        int pw = camera.toPixels(obj.getWidth());
        int ph = camera.toPixels(obj.getHeight());

        g2.setColor(new Color(235, 160, 50));
        g2.drawRect(px + 4, py + 4, pw - 9, ph - 9);
    }

    private static void renderExit(Graphics2D g2, GameObject obj, GameState state, Camera camera) {
        int px = camera.worldToScreenX(obj.getEffectiveX(state));
        int py = camera.worldToScreenY(obj.getEffectiveY(state));
        int pw = camera.toPixels(obj.getWidth());
        int ph = camera.toPixels(obj.getHeight());

        g2.setColor(new Color(80, 230, 120));
        g2.drawRect(px + 2, py + 2, pw - 5, ph - 5);
        g2.drawRect(px + 5, py + 5, pw - 11, ph - 11);
    }

    private static void renderMovePlatform(Graphics2D g2, GameObject obj, GameState state, Camera camera,
            BufferedImage texture, Map<Long, BufferedImage> cache) {
        int px = camera.worldToScreenX(obj.getEffectiveX(state));
        int py = camera.worldToScreenY(obj.getEffectiveY(state));
        int pw = camera.toPixels(obj.getWidth());
        int ph = camera.toPixels(obj.getHeight());

        if (texture != null) {
            drawTexture(g2, texture, cache, px, py, pw, ph, 100);
            return;
        }

        g2.setColor(Color.WHITE);
        g2.fillRect(px, py, pw, ph);
        g2.setColor(Color.BLACK);
        g2.drawRect(px, py, pw - 1, ph - 1);
    }

    private static void renderButton(Graphics2D g2, GameObject obj, GameState state, Camera camera, boolean nearby,
            BufferedImage texture, Map<Long, BufferedImage> cache) {
        int px = camera.worldToScreenX(obj.getEffectiveX(state));
        int py = camera.worldToScreenY(obj.getEffectiveY(state));
        int pw = camera.toPixels(obj.getWidth());
        int ph = camera.toPixels(obj.getHeight());

        if (texture != null) {
            int alpha = obj.canInteract(state) ? 100 : 35;
            drawTexture(g2, texture, cache, px + 4, py + 4, pw - 8, ph - 8, alpha);
        } else {
            g2.setColor(Color.WHITE);
            if (!obj.canInteract(state)) {
                g2.drawRect(px + 4, py + 4, pw - 9, ph - 9);
            } else {
                g2.fillRect(px + 4, py + 4, pw - 8, ph - 8);
            }
        }
        if (nearby) {
            drawPrompt(g2, obj.getInteractPrompt(), px + pw / 2, py - 6);
        }
    }

    private static void renderDoor(Graphics2D g2, GameObject obj, GameState state, Camera camera) {
        int px = camera.worldToScreenX(obj.getEffectiveX(state));
        int py = camera.worldToScreenY(obj.getEffectiveY(state));
        int pw = camera.toPixels(obj.getWidth());
        int ph = camera.toPixels(obj.getHeight());

        g2.setColor(Color.WHITE);
        if (!obj.isSolid(state)) {
            g2.drawRect(px + 2, py + 2, pw - 5, ph - 5);
        } else {
            g2.fillRect(px + 2, py + 2, pw - 4, ph - 4);
            g2.setColor(Color.BLACK);
            g2.drawLine(px + 2, py + 2, px + pw - 3, py + ph - 3);
            g2.drawLine(px + pw - 3, py + 2, px + 2, py + ph - 3);
        }
    }

    private static void renderKey(Graphics2D g2, GameObject obj, GameState state, Camera camera) {
        int px = camera.worldToScreenX(obj.getEffectiveX(state));
        int py = camera.worldToScreenY(obj.getEffectiveY(state));
        int pw = camera.toPixels(obj.getWidth());
        int ph = camera.toPixels(obj.getHeight());

        g2.setColor(new Color(255, 215, 70));
        g2.fillRect(px + 6, py + 6, pw - 12, ph - 12);
    }

    private static void renderItem(Graphics2D g2, GameObject obj, GameState state, Camera camera) {
        int px = camera.worldToScreenX(obj.getEffectiveX(state));
        int py = camera.worldToScreenY(obj.getEffectiveY(state));
        int pw = camera.toPixels(obj.getWidth());
        int ph = camera.toPixels(obj.getHeight());

        g2.setColor(new Color(110, 210, 255));
        g2.drawRect(px + 6, py + 6, pw - 13, ph - 13);
    }

    private static void renderBoss(Graphics2D g2, GameObject obj, GameState state, Camera camera, boolean nearby,
            BufferedImage texture, Map<Long, BufferedImage> cache) {
        int px = camera.worldToScreenX(obj.getEffectiveX(state));
        int py = camera.worldToScreenY(obj.getEffectiveY(state));
        int pw = camera.toPixels(obj.getWidth());
        int ph = camera.toPixels(obj.getHeight());

        if (texture != null) {
            drawTranslucentSprite(g2, texture, cache, px, py, pw, ph);
        } else {
            g2.setColor(Color.WHITE);
            g2.fillRect(px + 2, py + 2, pw - 4, ph - 4);
        }
        if (nearby) {
            drawPrompt(g2, obj.getInteractPrompt(), px + pw / 2, py - 6);
        }
    }

    static void drawPrompt(Graphics2D g2, String text, int cx, int bottomY) {
        if (text == null || text.isBlank()) {
            return;
        }
        g2.setFont(TAG_FONT);
        FontMetrics fm = g2.getFontMetrics();
        int w = fm.stringWidth(text) + 10;
        int h = 18;
        int x = cx - w / 2;
        int y = bottomY - h;

        g2.setColor(Color.BLACK);
        g2.fillRect(x, y, w, h);
        g2.setColor(Color.WHITE);
        g2.drawRect(x, y, w, h);
        g2.drawString(text, x + 5, y + 13);
    }
}