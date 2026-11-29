package game.ui.screens;

import game.common.ScreenType;
import game.model.Cutscene;
import game.model.CutsceneFrame;
import game.repository.CutsceneRepository;
import game.ui.BaseScreen;
import game.ui.ImageLoader;
import game.ui.ScreenManager;
import game.ui.components.GameButton;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Optional;

/** 컷신 재생 화면. */
public class CutsceneScreen extends BaseScreen {

    private static final int TYPE_DELAY_MS = 28;
    private static final Color BG = Color.BLACK;
    private static final Color FG = Color.WHITE;
    private static final String PORTRAIT_PLAYER = "portrait_player.png";
    private static final String PORTRAIT_KING = "portrait_king.png";
    private static final String TEXT_UI_IMAGE = "text_bg.png";

    private final CutsceneRepository cutsceneRepository;
    private final ImageLoader imageLoader;
    private final BufferedImage textUiTexture;

    private final BackdropPanel backdropPanel;
    private final PortraitPanel portraitPanel;
    private final TexturedDialogueBox dialogueBox;
    private final TexturedLabel speakerLabel;
    private final JLabel progressLabel = new JLabel(" ", SwingConstants.LEFT);
    private final JLabel hintLabel = new JLabel(" ", SwingConstants.RIGHT);
    private final JTextArea dialogueArea = new JTextArea();
    private final Timer typeTimer;

    private Cutscene currentCutscene;
    private int frameIndex;
    private String fullDialogue = "";
    private int charIndex;
    private Runnable onComplete;
    private boolean finished;

    public CutsceneScreen(ScreenManager screenManager, CutsceneRepository cutsceneRepository) {
        this(screenManager, cutsceneRepository, new ImageLoader());
    }

    public CutsceneScreen(ScreenManager screenManager, CutsceneRepository cutsceneRepository, ImageLoader imageLoader) {
        super(screenManager, new BorderLayout());
        this.cutsceneRepository = cutsceneRepository;
        this.imageLoader = (imageLoader != null) ? imageLoader : new ImageLoader();
        this.textUiTexture = this.imageLoader.get(TEXT_UI_IMAGE).orElse(null);
        this.backdropPanel = new BackdropPanel();
        this.portraitPanel = new PortraitPanel();
        this.dialogueBox = new TexturedDialogueBox(textUiTexture);
        this.speakerLabel = new TexturedLabel(" ", textUiTexture);
        this.typeTimer = new Timer(TYPE_DELAY_MS, e -> onTypeTick());
        this.typeTimer.setCoalesce(true);

        initUI();
        setupInputs();
    }

    public void play(String cutsceneId, Runnable onComplete) {
        Optional<Cutscene> found = (cutsceneRepository != null)
                ? cutsceneRepository.findById(cutsceneId)
                : Optional.empty();
        if (found.isEmpty()) {
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }
        play(found.get(), onComplete);
    }

    public void play(Cutscene cutscene, Runnable onComplete) {
        if (cutscene == null || cutscene.size() == 0) {
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }
        this.currentCutscene = cutscene;
        this.frameIndex = 0;
        this.onComplete = onComplete;
        this.finished = false;

        screenManager.show(ScreenType.CUTSCENE);
        showFrame(0);
    }

