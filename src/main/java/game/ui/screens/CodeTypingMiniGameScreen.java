package game.ui.screens;

import game.ui.BaseScreen;
import game.ui.ScreenManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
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
    private static final Color BACKGROUND = new Color(12, 17, 25);
    private static final Color PANEL = new Color(22, 30, 42);
    private static final Color ACCENT = new Color(89, 220, 159);
    private static final Color TEXT = new Color(234, 241, 247);
    private static final Color MUTED = new Color(157, 174, 190);

    private final CardLayout cardsLayout = new CardLayout();
    private final JPanel cards = new JPanel(cardsLayout);
    private final JTextArea codeInput = new JTextArea(5, 48);
    private final JLabel timerLabel = new JLabel();
    private final JProgressBar timeBar = new JProgressBar(0, TIME_LIMIT_SECONDS);
    private final JLabel failureMessage = new JLabel("코드가 일치하지 않습니다.", JLabel.CENTER);
    private final JLabel transitionMessage = new JLabel(" ", JLabel.CENTER);
    private final Timer countdown = new Timer(1000, event -> tick());

    private Runnable onSuccess;
    private Runnable onGiveUp;
    private int remainingSeconds;
    private boolean resolved;

    public CodeTypingMiniGameScreen(ScreenManager screenManager) {
        super(screenManager, new BorderLayout(18, 18));
        panel.setBackground(BACKGROUND);
        panel.setBorder(new EmptyBorder(34, 56, 28, 56));

        JPanel header = new JPanel(new GridLayout(0, 1, 0, 7));
        header.setOpaque(false);
        JLabel eyebrow = label("RECOVERY PROTOCOL", 14, ACCENT, Font.BOLD);
        JLabel title = label("코드 타자 미니게임", 32, TEXT, Font.BOLD);
        JLabel description = label("제한 시간 안에 아래 코드를 정확히 입력하세요.", 16, MUTED, Font.PLAIN);
        header.add(eyebrow);
        header.add(title);
        header.add(description);
        panel.add(header, BorderLayout.NORTH);

        cards.setOpaque(false);
        cards.add(createChallengePanel(), CHALLENGE_CARD);
        cards.add(createResultPanel(true), SUCCESS_CARD);
        cards.add(createResultPanel(false), FAILURE_CARD);
        panel.add(cards, BorderLayout.CENTER);

        transitionMessage.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        transitionMessage.setForeground(new Color(255, 143, 143));
        panel.add(transitionMessage, BorderLayout.SOUTH);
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
        JPanel challengePanel = new JPanel(new BorderLayout(14, 14));
        challengePanel.setOpaque(false);
        challengePanel.setBorder(new EmptyBorder(18, 0, 0, 0));

        JPanel timerPanel = new JPanel(new BorderLayout(14, 0));
        timerPanel.setOpaque(false);
        timerLabel.setFont(new Font(Font.MONOSPACED, Font.BOLD, 20));
        timerLabel.setForeground(ACCENT);
        timeBar.setStringPainted(false);
        timeBar.setForeground(ACCENT);
        timeBar.setBackground(PANEL);
        timerPanel.add(timerLabel, BorderLayout.WEST);
        timerPanel.add(timeBar, BorderLayout.CENTER);
        challengePanel.add(timerPanel, BorderLayout.NORTH);

        JTextArea codePrompt = new JTextArea(CHALLENGE);
        codePrompt.setName("miniGameCodePrompt");
        codePrompt.setEditable(false);
        codePrompt.setFocusable(false);
        codePrompt.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 19));
        codePrompt.setForeground(ACCENT);
        codePrompt.setBackground(PANEL);
        codePrompt.setBorder(new EmptyBorder(15, 18, 15, 18));
        challengePanel.add(section("입력할 코드", new JScrollPane(codePrompt)), BorderLayout.CENTER);

        codeInput.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 17));
        codeInput.setName("miniGameCodeInput");
        codeInput.setForeground(TEXT);
        codeInput.setBackground(PANEL);
        codeInput.setCaretColor(ACCENT);
        codeInput.setTabSize(4);
        codeInput.setLineWrap(false);
        codeInput.setBorder(new EmptyBorder(12, 14, 12, 14));
        JPanel inputSection = section("코드 입력", new JScrollPane(codeInput));
        inputSection.setPreferredSize(new java.awt.Dimension(0, 170));

        JButton submit = button("코드 제출", ACCENT, BACKGROUND);
        submit.setName("miniGameSubmitButton");
        submit.addActionListener(event -> submitCode());
        JButton giveUp = button("도전 포기", PANEL, TEXT);
        giveUp.setName("miniGameChallengeGiveUpButton");
        giveUp.addActionListener(event -> giveUp());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        actions.add(giveUp);
        actions.add(submit);

        JPanel lower = new JPanel(new BorderLayout(8, 10));
        lower.setOpaque(false);
        lower.add(inputSection, BorderLayout.CENTER);
        lower.add(actions, BorderLayout.SOUTH);
        challengePanel.add(lower, BorderLayout.SOUTH);
        return challengePanel;
    }

    private JPanel createResultPanel(boolean success) {
        JPanel resultPanel = new JPanel(new GridLayout(0, 1, 0, 16));
        resultPanel.setOpaque(false);
        resultPanel.setBorder(new EmptyBorder(90, 30, 70, 30));

        JLabel heading = label(success ? "복구 코드 통과" : "도전 실패", 30,
                success ? ACCENT : new Color(255, 143, 143), Font.BOLD);
        heading.setHorizontalAlignment(JLabel.CENTER);
        JLabel detail = success
                ? label("HP를 모두 회복하고 같은 전투로 돌아갑니다.", 17, TEXT, Font.PLAIN)
                : failureMessage;
        detail.setHorizontalAlignment(JLabel.CENTER);
        if (!success) {
            failureMessage.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 17));
            failureMessage.setForeground(TEXT);
        }
        resultPanel.add(heading);
        resultPanel.add(detail);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        actions.setOpaque(false);
        if (success) {
            JButton resume = button("전투로 복귀", ACCENT, BACKGROUND);
            resume.setName("miniGameResumeButton");
            resume.addActionListener(event -> onSuccess.run());
            actions.add(resume);
            JButton giveUp = button("GAME OVER로 돌아가기", PANEL, TEXT);
            giveUp.setName("miniGameSuccessAbandonButton");
            giveUp.addActionListener(event -> giveUp());
            actions.add(giveUp);
        } else {
            JButton retry = button("다시 도전", ACCENT, BACKGROUND);
            retry.setName("miniGameRetryButton");
            retry.addActionListener(event -> startAttempt());
            JButton giveUp = button("GAME OVER로 돌아가기", PANEL, TEXT);
            giveUp.setName("miniGameGiveUpButton");
            giveUp.addActionListener(event -> giveUp());
            actions.add(retry);
            actions.add(giveUp);
        }
        resultPanel.add(actions);
        return resultPanel;
    }

    private JPanel section(String title, Component content) {
        JPanel section = new JPanel(new BorderLayout(0, 8));
        section.setOpaque(false);
        JLabel heading = label(title, 14, MUTED, Font.BOLD);
        section.add(heading, BorderLayout.NORTH);
        section.add(content, BorderLayout.CENTER);
        return section;
    }

    private void startAttempt() {
        countdown.stop();
        resolved = false;
        remainingSeconds = TIME_LIMIT_SECONDS;
        transitionMessage.setText(" ");
        failureMessage.setText("코드가 일치하지 않습니다.");
        codeInput.setText("");
        timerLabel.setText("00:" + String.format("%02d", remainingSeconds));
        timeBar.setValue(remainingSeconds);
        cardsLayout.show(cards, CHALLENGE_CARD);
        countdown.start();
        SwingUtilities.invokeLater(codeInput::requestFocusInWindow);
    }

    private void tick() {
        if (resolved) {
            return;
        }
        remainingSeconds--;
        timerLabel.setText("00:" + String.format("%02d", remainingSeconds));
        timeBar.setValue(remainingSeconds);
        if (remainingSeconds <= 0) {
            fail("시간이 끝났습니다. 다시 도전할 수 있습니다.");
        }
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

    private static JLabel label(String text, int size, Color color, int style) {
        JLabel label = new JLabel(text);
        label.setFont(new Font(Font.MONOSPACED, style, size));
        label.setForeground(color);
        return label;
    }

    private static JButton button(String text, Color background, Color foreground) {
        JButton button = new JButton(text);
        button.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
        button.setBackground(background);
        button.setForeground(foreground);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(background.equals(PANEL) ? MUTED : ACCENT),
                new EmptyBorder(10, 18, 10, 18)));
        return button;
    }
}
