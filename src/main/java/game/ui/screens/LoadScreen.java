package game.ui.screens;

import game.common.ScreenType;
import game.model.SaveData;
import game.service.GameService;
import game.ui.BaseScreen;
import game.ui.GameFonts;
import game.ui.ImageLoader;
import game.ui.ScreenManager;
import game.ui.components.SaveButton;
import game.ui.components.ScreenBackdrop;
import game.ui.components.SketchAssets;
import game.ui.components.SketchScrollBarUI;
import game.ui.components.StoneButton;
import game.ui.components.StonePanel;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

public class LoadScreen extends BaseScreen {

    private static final int LIST_WIDTH = 700;
    private static final int MAX_LIST_HEIGHT = 460;
    private static final int SLOT_HEIGHT = 82;
    private static final int SLOT_GAP = 14;
    private static final int LIST_PADDING = 16;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Color INK = new Color(30, 28, 26);
    private static final Color INK_MUTED = new Color(222, 214, 202);
    private static final Color SELECT_RING = new Color(255, 236, 170);

    private final GameService gameService;
    private final ImageLoader imageLoader;
    private final SketchAssets assets;

    private final JPanel centerWrapper;
    private final JPanel slotListPanel;
    private final JScrollPane scrollPane;
    private final JLabel statusLabel = new JLabel(" ");
    private final StoneButton backActionButton;
    private final StoneButton deleteActionButton;
    private final StoneButton loadActionButton;

    private SaveButton selectedButton;
    private int selectedSlot = -1;
    private boolean selectedSlotHasData = false;
    private ScreenType returnScreen = ScreenType.START;

    public LoadScreen(ScreenManager screenManager, GameService gameService) {
        this(screenManager, gameService, new ImageLoader());
    }

    public LoadScreen(ScreenManager screenManager, GameService gameService, ImageLoader imageLoader) {
        super(screenManager, new BorderLayout(0, 25));
        this.gameService = gameService;
        this.imageLoader = (imageLoader != null) ? imageLoader : new ImageLoader();
        this.assets = new SketchAssets(this.imageLoader);
        this.centerWrapper = new JPanel(new GridBagLayout());
        this.slotListPanel = new JPanel();
        this.scrollPane = new JScrollPane(slotListPanel);

        this.backActionButton = new StoneButton(assets, "뒤로가기", this::handleBack);
        this.deleteActionButton = new StoneButton(assets, "삭제하기", this::handleDeleteSelected);
        this.loadActionButton = new StoneButton(assets, "불러오기", this::handleLoadSelected);
        for (StoneButton b : List.of(backActionButton, deleteActionButton, loadActionButton)) {
            b.setPreferredSize(new Dimension(180, 56));
        }

        initUI();
    }

    public void setReturnScreen(ScreenType returnScreen) {
        this.returnScreen = (returnScreen != null) ? returnScreen : ScreenType.START;
    }