    private void initUI() {
        backdropPanel.setLayout(new BorderLayout());
        backdropPanel.setBorder(new EmptyBorder(24, 36, 28, 36));

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        topBar.setOpaque(false);
        GameButton skipButton = new GameButton("SKIP [ESC]", textUiTexture, true, this::finish);
        skipButton.setPreferredSize(new Dimension(150, 40));
        skipButton.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
        skipButton.setBackground(BG);
        skipButton.setForeground(FG);
        skipButton.setBorder(new LineBorder(FG, 2));
        topBar.add(skipButton);
        backdropPanel.add(topBar, BorderLayout.NORTH);

        JPanel bottomWrapper = new JPanel(new BorderLayout(0, 6));
        bottomWrapper.setOpaque(false);

        JPanel speakerRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        speakerRow.setOpaque(false);
        speakerLabel.setFont(new Font(Font.MONOSPACED, Font.BOLD, 17));
        speakerLabel.setForeground(FG);
        speakerLabel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(FG, 2),
                new EmptyBorder(6, 16, 6, 16)));
        speakerRow.add(speakerLabel);
        bottomWrapper.add(speakerRow, BorderLayout.NORTH);

        dialogueBox.setPreferredSize(new Dimension(0, 200));
        dialogueBox.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(FG, 2),
                new EmptyBorder(16, 20, 14, 24)));

        portraitPanel.setPreferredSize(new Dimension(164, 164));
        portraitPanel.setVisible(false);
        dialogueBox.add(portraitPanel, BorderLayout.WEST);

        JPanel textContent = new JPanel(new BorderLayout(0, 10));
        textContent.setOpaque(false);

        dialogueArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 19));
        dialogueArea.setForeground(FG);
        dialogueArea.setOpaque(false);
        dialogueArea.setEditable(false);
        dialogueArea.setFocusable(false);
        dialogueArea.setLineWrap(true);
        dialogueArea.setWrapStyleWord(false);
        textContent.add(dialogueArea, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        progressLabel.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
        progressLabel.setForeground(FG);
        hintLabel.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        hintLabel.setForeground(FG);
        footer.add(progressLabel, BorderLayout.WEST);
        footer.add(hintLabel, BorderLayout.EAST);
        textContent.add(footer, BorderLayout.SOUTH);

        dialogueBox.add(textContent, BorderLayout.CENTER);
        bottomWrapper.add(dialogueBox, BorderLayout.CENTER);
        backdropPanel.add(bottomWrapper, BorderLayout.SOUTH);

        panel.add(backdropPanel, BorderLayout.CENTER);
    }

    private void setupInputs() {
        backdropPanel.setFocusable(true);
        backdropPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                advance();
            }
        });

        bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "cutscene_next_space", this::advance);
        bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "cutscene_next_enter", this::advance);
        bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cutscene_skip", this::finish);
    }

    private void bindKey(KeyStroke stroke, String name, Runnable action) {
        panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(stroke, name);
        panel.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private BufferedImage resolvePortrait(CutsceneFrame frame) {
        if (frame.hasSpeakerImage()) {
            return imageLoader.get(frame.speakerImage()).orElse(null);
        }
        if (frame.hasSpeaker()) {
            String speaker = frame.speaker().trim();
            if ("플레이어".equals(speaker) || "PLAYER".equalsIgnoreCase(speaker)) {
                return imageLoader.get(PORTRAIT_PLAYER).orElse(null);
            }
            if ("왕".equals(speaker) || "KING".equalsIgnoreCase(speaker)) {
                return imageLoader.get(PORTRAIT_KING).orElse(null);
            }
        }
        return null;
    }

    private void showFrame(int index) {
        CutsceneFrame frame = currentCutscene.getFrames().get(index);

        BufferedImage bg = frame.hasBackgroundImage()
                ? imageLoader.get(frame.backgroundImage()).orElse(null)
                : null;
        backdropPanel.setContent(bg);

        BufferedImage portrait = resolvePortrait(frame);
        portraitPanel.setContent(portrait);
        portraitPanel.setVisible(portrait != null);

        if (frame.hasSpeaker()) {
            speakerLabel.setText(frame.speaker());
            speakerLabel.setVisible(true);
        } else {
            speakerLabel.setVisible(false);
        }

        progressLabel.setText("[" + (index + 1) + "/" + currentCutscene.size() + "]");
        fullDialogue = frame.dialogue();
        charIndex = 0;
        dialogueArea.setText("");
        hintLabel.setText("[CLICK / SPACE / ENTER]");

        dialogueBox.revalidate();
        dialogueBox.repaint();
        typeTimer.restart();
        backdropPanel.repaint();
    }

    private void onTypeTick() {
        if (charIndex < fullDialogue.length()) {
            charIndex++;
            dialogueArea.setText(fullDialogue.substring(0, charIndex));
        } else {
            typeTimer.stop();
            hintLabel.setText(frameIndex + 1 < currentCutscene.size() ? "NEXT >>" : "START >>");
        }
    }

    private void advance() {
        if (finished || currentCutscene == null) {
            return;
        }
        if (charIndex < fullDialogue.length()) {
            typeTimer.stop();
            charIndex = fullDialogue.length();
            dialogueArea.setText(fullDialogue);
            hintLabel.setText(frameIndex + 1 < currentCutscene.size() ? "NEXT >>" : "START >>");
            return;
        }

        if (frameIndex + 1 < currentCutscene.size()) {
            frameIndex++;
            showFrame(frameIndex);
        } else {
            finish();
        }
    }

    private void finish() {
        if (finished) {
            return;
        }
        finished = true;
        typeTimer.stop();
        Runnable callback = onComplete;
        onComplete = null;
        if (callback != null) {
            callback.run();
        }
    }

    @Override
    public void onEnter() {
        SwingUtilities.invokeLater(backdropPanel::requestFocusInWindow);
    }

    @Override
    public void onExit() {
        typeTimer.stop();
    }

    private static BufferedImage buildTintedScaledTexture(BufferedImage src, int w, int h, int overlayAlpha) {
        if (src == null || w <= 0 || h <= 0) {
            return null;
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
        Graphics2D g2 = scaled.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(src, 0, 0, w, h, null);
        if (overlayAlpha > 0) {
            g2.setColor(new Color(0, 0, 0, overlayAlpha));
            g2.fillRect(0, 0, w, h);
        }
        g2.dispose();
        return scaled;
    }

    private static final class BackdropPanel extends JPanel {

        private static final long serialVersionUID = 1L;
        private BufferedImage image;
        private BufferedImage scaledCache;
        private int cachedW = -1;
        private int cachedH = -1;

        private BackdropPanel() {
            setOpaque(true);
            setBackground(BG);
        }

        private void setContent(BufferedImage image) {
            if (this.image != image) {
                this.image = image;
                this.scaledCache = null;
                this.cachedW = -1;
                this.cachedH = -1;
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth();
            int h = getHeight();
            if (image != null) {
                if (scaledCache == null || cachedW != w || cachedH != h) {
                    scaledCache = buildTintedScaledTexture(image, w, h, 0);
                    cachedW = w;
                    cachedH = h;
                }
                if (scaledCache != null) {
                    g.drawImage(scaledCache, 0, 0, null);
                    return;
                }
            }
            g.setColor(BG);
            g.fillRect(0, 0, w, h);
        }
    }

    private static final class PortraitPanel extends JPanel {

        private static final long serialVersionUID = 1L;
        private BufferedImage image;

        private PortraitPanel() {
            setOpaque(true);
            setBackground(BG);
            setBorder(new LineBorder(FG, 2));
        }

        private void setContent(BufferedImage image) {
            this.image = image;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (image == null) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            int w = getWidth();
            int h = getHeight();
            int pad = 6;
            int availW = Math.max(1, w - pad * 2);
            int availH = Math.max(1, h - pad * 2);
            double scale = Math.min((double) availW / image.getWidth(), (double) availH / image.getHeight());
            int drawW = (int) Math.round(image.getWidth() * scale);
            int drawH = (int) Math.round(image.getHeight() * scale);
            g2.drawImage(image, (w - drawW) / 2, (h - drawH) / 2, drawW, drawH, this);
            g2.dispose();
        }
    }

    private static final class TexturedDialogueBox extends JPanel {

        private static final long serialVersionUID = 1L;
        private final BufferedImage texture;
        private BufferedImage scaledCache;
        private int cachedW = -1;
        private int cachedH = -1;

        private TexturedDialogueBox(BufferedImage texture) {
            super(new BorderLayout(20, 0));
            this.texture = texture;
            setOpaque(true);
            setBackground(BG);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (texture != null) {
                int w = getWidth();
                int h = getHeight();
                if (scaledCache == null || cachedW != w || cachedH != h) {
                    scaledCache = buildTintedScaledTexture(texture, w, h, 140);
                    cachedW = w;
                    cachedH = h;
                }
                if (scaledCache != null) {
                    g.drawImage(scaledCache, 0, 0, null);
                }
            }
        }
    }

    private static final class TexturedLabel extends JLabel {

        private static final long serialVersionUID = 1L;
        private final BufferedImage texture;
        private BufferedImage scaledCache;
        private int cachedW = -1;
        private int cachedH = -1;

        private TexturedLabel(String text, BufferedImage texture) {
            super(text);
            this.texture = texture;
            setOpaque(texture == null);
            setBackground(BG);
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (texture != null) {
                int w = getWidth();
                int h = getHeight();
                if (scaledCache == null || cachedW != w || cachedH != h) {
                    scaledCache = buildTintedScaledTexture(texture, w, h, 140);
                    cachedW = w;
                    cachedH = h;
                }
                if (scaledCache != null) {
                    g.drawImage(scaledCache, 0, 0, null);
                }
            }
            super.paintComponent(g);
        }
    }
}