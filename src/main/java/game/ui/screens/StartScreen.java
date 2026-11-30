package game.ui.screens;

import game.audio.AudioSettingsDialog;
import game.common.ScreenType;
import game.ui.BaseScreen;
import game.ui.ImageLoader;
import game.ui.ScreenManager;
import game.ui.components.ControlsDialog;
import game.ui.components.SketchAssets;
import game.ui.components.SketchImage;
import game.ui.components.SketchLayout;
import game.ui.components.SketchLayout.Spec;
import game.ui.components.StoneButton;
import game.ui.components.StonePanel;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 시작 화면. 1280×720 기준 좌표(SketchLayout)로 왼쪽 위 로고 석판, 왼쪽 세로 메뉴 4개, 오른쪽 주인공을 배치한다.
 * 시안 이미지를 통째로 깔지 않고, 벽돌 배경·로고·석판·주인공·버튼을 각각 따로 그린다. 메뉴는 진짜 버튼이다.
 */
public class StartScreen extends BaseScreen {

    private static final String BACKGROUND_IMAGE = "title/title_background.png";
    /** 새 배경이 없을 때 쓰는 기존 배경 */
    private static final String FALLBACK_BACKGROUND_IMAGE = "start-wallpaper.png";
    private static final String HERO_IMAGE = "title/title_hero.png";

    private static final Spec LOGO_SLAB = SketchLayout.left(65, 70, 560, 145);
    private static final Spec LOGO = SketchLayout.left(97, 100, 496, 85);
    private static final double MENU_X = 165;
    private static final double MENU_W = 360;
    private static final double MENU_H = 72;
    private static final double MENU_Y0 = 268;
    private static final double MENU_STEP = 91;
    private static final Spec HERO = SketchLayout.left(735, 180, 450, 506);

    private record MenuItem(String label, Runnable action) {
    }

    private final ImageLoader loader;
    private final SketchAssets assets;
    private final List<StoneButton> menuButtons = new ArrayList<>();

    public StartScreen(ScreenManager screenManager) {
        this(screenManager, new ImageLoader());
    }

    public StartScreen(ScreenManager screenManager, ImageLoader imageLoader) {
        super(screenManager, new BorderLayout());
        this.loader = (imageLoader != null) ? imageLoader : new ImageLoader();
        this.assets = new SketchAssets(loader);
        initUI();
    }

    private void initUI() {
        SketchLayout layout = new SketchLayout();
        TitleStage stage = new TitleStage(layout);

        // 먼저 붙인 것이 위에 그려진다: 글자·버튼 → 로고 → 석판 → 주인공
        List<MenuItem> menuItems = List.of(
                new MenuItem("시작", () -> screenManager.show(ScreenType.GAME)),
                new MenuItem("불러오기", () -> screenManager.show(ScreenType.LOAD)),
                new MenuItem("오디오 설정", () -> AudioSettingsDialog.show(panel)),
                new MenuItem("종료", () -> System.exit(0)));
        for (int i = 0; i < menuItems.size(); i++) {
            MenuItem item = menuItems.get(i);
            StoneButton button = new StoneButton(assets, item.label(), item.action());
            button.setName("menu" + i);
            menuButtons.add(button);
            stage.add(button, SketchLayout.left(MENU_X, MENU_Y0 + i * MENU_STEP, MENU_W, MENU_H));
        }
        // 조작 방법: 기본 메뉴 4개 아래의 작은 보조 버튼 (메뉴 구성·순서는 그대로)
        StoneButton controls = new StoneButton(assets, "조작 방법", () -> ControlsDialog.show(panel));
        controls.setName("controlsButton");
        stage.add(controls, SketchLayout.left(MENU_X + 60, MENU_Y0 + 4 * MENU_STEP - 6, MENU_W - 120, 52));
        SketchImage logo = new SketchImage(assets, SketchAssets.LOGO, 0.5f, 0.5f);
        logo.setName("logo");
        stage.add(logo, LOGO);
        StonePanel slab = new StonePanel(assets);
        slab.setName("logoSlab");
        stage.add(slab, LOGO_SLAB);
        SketchImage hero = new SketchImage(assets, HERO_IMAGE, 0.5f, 1f);
        hero.setName("hero");
        stage.add(hero, HERO);

        panel.add(stage, BorderLayout.CENTER);
    }

    @Override
    public void onEnter() {
        // 키보드로 바로 고를 수 있게 첫 메뉴에 포커스를 둔다
        SwingUtilities.invokeLater(() -> {
            if (!menuButtons.isEmpty()) {
                menuButtons.get(0).requestFocusInWindow();
            }
        });
    }

    /** 메뉴 버튼(테스트용): 순서는 시작, 불러오기, 오디오 설정, 종료 */
    List<StoneButton> menuButtons() {
        return List.copyOf(menuButtons);
    }

    /** 벽돌 배경을 깔고 그 위에 SketchLayout으로 요소를 놓는 바탕. 배경은 창을 가득 채우도록(cover) 비율을 지켜 키운다. */
    private final class TitleStage extends JPanel {
        private static final long serialVersionUID = 1L;
        private transient BufferedImage cachedBg;
        private int cachedW = -1;
        private int cachedH = -1;

        TitleStage(SketchLayout layout) {
            super(layout);
            setOpaque(true);
            setBackground(Color.BLACK);
            setName("titleStage");
        }

        void add(JComponent c, Spec spec) {
            super.add(c, spec);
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
            if (w <= 0 || h <= 0) {
                return null;
            }
            if (cachedBg != null && cachedW == w && cachedH == h) {
                return cachedBg;
            }
            Optional<BufferedImage> src = loader.get(BACKGROUND_IMAGE);
            if (src.isEmpty()) {
                src = loader.get(FALLBACK_BACKGROUND_IMAGE);
            }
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
            cachedBg = out;
            cachedW = w;
            cachedH = h;
            return out;
        }
    }
}