    private void initUI() {
        // 시작 화면과 같은 벽돌 배경 위에 석판 제목·슬롯·버튼을 놓는다
        JPanel root = new ScreenBackdrop(imageLoader, new BorderLayout(0, 20));
        root.setName("loadBackdrop");
        root.setBorder(new EmptyBorder(32, 50, 28, 50));
        panel.add(root, BorderLayout.CENTER);

        StonePanel titleSlab = new StonePanel(assets);
        titleSlab.setName("loadTitleSlab");
        titleSlab.setLayout(new BorderLayout());
        titleSlab.setBorder(new EmptyBorder(6, 30, 6, 30));
        JLabel title = new JLabel("불러오기");
        title.setFont(GameFonts.hand(46f));
        title.setForeground(INK);
        titleSlab.add(title, BorderLayout.CENTER);
        titleSlab.setPreferredSize(new Dimension(0, 84));
        root.add(titleSlab, BorderLayout.NORTH);

        slotListPanel.setLayout(new BoxLayout(slotListPanel, BoxLayout.Y_AXIS));
        slotListPanel.setOpaque(false);
        slotListPanel.setBorder(new EmptyBorder(LIST_PADDING, LIST_PADDING, LIST_PADDING, LIST_PADDING));

        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUI(new SketchScrollBarUI());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        centerWrapper.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.CENTER;
        centerWrapper.add(scrollPane, gbc);

        root.add(centerWrapper, BorderLayout.CENTER);

        JPanel southContainer = new JPanel(new BorderLayout());
        southContainer.setOpaque(false);

        statusLabel.setFont(GameFonts.text(java.awt.Font.BOLD, 15));
        statusLabel.setForeground(new Color(255, 236, 170));
        southContainer.add(statusLabel, BorderLayout.WEST);

        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 0));
        bottomPanel.setOpaque(false);
        bottomPanel.add(backActionButton);
        deleteActionButton.setEnabled(false);
        bottomPanel.add(deleteActionButton);
        loadActionButton.setEnabled(false);
        bottomPanel.add(loadActionButton);

        southContainer.add(bottomPanel, BorderLayout.EAST);
        root.add(southContainer, BorderLayout.SOUTH);

        reloadSlotsFromService();
    }

    public void reloadSlotsFromService() {
        if (gameService == null) {
            updateSaveSlots(List.of());
            return;
        }
        updateSaveSlots(gameService.getAllSaveSlots());
    }

    public void updateSaveSlots(List<Optional<SaveData>> slots) {
        selectSlot(-1, false, null);
        slotListPanel.removeAll();

        int count = (slots == null) ? 0 : slots.size();

        if (count == 0) {
            JLabel emptyLabel = new JLabel("세이브 슬롯이 없습니다");
            emptyLabel.setFont(GameFonts.text(java.awt.Font.PLAIN, 16));
            emptyLabel.setForeground(Color.WHITE);
            emptyLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            slotListPanel.add(emptyLabel);
        } else {
            for (int i = 0; i < count; i++) {
                if (i > 0) {
                    slotListPanel.add(Box.createRigidArea(new Dimension(0, SLOT_GAP)));
                }
                final int slotNumber = i + 1;
                Optional<SaveData> dataOpt = slots.get(i);

                String title;
                String detail;
                boolean hasData = dataOpt.isPresent();

                if (hasData) {
                    SaveData data = dataOpt.get();
                    int nextStage = data.getNextStageNo();
                    title = gameService.hasStage(nextStage)
                            ? "STAGE " + SaveData.displayStageNo(nextStage)
                            : "STAGE " + SaveData.displayStageNo(data.getClearedStage()) + " (CLEAR)";
                    detail = String.format("HP %d  |  SCORE %d  |  저장: %s",
                            data.getHp(),
                            data.getScore(),
                            data.getSavedAt().format(DATE_FMT));
                } else {
                    title = "빈 슬롯";
                    detail = "저장된 데이터가 없습니다";
                }

                SaveButton slotBtn = new StoneSlotButton(
                        slotNumber,
                        title,
                        detail,
                        LIST_WIDTH - 50,
                        SLOT_HEIGHT,
                        assets,
                        hasData);
                slotBtn.addActionListener(e -> selectSlot(slotNumber, hasData, slotBtn));
                slotListPanel.add(slotBtn);
            }
        }

        adjustListDimensions(count);
        slotListPanel.revalidate();
        slotListPanel.repaint();
        centerWrapper.revalidate();
        centerWrapper.repaint();
    }

    private void adjustListDimensions(int count) {
        int contentHeight;
        if (count == 0) {
            contentHeight = 100;
        } else {
            contentHeight = (LIST_PADDING * 2)
                    + (count * SLOT_HEIGHT)
                    + ((count - 1) * SLOT_GAP)
                    + 6;
        }

        int targetHeight = Math.min(MAX_LIST_HEIGHT, contentHeight);
        scrollPane.setPreferredSize(new Dimension(LIST_WIDTH, targetHeight));
        scrollPane.setMinimumSize(new Dimension(LIST_WIDTH, targetHeight));
        scrollPane.setMaximumSize(new Dimension(LIST_WIDTH, MAX_LIST_HEIGHT));
    }

    private void selectSlot(int slotNumber, boolean hasData, SaveButton button) {
        if (selectedButton != null) {
            selectedButton.setSelected(false);
            selectedButton.repaint();
        }
        selectedButton = button;
        selectedSlot = slotNumber;
        selectedSlotHasData = hasData;
        if (selectedButton != null) {
            selectedButton.setSelected(true);
            selectedButton.repaint();
        }
        boolean validSelection = selectedSlot >= 1 && selectedSlotHasData;
        deleteActionButton.setEnabled(validSelection);
        loadActionButton.setEnabled(validSelection);
        statusLabel.setText(" ");
    }

    private void handleDeleteSelected() {
        if (gameService == null || selectedSlot < 1 || !selectedSlotHasData) {
            statusLabel.setText("삭제할 세이브 슬롯을 선택해주세요.");
            return;
        }
        int deletedSlot = selectedSlot;
        try {
            gameService.deleteSave(deletedSlot);
            reloadSlotsFromService();
            statusLabel.setText("슬롯 " + deletedSlot + "의 세이브를 삭제했습니다.");
        } catch (RuntimeException ex) {
            statusLabel.setText("삭제 실패: " + ex.getMessage());
        }
    }

    private void handleLoadSelected() {
        if (gameService == null || selectedSlot < 1 || !selectedSlotHasData) {
            statusLabel.setText("불러올 세이브 슬롯을 선택해주세요.");
            return;
        }
        try {
            gameService.continueGame(selectedSlot);
            returnScreen = ScreenType.START;
            screenManager.show(ScreenType.GAME);
        } catch (RuntimeException ex) {
            statusLabel.setText("불러오기 실패: " + ex.getMessage());
        }
    }

    private void handleBack() {
        ScreenType target = returnScreen;
        returnScreen = ScreenType.START;
        screenManager.show(target);
    }

    public String getSelectedSaveName() {
        return (selectedButton != null) ? selectedButton.getSaveName() : null;
    }

    @Override
    public void onEnter() {
        statusLabel.setText(" ");
        reloadSlotsFromService();
        scrollPane.getVerticalScrollBar().setValue(0);
    }

    /** 석판 모양 저장 슬롯. 저장된 슬롯은 밝은 석판, 빈 슬롯은 어둡게 눌러 구분하고 선택하면 금색 테두리가 생긴다. */
    private static final class StoneSlotButton extends SaveButton {

        private static final long serialVersionUID = 1L;
        private final transient SketchAssets assets;
        private final String line1;
        private final String line2;
        private final boolean hasData;
        private transient BufferedImage cache;
        private int cacheW = -1;
        private int cacheH = -1;

        private StoneSlotButton(int slotNumber, String title, String detail, int width, int height,
                SketchAssets assets, boolean hasData) {
            super(slotNumber, title, detail, width, height);
            this.assets = assets;
            this.line1 = slotNumber + "번  " + title;
            this.line2 = detail;
            this.hasData = hasData;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setRolloverEnabled(true);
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
            BufferedImage slab = slab(w, h);
            if (slab != null) {
                g2.drawImage(slab, 0, 0, null);
            } else {
                g2.setColor(new Color(150, 142, 134));
                g2.fillRect(0, 0, w, h);
            }
            if (!hasData) {
                g2.setColor(new Color(20, 18, 22, 120));
                g2.fillRect(0, 0, w, h);
            } else if (getModel().isRollover() && !isSelected()) {
                g2.setColor(new Color(255, 255, 255, 40));
                g2.fillRect(0, 0, w, h);
            }
            Color ink = hasData ? INK : INK_MUTED;
            g2.setColor(ink);
            g2.setFont(GameFonts.hand(h * 0.40f));
            int x = 28;
            g2.drawString(line1, x, (int) (h * 0.44));
            g2.setFont(GameFonts.text(java.awt.Font.PLAIN, Math.max(12, Math.round(h * 0.18f))));
            g2.drawString(line2, x, (int) (h * 0.78));
            if (isSelected() || isFocusOwner()) {
                g2.setColor(isSelected() ? SELECT_RING : new Color(255, 236, 170, 140));
                g2.setStroke(new BasicStroke(isSelected() ? 4f : 2f));
                g2.drawRect(3, 3, w - 7, h - 7);
            }
            g2.dispose();
        }

        private BufferedImage slab(int w, int h) {
            if (cache != null && cacheW == w && cacheH == h) {
                return cache;
            }
            java.util.Optional<BufferedImage> src = assets.loader().get(SketchAssets.STONE_PANEL);
            if (src.isEmpty()) {
                return null;
            }
            cache = StonePanel.nineSlice(src.get(), w, h, 5);
            cacheW = w;
            cacheH = h;
            return cache;
        }
    }
}
