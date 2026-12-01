package game.ui.components;

import game.model.SaveData;
import game.model.GameState;
import game.model.ItemType;
import game.model.Stage;
import game.ui.GameFonts;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

/**
 * 맵 화면 위쪽의 상단 바. 퀴즈 화면과 같은 석판·손글씨 디자인으로 CODE ESCAPE | STAGE n | HP | 회복 × n |
 * 열쇠 있음/없음 | 학습 주제 | ESC 순서로 보여 준다(점수는 여기에 표시하지 않지만 계산·저장은 그대로). 맵 캔버스와 겹치지 않는 별도 영역(BorderLayout NORTH)이라
 * 맵의 좌표·카메라·충돌·조작에 영향을 주지 않는다. 전투용 타이머와 몬스터 HP는 없다.
 * 배경은 맵과 같은 스테이지 배경이 이어져 보이도록 맵 캔버스와 같은 그림을 쓴다.
 */
public class StageHudBar extends JPanel {

    private static final long serialVersionUID = 1L;

    /** 1280×720 기준 상단 바 높이 */
    public static final double BAR_DESIGN_H = 64;
    private static final Color INK = new Color(20, 20, 20);

    private final transient StageBackdrop backdrop;
    private int stageNumber;

    private final StonePanel mainSlab;
    private final SketchImage logo;
    private final SketchImage stageFrame;
    private final SketchLabel stageText = new SketchLabel("STAGE -", INK);
    private final SketchHearts hearts;
    private final SketchLabel potionLabel = new FallbackLabel("회복 × 0", INK);
    private final SketchLabel keyLabel = new SketchLabel("열쇠 없음", INK);
    private final SketchLabel stageName = new SketchLabel("", INK);
    private final StonePanel escSlab;
    private final SketchButton escButton;
    private final SketchLabel escLabel = new SketchLabel("ESC", INK);

    /**
     * 손글씨 글꼴에 없는 글자(예: ×)만 기본 라벨 글꼴로 대신 그리는 라벨. 한 줄, 가로·세로 가운데 맞춤이고,
     * 칸보다 길면 글꼴을 줄인다. 글자 내용(getText)은 그대로다.
     */
    private static final class FallbackLabel extends SketchLabel {
        private static final long serialVersionUID = 1L;

        private FallbackLabel(String text, Color color) {
            super(text, color);
        }

        @Override
        protected void paintComponent(Graphics g) {
            String text = getText();
            if (text.isEmpty() || getWidth() <= 0 || getHeight() <= 0) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Font main = getFont();
            float size = main.getSize2D();
            Font alt = GameFonts.label(size);
            double width = runWidth(g2, text, main, alt);
            if (width > getWidth()) {
                float shrink = (float) (getWidth() / width);
                main = main.deriveFont(size * shrink);
                alt = alt.deriveFont(size * shrink);
                width = getWidth();
            }
            FontMetrics fm = g2.getFontMetrics(main);
            float x = (float) ((getWidth() - width) / 2.0);
            // 글자 획의 실제 경계 기준 세로 가운데 (STAGE 글자와 같은 방식)
            java.awt.geom.Rectangle2D ink = main.createGlyphVector(g2.getFontRenderContext(), "회복").getVisualBounds();
            float baseline = (float) (getHeight() / 2.0 - ink.getCenterY());
            g2.setColor(getForeground());
            StringBuilder run = new StringBuilder();
            Font runFont = null;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                Font f = main.canDisplay(c) ? main : alt;
                if (runFont != null && f != runFont) {
                    x += drawRun(g2, run.toString(), runFont, x, baseline);
                    run.setLength(0);
                }
                runFont = f;
                run.append(c);
            }
            if (run.length() > 0) {
                drawRun(g2, run.toString(), runFont, x, baseline);
            }
            g2.dispose();
        }

        private static float drawRun(Graphics2D g2, String run, Font font, float x, float baseline) {
            g2.setFont(font);
            g2.drawString(run, x, baseline);
            return (float) g2.getFontMetrics(font).getStringBounds(run, g2).getWidth();
        }

