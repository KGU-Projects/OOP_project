package game.ui.components;

import game.ui.GameFonts;
import game.ui.ImageLoader;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;

/**
 * 조작 방법 안내창. 시작 화면에서 열며, 실제로 연결된 키(GameScreen, QuizScreen의 키 바인딩)만 설명한다.
 * 키는 어두운 칸에 고정폭 글꼴로, 설명은 읽기용 글꼴로 나란히 놓는다.
 */
public final class ControlsDialog {

    private static final Color INK = new Color(30, 28, 26);
    private static final Color KEY_BG = new Color(31, 29, 33);
    private static final Color KEY_TEXT = new Color(255, 226, 150);

    /** 탐험 화면 키 (GameScreen) */
    static final String[][] MAP_KEYS = {
            {"← →  /  A D", "좌우 이동"},
            {"Space  /  W  /  ↑", "점프"},
            {"E", "가까운 오브젝트(상자·출구·몬스터 등)와 상호작용"},
            {"H  /  1", "회복 아이템 사용"},
            {"M", "스테이지 진행 팝업 열기·닫기"},
            {"ESC", "일시정지 메뉴 열기·닫기"},
    };
    /** 퀴즈 전투 화면 키 (QuizScreen) */
    static final String[][] QUIZ_KEYS = {
            {"1 ~ 4", "객관식 보기 선택"},
            {"Enter", "단답형 제출 · 결과 화면에서 다음 문제"},
            {"ESC", "일시정지"},
    };

    private ControlsDialog() {
    }

    public static void show(Component parent) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "조작 방법", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setContentPane(createContent(dialog::dispose));
        dialog.pack();
        dialog.setSize(Math.max(dialog.getWidth(), 760), dialog.getHeight());
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    /** 안내창 내용(테스트·확인용으로 따로 만들 수 있다). 닫기 버튼은 onClose를 부른다. */
    static JPanel createContent(Runnable onClose) {
        ImageLoader loader = new ImageLoader();
        SketchAssets assets = new SketchAssets(loader);
        JPanel content = new ScreenBackdrop(loader, new BorderLayout());
        content.setBorder(BorderFactory.createEmptyBorder(22, 26, 22, 26));

        StonePanel card = new StonePanel(assets);
        card.setName("controlsCard");
        card.setLayout(new BorderLayout(10, 12));
        card.setBorder(BorderFactory.createEmptyBorder(18, 32, 18, 32));

        JLabel heading = new JLabel("조작 방법");
        heading.setFont(GameFonts.hand(40f));
        heading.setForeground(INK);
        card.add(heading, BorderLayout.NORTH);

        JPanel rows = new JPanel(new GridBagLayout());
        rows.setOpaque(false);
        int[] y = {0};
        addSection(rows, y, "탐험");
        for (String[] row : MAP_KEYS) {
            addRow(rows, y, row[0], row[1]);
        }
        addSection(rows, y, "퀴즈 전투");
        for (String[] row : QUIZ_KEYS) {
            addRow(rows, y, row[0], row[1]);
        }
        card.add(rows, BorderLayout.CENTER);

        StoneButton close = new StoneButton(assets, "닫기", onClose);
        close.setName("controlsClose");
        close.setPreferredSize(new Dimension(200, 52));
        JPanel south = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        south.setOpaque(false);
        south.add(close);
        card.add(south, BorderLayout.SOUTH);

        content.add(card, BorderLayout.CENTER);
        return content;
    }

    private static void addSection(JPanel rows, int[] y, String title) {
        JLabel label = new JLabel(title);
        label.setFont(GameFonts.hand(26f));
        label.setForeground(INK);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = y[0]++;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(y[0] == 1 ? 0 : 12, 0, 4, 0);
        rows.add(label, c);
    }

    private static void addRow(JPanel rows, int[] y, String key, String description) {
        JLabel keyLabel = new JLabel(key, SwingConstants.CENTER);
        keyLabel.setOpaque(true);
        keyLabel.setBackground(KEY_BG);
        keyLabel.setForeground(KEY_TEXT);
        keyLabel.setFont(GameFonts.code(16f));
        keyLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(95, 88, 80), 2),
                BorderFactory.createEmptyBorder(3, 10, 3, 10)));
        keyLabel.setPreferredSize(new Dimension(190, 32));

        JLabel text = new JLabel(description);
        text.setFont(GameFonts.text(Font.PLAIN, 16));
        text.setForeground(INK);

        GridBagConstraints k = new GridBagConstraints();
        k.gridx = 0;
        k.gridy = y[0];
        k.insets = new Insets(2, 0, 2, 18);
        k.anchor = GridBagConstraints.WEST;
        rows.add(keyLabel, k);
        GridBagConstraints d = new GridBagConstraints();
        d.gridx = 1;
        d.gridy = y[0]++;
        d.weightx = 1;
        d.anchor = GridBagConstraints.WEST;
        rows.add(text, d);
    }
}
