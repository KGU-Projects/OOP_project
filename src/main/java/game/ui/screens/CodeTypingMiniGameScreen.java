package game.ui.screens;

import game.ui.BaseScreen;
import game.ui.GameFonts;
import game.ui.ImageLoader;
import game.ui.ScreenManager;
import game.ui.components.ScreenBackdrop;
import game.ui.components.SketchAssets;
import game.ui.components.StoneButton;
import game.ui.components.StonePanel;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.JComponent;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicProgressBarUI;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.CardLayout;

/** Recovery challenge shown after the player's HP reaches zero. */
public final class CodeTypingMiniGameScreen extends BaseScreen {
    public static final int TIME_LIMIT_SECONDS = 45;

    private static final String CHALLENGE = "int hp = 3;\nif (hp == 0) {\n    revive();\n}";
    private static final String CHALLENGE_CARD = "challenge";
    private static final String SUCCESS_CARD = "success";
    private static final String FAILURE_CARD = "failure";
    /** 석판 위 글자색 / 석판 안쪽의 어두운 코드 칸 / 강조 색 */
    private static final Color INK = new Color(30, 28, 26);
    private static final Color INK_MUTED = new Color(78, 72, 66);
    private static final Color CODE_BG = new Color(31, 29, 33);
    private static final Color CODE_TEXT = new Color(255, 226, 150);
    private static final Color INPUT_TEXT = new Color(238, 240, 244);
    private static final Color CODE_EDGE = new Color(95, 88, 80);
    private static final Color INPUT_EDGE = new Color(214, 170, 70);
    private static final Color TIME_OK = new Color(86, 168, 104);
    private static final Color TIME_WARN = new Color(214, 70, 60);
    private static final Color SUCCESS = new Color(34, 112, 62);
    private static final Color FAILURE = new Color(160, 40, 36);
    private static final int WARN_SECONDS = 10;
    private static final Dimension BUTTON_SIZE = new Dimension(260, 56);

    private final ImageLoader loader = new ImageLoader();
    private final SketchAssets assets = new SketchAssets(loader);
    private final CardLayout cardsLayout = new CardLayout();
    private final JPanel cards = new JPanel(cardsLayout);
    private final JTextArea codeInput = new JTextArea(5, 48);
    private final JLabel timerLabel = new JLabel();
    private final JLabel progressLabel = new JLabel(" ");
    private final JProgressBar timeBar = new JProgressBar(0, TIME_LIMIT_SECONDS);
    private final JLabel failureMessage = new JLabel("코드가 일치하지 않습니다.", JLabel.CENTER);
    private final JLabel transitionMessage = new JLabel(" ", JLabel.CENTER);
    private final Timer countdown = new Timer(1000, event -> tick());

    private Runnable onSuccess;
    private Runnable onGiveUp;
    private int remainingSeconds;
    private boolean resolved;

    public CodeTypingMiniGameScreen(ScreenManager screenManager) {
        super(screenManager, new BorderLayout());
        JPanel root = new ScreenBackdrop(loader, new BorderLayout(18, 14));
        root.setName("miniGameBackdrop");
        root.setBorder(new EmptyBorder(20, 48, 16, 48));
        panel.add(root, BorderLayout.CENTER);

        // 라벨마다 자기 글꼴 높이만큼 차지하게 BoxLayout 사용 (같은 높이로 나누면 큰 제목이 잘린다)
        StonePanel header = stoneCard(null, new EmptyBorder(12, 30, 14, 30));
        header.setLayout(new javax.swing.BoxLayout(header, javax.swing.BoxLayout.Y_AXIS));
        header.setName("miniGameHeader");
        for (JLabel l : new JLabel[] {
                label("RECOVERY PROTOCOL", GameFonts.hand(18f), INK_MUTED),
                label("코드 타자 미니게임", GameFonts.hand(38f), INK),
                label("제한 시간 안에 아래 코드를 정확히 입력하세요.", GameFonts.text(Font.PLAIN, 17), INK)}) {
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            header.add(l);
        }
        root.add(header, BorderLayout.NORTH);

        cards.setOpaque(false);
        cards.add(createChallengePanel(), CHALLENGE_CARD);
        cards.add(createResultPanel(true), SUCCESS_CARD);
        cards.add(createResultPanel(false), FAILURE_CARD);
        root.add(cards, BorderLayout.CENTER);

        transitionMessage.setFont(GameFonts.text(Font.BOLD, 14));
        transitionMessage.setForeground(new Color(255, 170, 160));
        root.add(transitionMessage, BorderLayout.SOUTH);
    }

    public void begin(Runnable successAction, Runnable giveUpAction) {
        if (successAction == null || giveUpAction == null) {
            throw new IllegalArgumentException("미니게임 복귀 동작은 null일 수 없습니다");
        }
        onSuccess = successAction;
        onGiveUp = giveUpAction;
        startAttempt();
    }

    public void showTransitionError(String message) {
        transitionMessage.setText(message == null || message.isBlank() ? "화면 전환에 실패했습니다." : message);
    }

    @Override
    public void onExit() {
        countdown.stop();
    }