        private static double runWidth(Graphics2D g2, String text, Font main, Font alt) {
            double w = 0;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                Font f = main.canDisplay(c) ? main : alt;
                w += g2.getFontMetrics(f).getStringBounds(String.valueOf(c), g2).getWidth();
            }
            return w;
        }
    }

    /** 컴포넌트와 1280 기준 사각형(x, y, w, h) */
    private record Slot(Component c, double x, double y, double w, double h) {
    }

    private final Slot[] slots;

    public StageHudBar(SketchAssets assets, StageBackdrop backdrop, Runnable onEscape) {
        super(null);
        this.backdrop = backdrop;
        setOpaque(true);
        setBackground(new Color(24, 22, 22));
        setName("stageHudBar");

        mainSlab = new StonePanel(assets);
        logo = new SketchImage(assets, SketchAssets.LOGO, 0f, 0.5f);
        stageFrame = new SketchImage(assets, SketchAssets.STAGE_FRAME, 0.5f, 0.5f);
        hearts = new SketchHearts(assets, "HP");
        escSlab = new StonePanel(assets);
        escButton = new SketchButton(assets, SketchAssets.BUTTON_EXIT, "", onEscape);
        escButton.setFocusable(false);
        escButton.setName("hudEscButton");
        stageText.setInkCentered(true);
        stageText.setMinScale(0.6);
        for (SketchLabel label : new SketchLabel[] {potionLabel, keyLabel, stageName, escLabel}) {
            label.setMinScale(0.6);
        }
        mainSlab.setName("hudSlab");
        stageText.setName("hudStage");
        hearts.setName("hudHearts");
        potionLabel.setName("hudPotion");
        keyLabel.setName("hudKey");
        stageName.setName("hudStageName");
        escLabel.setName("hudEscLabel");

        // 먼저 붙인 것이 위에 그려진다: 글자·버튼 → 로고·틀 → 석판
        slots = new Slot[] {
                new Slot(stageText, 276, 14, 118, 36),
                new Slot(hearts, 424, 14, 170, 36),
                new Slot(potionLabel, 622, 14, 120, 36),
                new Slot(keyLabel, 770, 14, 130, 36),
                new Slot(stageName, 928, 14, 224, 36),
                new Slot(escLabel, 1226, 12, 44, 40),
                new Slot(escButton, 1184, 12, 40, 40),
                new Slot(stageFrame, 264, 12, 142 * 0.9, 40),
                new Slot(logo, 30, 16, 224, 32),
                new Slot(mainSlab, 12, 6, 1148, 52),
                new Slot(escSlab, 1176, 6, 92, 52),
        };
        for (Slot slot : slots) {
            add(slot.c());
        }
        for (SketchLabel label : new SketchLabel[] {potionLabel, keyLabel, stageName}) {
            label.setCentered(true);
        }
    }

    /** 현재 게임 상태로 표시 값을 갱신한다 (값이 같으면 다시 그리지 않는다). */
    public void update(GameState state) {
        if (state == null) {
            return;
        }
        Stage stage = state.getStage();
        int number = stage != null ? stage.getNumber() : 0;
        if (number != stageNumber) {
            stageNumber = number;
            repaint();
        }
        setIfChanged(stageText, "STAGE " + SaveData.displayStageNo(number));
        if (hearts.getHp() != state.getHp() || hearts.getMaxHp() != state.getMaxHp()) {
            hearts.setHp(state.getHp(), state.getMaxHp());
        }
        setIfChanged(potionLabel, "회복 × " + state.getItemCount(ItemType.HEALTH_POTION));
        setIfChanged(keyLabel, state.getItemCount(ItemType.KEY) > 0 ? "열쇠 있음" : "열쇠 없음");
        setIfChanged(stageName, topicOf(stage));
    }

    /** 학습 주제: 스테이지 데이터의 주제(없으면 제목). */
    private static String topicOf(Stage stage) {
        if (stage == null) {
            return "";
        }
        String concept = stage.getConcept();
        if (concept != null && !concept.isBlank()) {
            return concept;
        }
        return stage.getTitle() != null ? stage.getTitle() : "";
    }

    private static void setIfChanged(SketchLabel label, String text) {
        if (!text.equals(label.getText())) {
            label.setText(text);
        }
    }

    /** 이 바에 필요한 높이: 맵 영역 전체(부모) 크기에 맞춘 배율로 정한다. */
    @Override
    public Dimension getPreferredSize() {
        double s = scale();
        return new Dimension(super.getPreferredSize().width, Math.max(24, (int) Math.round(BAR_DESIGN_H * s)));
    }

    private double scale() {
        Component parent = getParent();
        if (parent != null && parent.getWidth() > 0 && parent.getHeight() > 0) {
            return SketchLayout.scaleFor(parent.getWidth(), parent.getHeight());
        }
        return 1.0;
    }

    @Override
    public void doLayout() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        double s = scale();
        double offX = (w - SketchLayout.DESIGN_W * s) / 2.0;
        for (Slot slot : slots) {
            int x = (int) Math.round(offX + slot.x() * s);
            int y = (int) Math.round(slot.y() * s);
            int right = (int) Math.round(offX + (slot.x() + slot.w()) * s);
            int bottom = (int) Math.round((slot.y() + slot.h()) * s);
            slot.c().setBounds(new Rectangle(x, y, Math.max(1, right - x), Math.max(1, bottom - y)));
        }
        stageText.setFont(GameFonts.hand((float) (26 * s)));
        for (SketchLabel label : new SketchLabel[] {potionLabel, keyLabel, stageName}) {
            label.setFont(GameFonts.hand((float) (24 * s)));
        }
        escLabel.setFont(GameFonts.hand((float) (22 * s)));
        hearts.setFont(GameFonts.hand((float) (24 * s)));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth();
        int h = getHeight();
        Component parent = getParent();
        if (backdrop != null && parent != null && w > 0 && parent.getHeight() > 0) {
            BufferedImage bg = backdrop.get(stageNumber, w, parent.getHeight());
            if (bg != null) {
                g.drawImage(bg, 0, 0, null);
                return;
            }
        }
        g.setColor(getBackground());
        g.fillRect(0, 0, w, h);
    }

    /** ESC 버튼 (테스트용) */
    public JComponent escButton() {
        return escButton;
    }
}
