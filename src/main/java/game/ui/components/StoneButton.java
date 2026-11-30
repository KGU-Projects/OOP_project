package game.ui.components;

import game.audio.AudioManager;
import game.audio.AudioManager.Sound;
import game.ui.GameFonts;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 석판 모양 메뉴 버튼. 기본·hover·pressed 이미지가 따로 있고(title/button_*.png), 글자는 손글씨 글꼴로 그린다.
 * 진짜 JButton이라 마우스·키보드(Space/Enter, 위/아래 화살표로 이동)로 조작되고 포커스 표시가 나온다.
 * 이미지는 크기가 바뀔 때만 다시 줄이며, 그릴 때마다 파일을 읽지 않는다.
 */
public class StoneButton extends JButton {

    private static final long serialVersionUID = 1L;

    public static final String NORMAL = "title/button_normal.png";
    public static final String HOVER = "title/button_hover.png";
    public static final String PRESSED = "title/button_pressed.png";

    private static final Color INK = new Color(30, 28, 26);
    private static final Color FOCUS_RING = new Color(255, 236, 170);
    /** 버튼 높이 대비 글자 크기 */
    private static final double FONT_RATIO = 0.5;

    private final transient SketchAssets assets;
    private final Map<String, BufferedImage> scaled = new HashMap<>();

    public StoneButton(SketchAssets assets, String text, Runnable onClick) {
        super(text);
        this.assets = assets;
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setForeground(INK);
        setPreferredSize(new Dimension(360, 72));
        if (onClick != null) {
            addActionListener(e -> {
                AudioManager.getInstance().play(Sound.BUTTON);
                onClick.run();
            });
        }
        // 위/아래 화살표로 메뉴 사이를 이동 (Enter/Space는 JButton 기본 동작)
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "nextButton");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "previousButton");
        getActionMap().put("nextButton", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                transferFocus();
            }
        });
        getActionMap().put("previousButton", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                transferFocusBackward();
            }
        });
    }

    /** 지금 상태(pressed > hover > 기본)에 맞는 이미지 파일 */
    String currentImageFile() {
        if (isEnabled() && getModel().isPressed() && getModel().isArmed()) {
            return PRESSED;
        }
        if (isEnabled() && getModel().isRollover()) {
            return HOVER;
        }
        return NORMAL;
    }

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);

        boolean pressed = isEnabled() && getModel().isPressed() && getModel().isArmed();
        BufferedImage img = image(currentImageFile(), w, h);
        if (img != null) {
            g2.drawImage(img, 0, 0, null);
        } else {
            g2.setColor(new Color(150, 142, 134));
            g2.fillRect(0, 0, w, h);
        }

        // 글자: 글자 획의 실제 경계를 칸 가운데에 맞춘다. 눌리면 살짝 내려간다.
        String text = getText();
        if (text != null && !text.isEmpty()) {
            float size = (float) (h * FONT_RATIO);
            java.awt.Font font = GameFonts.hand(size);
            double maxW = w * 0.8;
            Rectangle2D ink = font.createGlyphVector(g2.getFontRenderContext(), text).getVisualBounds();
            if (ink.getWidth() > maxW) {
                font = font.deriveFont((float) (size * maxW / ink.getWidth()));
                ink = font.createGlyphVector(g2.getFontRenderContext(), text).getVisualBounds();
            }
            g2.setFont(font);
            g2.setColor(isEnabled() ? getForeground() : new Color(110, 106, 102));
            float tx = (float) (w / 2.0 - ink.getCenterX());
            float ty = (float) (h / 2.0 - ink.getCenterY()) + (pressed ? Math.max(1, h / 36) : 0);
            g2.drawString(text, tx, ty);
        }

        if (isFocusOwner()) {
            g2.setColor(FOCUS_RING);
            g2.setStroke(new BasicStroke(Math.max(2f, h / 28f)));
            int inset = Math.max(2, h / 14);
            g2.drawRoundRect(inset, inset, w - 2 * inset - 1, h - 2 * inset - 1, h / 4, h / 4);
        }
        g2.dispose();
    }

    private BufferedImage image(String file, int w, int h) {
        String key = file + '|' + w + 'x' + h;
        BufferedImage cached = scaled.get(key);
        if (cached != null) {
            return cached;
        }
        Optional<BufferedImage> src = assets.loader().get(file);
        if (src.isEmpty()) {
            return null;
        }
        if (scaled.size() > 24) {
            scaled.clear();
        }
        BufferedImage out = SketchAssets.scale(src.get(), w, h);
        scaled.put(key, out);
        return out;
    }
}