    private JPanel createChallengePanel() {
        JPanel challengePanel = new JPanel(new BorderLayout(0, 12));
        challengePanel.setOpaque(false);
        challengePanel.setBorder(new EmptyBorder(14, 0, 0, 0));

        // 제한 시간: 남은 시간 문구 + 막대 (10초 이하면 붉게)
        StonePanel timerPanel = stoneCard(new BorderLayout(16, 0), new EmptyBorder(10, 24, 10, 24));
        timerPanel.setName("miniGameTimerPanel");
        timerLabel.setFont(GameFonts.hand(32f));
        timerLabel.setForeground(INK);
        timeBar.setStringPainted(false);
        timeBar.setPreferredSize(new Dimension(0, 20));
        timeBar.setUI(new TimeBarUI());
        progressLabel.setFont(GameFonts.text(Font.BOLD, 16));
        progressLabel.setForeground(INK);
        progressLabel.setHorizontalAlignment(JLabel.RIGHT);
        JPanel barBox = new JPanel(new BorderLayout(0, 4));
        barBox.setOpaque(false);
        barBox.add(timeBar, BorderLayout.CENTER);
        barBox.add(progressLabel, BorderLayout.SOUTH);
        timerPanel.add(timerLabel, BorderLayout.WEST);
        timerPanel.add(barBox, BorderLayout.CENTER);
        challengePanel.add(timerPanel, BorderLayout.NORTH);

        JTextArea codePrompt = new JTextArea(CHALLENGE);
        codePrompt.setName("miniGameCodePrompt");
        codePrompt.setEditable(false);
        codePrompt.setFocusable(false);
        codePrompt.setFont(GameFonts.code(22f));
        codePrompt.setForeground(CODE_TEXT);
        codePrompt.setBackground(CODE_BG);
        codePrompt.setBorder(new EmptyBorder(8, 20, 8, 20));
        JPanel fields = new JPanel(new GridBagLayout()); // 남는 높이를 제시 칸 55 : 입력 칸 45로 나눈다
        fields.setOpaque(false);
        StonePanel promptSection = section("입력할 코드", codeScroll(codePrompt, CODE_EDGE));
        promptSection.setPreferredSize(new Dimension(0, 1));
        java.awt.GridBagConstraints pc = new java.awt.GridBagConstraints();
        pc.gridx = 0; pc.gridy = 0; pc.weightx = 1; pc.weighty = 0.55; pc.fill = java.awt.GridBagConstraints.BOTH;
        pc.insets = new java.awt.Insets(0, 0, 10, 0);
        fields.add(promptSection, pc);

        codeInput.setFont(GameFonts.code(22f));
        codeInput.setName("miniGameCodeInput");
        codeInput.setForeground(INPUT_TEXT);
        codeInput.setBackground(CODE_BG);
        codeInput.setCaretColor(INPUT_EDGE);
        codeInput.setTabSize(4);
        codeInput.setLineWrap(false);
        codeInput.setBorder(new EmptyBorder(8, 16, 8, 16));
        codeInput.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateProgress();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateProgress();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateProgress();
            }
        });
        StonePanel inputSection = section("코드 입력", codeScroll(codeInput, INPUT_EDGE));
        inputSection.setPreferredSize(new Dimension(0, 1));
        java.awt.GridBagConstraints ic = new java.awt.GridBagConstraints();
        ic.gridx = 0; ic.gridy = 1; ic.weightx = 1; ic.weighty = 0.45; ic.fill = java.awt.GridBagConstraints.BOTH;
        fields.add(inputSection, ic);
        challengePanel.add(fields, BorderLayout.CENTER);

        JButton submit = button("코드 제출");
        submit.setName("miniGameSubmitButton");
        submit.addActionListener(event -> submitCode());
        JButton giveUp = button("도전 포기");
        giveUp.setName("miniGameChallengeGiveUpButton");
        giveUp.addActionListener(event -> giveUp());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        actions.setOpaque(false);
        actions.add(giveUp);
        actions.add(submit);

        challengePanel.add(actions, BorderLayout.SOUTH);
        return challengePanel;
    }

    private JPanel createResultPanel(boolean success) {
        JPanel holder = new JPanel(new GridBagLayout());
        holder.setOpaque(false);
        StonePanel card = stoneCard(new GridLayout(0, 1, 0, 16), new EmptyBorder(40, 40, 36, 40));
        card.setName(success ? "miniGameSuccessCard" : "miniGameFailureCard");
        card.setPreferredSize(new Dimension(760, 320));

        JLabel heading = label(success ? "복구 코드 통과" : "도전 실패", GameFonts.hand(48f), success ? SUCCESS : FAILURE);
        heading.setHorizontalAlignment(JLabel.CENTER);
        JLabel detail = success
                ? label("HP를 모두 회복하고 같은 전투로 돌아갑니다.", GameFonts.text(Font.BOLD, 20), INK)
                : failureMessage;
        detail.setHorizontalAlignment(JLabel.CENTER);
        if (!success) {
            failureMessage.setFont(GameFonts.text(Font.BOLD, 20));
            failureMessage.setForeground(INK);
        }
        card.add(heading);
        card.add(detail);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 0));
        actions.setOpaque(false);
        if (success) {
            JButton resume = button("전투로 복귀");
            resume.setName("miniGameResumeButton");
            resume.addActionListener(event -> onSuccess.run());
            actions.add(resume);
            JButton giveUp = button("GAME OVER로 돌아가기");
            giveUp.setName("miniGameSuccessAbandonButton");
            giveUp.addActionListener(event -> giveUp());
            actions.add(giveUp);
        } else {
            JButton retry = button("다시 도전");
            retry.setName("miniGameRetryButton");
            retry.addActionListener(event -> startAttempt());
            JButton giveUp = button("GAME OVER로 돌아가기");
            giveUp.setName("miniGameGiveUpButton");
            giveUp.addActionListener(event -> giveUp());
            actions.add(retry);
            actions.add(giveUp);
        }
        card.add(actions);
        holder.add(card);
        return holder;
    }

    /** 석판 안에 제목과 내용을 담은 칸. 코드 칸은 석판 안쪽의 어두운 상자로 구분한다. */
    private StonePanel section(String title, Component content) {
        StonePanel section = stoneCard(new BorderLayout(0, 8), new EmptyBorder(12, 18, 16, 18));
        section.add(label(title, GameFonts.hand(28f), INK), BorderLayout.NORTH);
        section.add(content, BorderLayout.CENTER);
        return section;
    }

    private static JScrollPane codeScroll(JTextArea area, Color edge) {
        JScrollPane scroll = new JScrollPane(area);
        scroll.setBorder(BorderFactory.createLineBorder(edge, 2));
        scroll.getViewport().setBackground(CODE_BG);
        return scroll;
    }

    private StonePanel stoneCard(java.awt.LayoutManager layout, javax.swing.border.Border border) {
        StonePanel card = new StonePanel(assets);
        card.setLayout(layout);
        card.setBorder(border);
        return card;
    }

    private void startAttempt() {
        countdown.stop();
        resolved = false;
        remainingSeconds = TIME_LIMIT_SECONDS;
        transitionMessage.setText(" ");
        failureMessage.setText("코드가 일치하지 않습니다.");
        codeInput.setText("");
        showTime();
        updateProgress();
        cardsLayout.show(cards, CHALLENGE_CARD);
        countdown.start();
        SwingUtilities.invokeLater(codeInput::requestFocusInWindow);
    }

    private void tick() {
        if (resolved) {
            return;
        }
        remainingSeconds--;
        showTime();
        if (remainingSeconds <= 0) {
            fail("시간이 끝났습니다. 다시 도전할 수 있습니다.");
        }
    }

    /** 남은 시간 표시(문구·막대). 표시만 바꾼다. */
    private void showTime() {
        timerLabel.setText("00:" + String.format("%02d", remainingSeconds));
        timerLabel.setForeground(remainingSeconds <= WARN_SECONDS ? TIME_WARN : INK);
        timeBar.setValue(remainingSeconds);
        timeBar.repaint();
    }

    /** 입력 진행 상태(공백을 뺀 글자 수 / 목표 글자 수). 표시만 한다. */
    private void updateProgress() {
        progressLabel.setText("입력 " + normalize(codeInput.getText()).length() + " / " + normalize(CHALLENGE).length() + "자");
    }

    private void submitCode() {
        if (resolved) {
            return;
        }
        if (normalize(codeInput.getText()).equals(normalize(CHALLENGE))) {
            resolved = true;
            countdown.stop();
            transitionMessage.setText(" ");
            cardsLayout.show(cards, SUCCESS_CARD);
        } else {
            fail("코드가 일치하지 않습니다. 다시 도전할 수 있습니다.");
        }
    }

    private void fail(String message) {
        resolved = true;
        countdown.stop();
        failureMessage.setText(message);
        cardsLayout.show(cards, FAILURE_CARD);
    }

    private void giveUp() {
        countdown.stop();
        onGiveUp.run();
    }

    private static String normalize(String code) {
        return code.replaceAll("\\s+", "");
    }

    private static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    private JButton button(String text) {
        StoneButton button = new StoneButton(assets, text, null);
        button.setPreferredSize(BUTTON_SIZE);
        return button;
    }

    /** 남은 시간 막대: 어두운 바닥에 초록(10초 이하면 붉은) 채움. */
    private final class TimeBarUI extends BasicProgressBarUI {
        @Override
        protected void paintDeterminate(Graphics g, JComponent c) {
            Graphics2D g2 = (Graphics2D) g.create();
            int w = c.getWidth();
            int h = c.getHeight();
            g2.setColor(CODE_BG);
            g2.fillRect(0, 0, w, h);
            int fill = (int) Math.round((w - 4) * (double) timeBar.getValue() / TIME_LIMIT_SECONDS);
            g2.setColor(remainingSeconds <= WARN_SECONDS ? TIME_WARN : TIME_OK);
            g2.fillRect(2, 2, Math.max(0, fill), h - 4);
            g2.setColor(CODE_EDGE);
            g2.drawRect(0, 0, w - 1, h - 1);
            g2.dispose();
        }
    }
}
