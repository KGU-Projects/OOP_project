package game.ui.components;

import game.model.User;
import game.service.UserService;
import game.ui.GameFonts;
import game.ui.ImageLoader;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagLayout;
import java.awt.event.MouseAdapter;
import java.util.function.Consumer;

/**
 * 게임을 켰을 때 게임 창 안에 뜨는 닉네임 입력 팝업. 별도 창이 아니라 게임 창의 glass pane에 올려서,
 * 뒤 화면을 어둡게 덮고 올바른 닉네임을 입력하기 전에는 뒤 화면을 누를 수 없게 한다.
 * 처음 보는 닉네임은 확인을 누르는 순간 UserService가 users.txt에 등록하고, 이미 있는 닉네임은 그 사용자로 이어서 한다.
 */
public class NicknamePopup extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final Color DIM = new Color(0, 0, 0, 170);
    /** 석판 위 글자색 / 입력창(어두운 칸) 색 */
    private static final Color INK = new Color(30, 28, 26);
    private static final Color INK_MUTED = new Color(78, 72, 66);
    private static final Color FIELD_BG = new Color(31, 29, 33);
    private static final Color FIELD_TEXT = new Color(238, 240, 244);
    private static final Color FIELD_EDGE = new Color(214, 170, 70);
    private static final Color ERROR_COLOR = new Color(140, 20, 20);
    private static final int BOX_WIDTH = 540;
    private static final int BOX_HEIGHT = 372;

    private final transient SketchAssets assets = new SketchAssets(new ImageLoader());

    private final transient UserService userService;
    private final transient Consumer<User> onEntered;
    private final JTextField nicknameField = new JTextField(12);
    private final JLabel messageLabel = new JLabel(" ", SwingConstants.CENTER);

    private NicknamePopup(UserService userService, Consumer<User> onEntered) {
        super(new GridBagLayout()); // 자식이 하나면 한가운데에 놓인다
        this.userService = userService;
        this.onEntered = onEntered;
        setOpaque(false);
        // 뒤 화면으로 마우스가 새지 않게 막고, Tab으로도 팝업 밖으로 나가지 못하게 한다
        addMouseListener(new MouseAdapter() {
        });
        setFocusCycleRoot(true);
        add(createBox());
    }

    /**
     * 게임 창 위에 팝업을 띄운다. 닉네임이 확정되면 팝업을 닫고 onEntered에 입장한 사용자를 넘긴다.
     * 창이 뜨기를 기다리지 않고 바로 돌아오므로, 닉네임이 필요한 일은 onEntered 안에서 한다.
     */
    public static void show(JFrame frame, UserService userService, Consumer<User> onEntered) {
        NicknamePopup popup = new NicknamePopup(userService, onEntered);
        frame.setGlassPane(popup);
        popup.setVisible(true);
        popup.nicknameField.requestFocusInWindow();
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(DIM);
        g.fillRect(0, 0, getWidth(), getHeight());
        super.paintComponent(g);
    }

    private StonePanel createBox() {
        StonePanel box = new StonePanel(assets);
        box.setName("nicknameBox");
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBorder(new EmptyBorder(26, 44, 24, 44));

        JLabel titleLabel = new JLabel("닉네임을 입력하세요");
        titleLabel.setFont(GameFonts.hand(40f));
        titleLabel.setForeground(INK);

        JLabel ruleLabel = new JLabel("1~12자의 한글, 영문, 숫자");
        ruleLabel.setFont(GameFonts.text(Font.BOLD, 17));
        ruleLabel.setForeground(INK);

        nicknameField.setFont(GameFonts.text(Font.PLAIN, 20));
        nicknameField.setForeground(FIELD_TEXT);
        nicknameField.setBackground(FIELD_BG);
        nicknameField.setCaretColor(FIELD_EDGE);
        nicknameField.setHorizontalAlignment(JTextField.CENTER);
        nicknameField.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(FIELD_EDGE, 2),
                new EmptyBorder(6, 10, 6, 10)));
        nicknameField.setMaximumSize(new Dimension(360, 46));
        nicknameField.addActionListener(e -> submit()); // Enter 키

        messageLabel.setFont(GameFonts.text(Font.BOLD, 17));
        messageLabel.setForeground(ERROR_COLOR);
        // 긴 오류 문구는 두 줄까지 줄바꿈되도록 높이를 확보한다
        messageLabel.setPreferredSize(new Dimension(BOX_WIDTH - 88, 60));
        messageLabel.setMaximumSize(new Dimension(BOX_WIDTH - 88, 60));

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 0));
        buttonPanel.setOpaque(false);
        StoneButton exitButton = new StoneButton(assets, "종료", () -> System.exit(0));
        StoneButton confirmButton = new StoneButton(assets, "확인", this::submit);
        exitButton.setPreferredSize(new Dimension(170, 54));
        confirmButton.setPreferredSize(new Dimension(170, 54));
        buttonPanel.add(exitButton);
        buttonPanel.add(confirmButton);

        for (JComponent c : new JComponent[] { titleLabel, ruleLabel, nicknameField, messageLabel, buttonPanel }) {
            c.setAlignmentX(Component.CENTER_ALIGNMENT);
        }

        box.add(titleLabel);
        box.add(Box.createVerticalStrut(4));
        box.add(ruleLabel);
        box.add(Box.createVerticalStrut(16));
        box.add(nicknameField);
        box.add(Box.createVerticalStrut(8));
        box.add(messageLabel);
        box.add(Box.createVerticalStrut(12));
        box.add(buttonPanel);

        // 오류 문구 길이에 따라 상자가 늘었다 줄었다 하지 않게 크기를 고정한다
        box.setPreferredSize(new Dimension(BOX_WIDTH, BOX_HEIGHT));
        return box;
    }

    /**
     * 이미 있는 닉네임이면 그 사용자를 돌려주고, 처음 보는 닉네임이면 바로 등록(users.txt에 저장)한 뒤 돌려준다.
     * 닉네임이 규칙에 맞지 않으면 IllegalArgumentException.
     */
    private User enter(String nickname) {
        for (User user : userService.findAll()) {
            if (user.getNickname().equals(nickname)) {
                return user;
            }
        }
        return userService.register(nickname); // 규칙 검사도 여기서 한다
    }

    private void submit() {
        String nickname = nicknameField.getText().trim();
        User user;
        try {
            user = enter(nickname);
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        } catch (RuntimeException e) {
            // users.txt가 깨졌거나 쓸 수 없는 경우. 팝업은 그대로 두고 이유를 보여 준다.
            showError("사용자 정보를 저장하지 못했습니다: " + e.getMessage());
            return;
        }
        setVisible(false);
        onEntered.accept(user);
    }

    private void showError(String message) {
        String text = message == null ? " " : message.replace("&", "&amp;").replace("<", "&lt;");
        messageLabel.setText("<html><table width=\"" + (BOX_WIDTH - 100) + "\"><tr><td align=\"center\"><b>" + text + "</b></td></tr></table></html>");
        nicknameField.requestFocusInWindow();
        nicknameField.selectAll();
    }
}
