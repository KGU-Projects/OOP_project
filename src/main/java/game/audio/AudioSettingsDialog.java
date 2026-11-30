package game.audio;

import game.ui.GameFonts;
import game.ui.ImageLoader;
import game.ui.components.ScreenBackdrop;
import game.ui.components.SketchAssets;
import game.ui.components.StoneButton;
import game.ui.components.StonePanel;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.io.IOException;
import java.nio.file.Path;

/** UI for choosing background music and adjusting game audio levels. */
public final class AudioSettingsDialog {
    private static final Color INK = new Color(30, 28, 26);
    private static final Color INK_MUTED = new Color(78, 72, 66);

    private AudioSettingsDialog() { }

    public static void show(Component parent) {
        AudioManager audio = AudioManager.getInstance();
        Window owner = parent == null ? null : javax.swing.SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "오디오 설정", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        // 시작 화면과 같은 벽돌 배경 위의 석판 (설정 동작은 그대로, 겉모양만 통일)
        ImageLoader loader = new ImageLoader();
        SketchAssets assets = new SketchAssets(loader);
        JPanel content = new ScreenBackdrop(loader, new BorderLayout());
        content.setBorder(BorderFactory.createEmptyBorder(22, 26, 22, 26));
        StonePanel card = new StonePanel(assets);
        card.setLayout(new BorderLayout(10, 14));
        card.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        JLabel heading = new JLabel("오디오 설정");
        heading.setFont(GameFonts.hand(38f));
        heading.setForeground(INK);
        card.add(heading, BorderLayout.NORTH);
        JPanel controls = new JPanel(new GridLayout(0, 1, 6, 6));
        controls.setOpaque(false);

        JLabel selectedFile = new JLabel(audio.hasCustomBgm() ? "사용자 음악이 선택되어 있습니다." : "기본 게임 음악 사용 중");
        StoneButton chooseButton = new StoneButton(assets, "MP3 음악 선택...", null);
        StoneButton resetButton = new StoneButton(assets, "기본 음악으로 되돌리기", null);
        chooseButton.setPreferredSize(new Dimension(230, 52));
        resetButton.setPreferredSize(new Dimension(230, 52));
        chooseButton.addActionListener(event -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("게임 음악 선택");
            chooser.setFileFilter(new FileNameExtensionFilter("MP3 오디오 (*.mp3)", "mp3"));
            if (chooser.showOpenDialog(dialog) == JFileChooser.APPROVE_OPTION) {
                Path file = chooser.getSelectedFile().toPath();
                try {
                    audio.setCustomBgm(file);
                    selectedFile.setText("선택됨: " + file.getFileName());
                } catch (IOException ex) {
                    JOptionPane.showMessageDialog(dialog, ex.getMessage(), "음악을 불러올 수 없습니다", JOptionPane.ERROR_MESSAGE);
                }
            }
        });
        resetButton.addActionListener(event -> {
            try {
                audio.clearCustomBgm();
                selectedFile.setText("기본 게임 음악 사용 중");
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(dialog, "사용자 음악을 제거하지 못했습니다: " + ex.getMessage(), "오류", JOptionPane.ERROR_MESSAGE);
            }
        });

        JSlider bgmSlider = volumeSlider(audio.getBgmVolume(), value -> audio.setBgmVolume((float) value));
        JSlider sfxSlider = volumeSlider(audio.getSfxVolume(), value -> audio.setSfxVolume((float) value));
        JCheckBox muteBox = new JCheckBox("음소거", audio.isMuted());
        muteBox.addActionListener(event -> audio.setMuted(muteBox.isSelected()));

        muteBox.setOpaque(false);
        muteBox.setForeground(INK);
        muteBox.setFont(GameFonts.text(Font.BOLD, 15));
        selectedFile.setForeground(INK_MUTED);
        selectedFile.setFont(GameFonts.text(Font.PLAIN, 14));

        controls.add(sectionLabel("배경 음악 음량"));
        controls.add(bgmSlider);
        controls.add(sectionLabel("효과음 음량"));
        controls.add(sfxSlider);
        controls.add(muteBox);
        controls.add(selectedFile);

        JPanel musicButtons = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        musicButtons.setOpaque(false);
        musicButtons.add(chooseButton);
        musicButtons.add(resetButton);
        card.add(controls, BorderLayout.CENTER);
        card.add(musicButtons, BorderLayout.SOUTH);
        content.add(card, BorderLayout.CENTER);
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setSize(Math.max(dialog.getWidth(), 640), dialog.getHeight());
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private static JLabel sectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(GameFonts.hand(24f));
        label.setForeground(INK);
        return label;
    }

    private static JSlider volumeSlider(float initial, java.util.function.DoubleConsumer onChange) {
        JSlider slider = new JSlider(0, 100, Math.round(initial * 100));
        slider.setOpaque(false);
        slider.setForeground(INK);
        slider.setFont(GameFonts.text(Font.PLAIN, 12));
        slider.setMajorTickSpacing(25);
        slider.setPaintTicks(true);
        slider.setPaintLabels(true);
        slider.addChangeListener(event -> onChange.accept(slider.getValue() / 100.0));
        return slider;
    }
}
