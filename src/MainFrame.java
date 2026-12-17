import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.TransferHandler;
import javax.swing.filechooser.FileNameExtensionFilter;

/** 主窗口。 */
public class MainFrame extends JFrame {
    private static final String HINT = "Ctrl + 滚轮缩放 · 鼠标悬停查看格子色号";
    private static final String EMPTY = "empty";
    private static final String LIST = "list";

    private BufferedImage sourceImage;
    private File sourceFile;
    private BeadConverter.Pattern pattern;

    private final SourcePreviewPanel sourcePreview;
    private final PatternPreviewPanel preview;
    private final JSpinner widthSpinner;
    private final JSpinner colorSpinner;
    private final JCheckBox transparentBox;
    private final JCheckBox ditherBox;
    private final UiComponents.ChipToggle gridToggle;
    private final UiComponents.ChipToggle codesToggle;
    private final JLabel outputSizeLabel;
    private final JLabel previewStatsLabel;
    private final JLabel scaleLabel;
    private final JLabel statusLabel;
    private final JLabel dimValue;
    private final JLabel colorValue;
    private final JLabel beadValue;
    private final JLabel usageSubtitle;
    private final DefaultListModel<BeadConverter.Usage> usageModel;
    private final JList<BeadConverter.Usage> usageList;
    private final UsageRenderer usageRenderer;
    private final JPanel usageCards;
    private final JPanel usageEmpty;
    private final UiComponents.FlatButton exportChartButton;
    private final UiComponents.FlatButton exportPixelButton;
    private final UiComponents.FlatButton copyButton;
    private final UiComponents.FlatButton csvButton;

    private final Timer debounce;
    private Timer statusTimer;
    private int conversionToken;
    private int loadToken;
    private File lastDirectory;

    public MainFrame() {
        super("MARD 拼豆图案生成器");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1080, 680));
        setIconImage(buildAppIcon());

        widthSpinner = makeSpinner(48, 8, 200, 1);
        colorSpinner = makeSpinner(24, 2, 96, 1);
        transparentBox = makeCheckBox("透明背景不铺豆", true,
                "图片的透明区域在图纸中留空；关闭后会用白色填充。");
        ditherBox = makeCheckBox("开启颜色抖动", false,
                "用 Floyd–Steinberg 抖动改善渐变色阶，细节更细腻，但会出现少量杂色。");

        sourcePreview = new SourcePreviewPanel(this::chooseImage, this::openFile);
        preview = new PatternPreviewPanel();

        gridToggle = new UiComponents.ChipToggle("网格");
        gridToggle.setSelected(true);
        gridToggle.setToolTipText("显示或隐藏每一格的网格线");
        codesToggle = new UiComponents.ChipToggle("色号");
        codesToggle.setSelected(false);
        codesToggle.setToolTipText("显示逐格色号（点击后会自动放大到可读尺寸）");

        outputSizeLabel = new JLabel("等待选择图片");
        outputSizeLabel.setFont(Theme.ui(11));
        outputSizeLabel.setForeground(Theme.MUTED);

        previewStatsLabel = new JLabel("尚未生成");
        previewStatsLabel.setFont(Theme.ui(11));
        previewStatsLabel.setForeground(Theme.MUTED);

        scaleLabel = new JLabel("12 px", SwingConstants.CENTER);
        scaleLabel.setFont(Theme.mono(10));
        scaleLabel.setForeground(Theme.MUTED);
        scaleLabel.setPreferredSize(new Dimension(48, 28));

        statusLabel = new JLabel(HINT);
        statusLabel.setFont(Theme.ui(10));
        statusLabel.setForeground(Theme.MUTED);

        dimValue = statValue();
        colorValue = statValue();
        beadValue = statValue();
        usageSubtitle = new JLabel("按用量从多到少排序");
        usageSubtitle.setFont(Theme.ui(10));
        usageSubtitle.setForeground(Theme.MUTED);

        usageModel = new DefaultListModel<BeadConverter.Usage>();
        usageList = new JList<BeadConverter.Usage>(usageModel);
        usageList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        usageList.setFixedCellHeight(48);
        usageList.setBackground(Theme.CARD);
        usageList.setBorder(BorderFactory.createEmptyBorder());
        usageList.setFocusable(false);
        usageRenderer = new UsageRenderer();
        usageList.setCellRenderer(usageRenderer);

        usageCards = new JPanel(new CardLayout());
        usageCards.setOpaque(false);
        usageEmpty = buildUsageEmpty();

        exportChartButton = new UiComponents.FlatButton("导出图纸", UiComponents.FlatButton.Style.PRIMARY);
        exportChartButton.setToolTipText("导出可打印的 PNG 图纸（Ctrl+S）");
        exportPixelButton = new UiComponents.FlatButton("导出像素图", UiComponents.FlatButton.Style.HEADER);
        exportPixelButton.setToolTipText("导出无网格的纯像素图（Ctrl+Shift+S）");
        copyButton = new UiComponents.FlatButton("复制清单", UiComponents.FlatButton.Style.SECONDARY, true);
        copyButton.setToolTipText("复制全部色号和数量到剪贴板");
        csvButton = new UiComponents.FlatButton("导出 CSV", UiComponents.FlatButton.Style.SECONDARY, true);
        csvButton.setToolTipText("导出 Excel 可打开的用量表（Ctrl+E）");

        debounce = new Timer(110, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                startConversion();
            }
        });
        debounce.setRepeats(false);

        buildInterface();
        bindActions();
        installShortcuts();
        installGlobalDropTarget();
        updateActionsEnabled(false);
        setSizeForScreen();
        centerOnScreen();
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                centerOnScreen();
            }
        });
    }

    /** 将窗口放到当前工作区中央。 */
    public void centerOnScreen() {
        Rectangle work = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setLocation(work.x + (work.width - getWidth()) / 2,
                work.y + (work.height - getHeight()) / 2);
    }

    private void buildInterface() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.add(buildHeader(), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(14, 0));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(16, 18, 18, 18));

        JScrollPane sidebar = UiComponents.scroll(buildSidebar(), Theme.BG, true);
        sidebar.setPreferredSize(new Dimension(292, 0));
        sidebar.setOpaque(false);
        sidebar.getViewport().setOpaque(true);
        sidebar.getViewport().setBackground(Theme.BG);
        sidebar.setBorder(BorderFactory.createEmptyBorder());
        sidebar.getVerticalScrollBar().setOpaque(false);

        body.add(sidebar, BorderLayout.WEST);
        body.add(buildPreviewCard(), BorderLayout.CENTER);
        body.add(buildUsageCard(), BorderLayout.EAST);
        root.add(body, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildSidebar() {
        JPanel side = new JPanel();
        side.setOpaque(false);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 4));

        JPanel imageCard = buildImageCard();
        JPanel settings = buildSettingsCard();
        JPanel tip = buildTipCard();
        side.add(imageCard);
        side.add(Box.createVerticalStrut(12));
        side.add(settings);
        side.add(Box.createVerticalStrut(12));
        side.add(tip);
        side.add(Box.createVerticalGlue());
        return side;
    }

    private JPanel buildImageCard() {
        UiComponents.CardPanel card = new UiComponents.CardPanel(null);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel heading = transparentPanel(new BorderLayout());
        JLabel title = new JLabel("源图片");
        title.setFont(Theme.uiBold(13));
        title.setForeground(Theme.TEXT);
        heading.add(title, BorderLayout.WEST);
        UiComponents.FlatButton choose = new UiComponents.FlatButton("选择", UiComponents.FlatButton.Style.QUIET, true);
        choose.setToolTipText("打开一张图片（Ctrl+O）");
        choose.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                chooseImage();
            }
        });
        heading.add(choose, BorderLayout.EAST);
        card.add(heading);
        card.add(Box.createVerticalStrut(10));

        sourcePreview.setAlignmentX(Component.LEFT_ALIGNMENT);
        sourcePreview.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
        card.add(sourcePreview);
        card.add(Box.createVerticalStrut(8));

        JLabel hint = new JLabel("PNG / JPG / BMP / GIF · 可拖入");
        hint.setFont(Theme.ui(10));
        hint.setForeground(Theme.MUTED);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(hint);

        Dimension preferred = card.getPreferredSize();
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferred.height));
        return card;
    }

    private JPanel buildSettingsCard() {
        UiComponents.CardPanel card = new UiComponents.CardPanel(null);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel heading = transparentPanel(new BorderLayout());
        JLabel title = new JLabel("图案设置");
        title.setFont(Theme.uiBold(13));
        title.setForeground(Theme.TEXT);
        heading.add(title, BorderLayout.WEST);
        JLabel palette = new JLabel("221 色");
        palette.setFont(Theme.uiBold(10));
        palette.setForeground(Theme.ACCENT_DARK);
        palette.setToolTipText("MARD 221 色参考色卡");
        palette.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 9));
        heading.add(palette, BorderLayout.EAST);
        card.add(heading);
        card.add(Box.createVerticalStrut(12));

        JPanel widthRow = transparentPanel(new BorderLayout(8, 0));
        JLabel widthLabel = fieldLabel("列数（宽）");
        widthRow.add(widthLabel, BorderLayout.WEST);
        JPanel widthValue = transparentPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        widthSpinner.setToolTipText("图纸横向有多少颗豆；高度会按原图比例自动计算");
        widthValue.add(widthSpinner);
        JLabel unit = new JLabel("格");
        unit.setFont(Theme.ui(11));
        unit.setForeground(Theme.MUTED);
        widthValue.add(unit);
        widthRow.add(widthValue, BorderLayout.EAST);
        card.add(widthRow);
        card.add(Box.createVerticalStrut(6));

        JPanel presets = transparentPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        JLabel presetLabel = new JLabel("常用");
        presetLabel.setFont(Theme.ui(10));
        presetLabel.setForeground(Theme.MUTED);
        presets.add(presetLabel);
        int[] presetValues = {29, 48, 58, 96};
        for (final int value : presetValues) {
            UiComponents.FlatButton button = new UiComponents.FlatButton(String.valueOf(value),
                    UiComponents.FlatButton.Style.SECONDARY, true);
            button.setToolTipText(value == 29 ? "一块 29×29 小板" : value == 58 ? "约四块 29×29 小板" : "宽度 " + value + " 格");
            button.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    widthSpinner.setValue(Integer.valueOf(value));
                }
            });
            presets.add(button);
        }
        card.add(presets);
        card.add(Box.createVerticalStrut(4));

        outputSizeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(outputSizeLabel);
        card.add(Box.createVerticalStrut(13));

        JPanel colorRow = transparentPanel(new BorderLayout(8, 0));
        colorRow.add(fieldLabel("最多颜色"), BorderLayout.WEST);
        JPanel colorValuePanel = transparentPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        colorSpinner.setToolTipText("颜色越多过渡越细腻，但需要准备更多色号；建议 16–32 色");
        colorValuePanel.add(colorSpinner);
        JLabel colorUnit = new JLabel("色");
        colorUnit.setFont(Theme.ui(11));
        colorUnit.setForeground(Theme.MUTED);
        colorValuePanel.add(colorUnit);
        colorRow.add(colorValuePanel, BorderLayout.EAST);
        card.add(colorRow);
        card.add(Box.createVerticalStrut(10));

        transparentBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        ditherBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(transparentBox);
        card.add(Box.createVerticalStrut(3));
        card.add(ditherBox);

        Dimension preferred = card.getPreferredSize();
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferred.height));
        return card;
    }

    private JPanel buildTipCard() {
        UiComponents.CardPanel card = new UiComponents.CardPanel(new BorderLayout(), 12,
                new Color(0xF8F3EC), null);
        card.setBorder(BorderFactory.createEmptyBorder(11, 13, 12, 13));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel title = new JLabel("小提示");
        title.setFont(Theme.uiBold(11));
        title.setForeground(Theme.ACCENT_DARK);
        JLabel body = new JLabel("<html><body style='width:225px'>"
                + "色号来自 MARD 221 色卡，可直接用于买豆。<br>"
                + "列数决定成品大小；58 格约用 4 块 29×29 拼豆板。"
                + "</body></html>");
        body.setFont(Theme.ui(10));
        body.setForeground(Theme.MUTED);
        body.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));

        JPanel wrap = transparentPanel(new BorderLayout());
        wrap.add(title, BorderLayout.NORTH);
        wrap.add(body, BorderLayout.CENTER);
        card.add(wrap, BorderLayout.CENTER);

        Dimension preferred = card.getPreferredSize();
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferred.height));
        return card;
    }

    private JPanel buildPreviewCard() {
        UiComponents.CardPanel card = new UiComponents.CardPanel(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(13, 13, 10, 13));

        JPanel header = transparentPanel(null);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        JPanel titleRow = transparentPanel(new BorderLayout(8, 0));
        JLabel title = new JLabel("像素预览");
        title.setFont(Theme.uiBold(14));
        title.setForeground(Theme.TEXT);
        titleRow.add(title, BorderLayout.WEST);
        previewStatsLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        titleRow.add(previewStatsLabel, BorderLayout.EAST);
        header.add(titleRow);
        header.add(Box.createVerticalStrut(9));

        JPanel tools = transparentPanel(null);
        tools.setLayout(new BoxLayout(tools, BoxLayout.X_AXIS));
        tools.add(gridToggle);
        tools.add(Box.createHorizontalStrut(6));
        tools.add(codesToggle);
        tools.add(Box.createHorizontalGlue());

        UiComponents.FlatButton zoomOut = new UiComponents.FlatButton("−",
                UiComponents.FlatButton.Style.SECONDARY, true);
        zoomOut.setToolTipText("缩小预览");
        zoomOut.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                preview.zoom(-1);
            }
        });
        UiComponents.FlatButton zoomIn = new UiComponents.FlatButton("+",
                UiComponents.FlatButton.Style.SECONDARY, true);
        zoomIn.setToolTipText("放大预览（也可以 Ctrl + 滚轮）");
        zoomIn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                preview.zoom(1);
            }
        });
        UiComponents.FlatButton fit = new UiComponents.FlatButton("适应",
                UiComponents.FlatButton.Style.QUIET, true);
        fit.setToolTipText("缩放至完整显示整张图案");
        fit.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                fitPreview();
            }
        });
        tools.add(zoomOut);
        tools.add(Box.createHorizontalStrut(4));
        tools.add(scaleLabel);
        tools.add(Box.createHorizontalStrut(4));
        tools.add(zoomIn);
        tools.add(Box.createHorizontalStrut(4));
        tools.add(fit);
        header.add(tools);
        header.add(Box.createVerticalStrut(9));

        card.add(header, BorderLayout.NORTH);

        JScrollPane scroll = UiComponents.scroll(preview, preview.getBackground(), false);
        scroll.getViewport().setBackground(preview.getBackground());
        scroll.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (preview.isFitMode()) {
                    fitPreview();
                }
            }
        });
        card.add(scroll, BorderLayout.CENTER);

        JPanel footer = transparentPanel(new BorderLayout(10, 0));
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(7, 2, 0, 2)));
        footer.add(statusLabel, BorderLayout.WEST);
        JLabel zoomHint = new JLabel("Ctrl + 滚轮缩放");
        zoomHint.setFont(Theme.ui(10));
        zoomHint.setForeground(Theme.FAINT);
        footer.add(zoomHint, BorderLayout.EAST);
        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildUsageCard() {
        UiComponents.CardPanel card = new UiComponents.CardPanel(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(14, 14, 12, 14));

        JPanel top = transparentPanel(null);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        JPanel titleRow = transparentPanel(new BorderLayout());
        JLabel title = new JLabel("用量清单");
        title.setFont(Theme.uiBold(14));
        title.setForeground(Theme.TEXT);
        titleRow.add(title, BorderLayout.WEST);
        usageSubtitle.setHorizontalAlignment(SwingConstants.RIGHT);
        titleRow.add(usageSubtitle, BorderLayout.EAST);
        top.add(titleRow);
        top.add(Box.createVerticalStrut(10));

        JPanel stats = new UiComponents.CardPanel(new GridLayout(1, 3), 12, Theme.CARD_SOFT, null);
        stats.setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));
        stats.add(statCell(dimValue, "格数"));
        stats.add(statCell(colorValue, "颜色"));
        stats.add(statCell(beadValue, "豆数"));
        stats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        top.add(stats);
        top.add(Box.createVerticalStrut(10));
        card.add(top, BorderLayout.NORTH);

        card.add(usageCards, BorderLayout.CENTER);

        JPanel actions = transparentPanel(new GridLayout(1, 2, 8, 0));
        actions.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        actions.add(copyButton);
        actions.add(csvButton);
        card.add(actions, BorderLayout.SOUTH);

        usageCards.removeAll();
        usageCards.add(usageEmpty, EMPTY);
        JScrollPane usageScroll = UiComponents.scroll(usageList, Theme.CARD, true);
        usageCards.add(usageScroll, LIST);
        ((CardLayout) usageCards.getLayout()).show(usageCards, EMPTY);
        return card;
    }

    private JPanel buildUsageEmpty() {
        JPanel panel = transparentPanel(new BorderLayout());
        JPanel center = transparentPanel(null);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        JLabel icon = new JLabel(new BeadStackIcon());
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel title = new JLabel("还没有图案");
        title.setFont(Theme.uiBold(13));
        title.setForeground(Theme.TEXT);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel sub = new JLabel("<html><div style='text-align:center;width:210px'>"
                + "选择图片后，这里会列出<br>每一种 MARD 豆的用量。</div></html>");
        sub.setFont(Theme.ui(11));
        sub.setForeground(Theme.MUTED);
        sub.setHorizontalAlignment(SwingConstants.CENTER);
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);

        center.add(Box.createVerticalGlue());
        center.add(icon);
        center.add(Box.createVerticalStrut(8));
        center.add(title);
        center.add(Box.createVerticalStrut(4));
        center.add(sub);
        center.add(Box.createVerticalGlue());
        panel.add(center, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildHeader() {
        HeaderPanel header = new HeaderPanel();
        header.setLayout(new BorderLayout(16, 0));
        header.setBorder(BorderFactory.createEmptyBorder(14, 22, 14, 22));

        JPanel left = transparentPanel(new BorderLayout(12, 0));
        left.add(new LogoMark(), BorderLayout.WEST);
        JPanel titles = transparentPanel(null);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("MARD 拼豆图案生成器");
        title.setFont(Theme.uiBold(20));
        title.setForeground(new Color(0xFFFBF7));
        JLabel subtitle = new JLabel("把图片排成一颗颗豆 · 自动匹配色号与用量");
        subtitle.setFont(Theme.ui(11));
        subtitle.setForeground(new Color(0xCBBEB2));
        titles.add(Box.createVerticalGlue());
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));
        titles.add(subtitle);
        titles.add(Box.createVerticalGlue());
        left.add(titles, BorderLayout.CENTER);
        header.add(left, BorderLayout.WEST);

        JPanel actions = transparentPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        UiComponents.FlatButton open = new UiComponents.FlatButton("打开图片",
                UiComponents.FlatButton.Style.HEADER);
        open.setToolTipText("选择一张图片（Ctrl+O）");
        open.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                chooseImage();
            }
        });
        exportPixelButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                exportPixelArt();
            }
        });
        exportChartButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                exportChart();
            }
        });
        actions.add(open);
        actions.add(exportPixelButton);
        actions.add(exportChartButton);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private void bindActions() {
        widthSpinner.addChangeListener(e -> onSettingsChanged());
        colorSpinner.addChangeListener(e -> onSettingsChanged());
        transparentBox.addActionListener(e -> onSettingsChanged());
        ditherBox.addActionListener(e -> onSettingsChanged());
        gridToggle.addActionListener(e -> preview.setShowGrid(gridToggle.isSelected()));
        codesToggle.addActionListener(e -> {
            preview.setShowCodes(codesToggle.isSelected());
            if (codesToggle.isSelected() && preview.getCellSize() < 16 && pattern != null) {
                preview.zoom(16 - preview.getCellSize());
                showTransientStatus("已放大预览：逐格色号现已显示");
            }
        });
        preview.addPropertyChangeListener("cellSize", e -> {
            int size = ((Integer) e.getNewValue()).intValue();
            scaleLabel.setText(size + " px");
        });
        copyButton.addActionListener(e -> copyUsage());
        csvButton.addActionListener(e -> exportCsv());

        statusTimer = new Timer(4500, e -> statusLabel.setText(HINT));
        statusTimer.setRepeats(false);
    }

    private void installShortcuts() {
        JComponent root = getRootPane();
        bindKey(root, "control O", "open", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                chooseImage();
            }
        });
        bindKey(root, "control S", "saveChart", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                exportChart();
            }
        });
        bindKey(root, "control shift S", "savePixel", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                exportPixelArt();
            }
        });
        bindKey(root, "control E", "saveCsv", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                exportCsv();
            }
        });
        bindKey(root, "control 0", "fit", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                fitPreview();
            }
        });
    }

    private void bindKey(JComponent component, String key, String name, AbstractAction action) {
        component.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), name);
        component.getActionMap().put(name, action);
    }

    private void onSettingsChanged() {
        updateOutputSize();
        if (sourceImage != null) {
            debounce.restart();
            statusLabel.setText("参数已更新，正在重新生成…");
            statusTimer.stop();
        }
    }

    private void updateOutputSize() {
        if (sourceImage == null) {
            outputSizeLabel.setText("等待选择图片");
            return;
        }
        int columns = ((Integer) widthSpinner.getValue()).intValue();
        int rows = (int) Math.round(sourceImage.getHeight() * (columns / (double) sourceImage.getWidth()));
        rows = Math.max(1, Math.min(1200, rows));
        outputSizeLabel.setText("输出 " + columns + " × " + rows + " 格 · "
                + String.format(Locale.US, "%,d", columns * rows) + " 个格子位置");
    }

    public void chooseImage() {
        JFileChooser chooser = new JFileChooser(lastDirectory != null ? lastDirectory : picturesDirectory());
        chooser.setDialogTitle("选择一张图片");
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(
                "图片文件 (*.png, *.jpg, *.jpeg, *.bmp, *.gif)", "png", "jpg", "jpeg", "bmp", "gif"));
        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            openFile(chooser.getSelectedFile());
        }
    }

    /** 从文件或拖放路径打开图片。 */
    public void openFile(File file) {
        if (file == null || !file.isFile()) {
            showError("找不到文件", "文件不存在或不可读取：\n" + (file == null ? "" : file.getAbsolutePath()));
            return;
        }
        final int token = ++loadToken;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        statusLabel.setText("正在读取图片…");
        statusTimer.stop();
        SwingWorker<BufferedImage, Void> worker = new SwingWorker<BufferedImage, Void>() {
            @Override
            protected BufferedImage doInBackground() throws Exception {
                return BeadConverter.loadImage(file);
            }

            @Override
            protected void done() {
                if (token != loadToken) {
                    return;
                }
                setCursor(Cursor.getDefaultCursor());
                try {
                    BufferedImage image = get();
                    if (image == null) {
                        showError("无法读取图片", "这个文件不是可识别的图片格式，或文件已损坏。\n"
                                + "支持 PNG、JPG、BMP、GIF。");
                        statusLabel.setText(HINT);
                        return;
                    }
                    sourceImage = image;
                    sourceFile = file;
                    lastDirectory = file.getParentFile();
                    sourcePreview.setImage(image);
                    setTitle("MARD 拼豆图案生成器 — " + file.getName());
                    updateOutputSize();
                    showTransientStatus("图片已载入，正在生成图案…");
                    startConversion();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    showError("无法读取图片", messageOf(cause));
                    statusLabel.setText(HINT);
                }
            }
        };
        worker.execute();
    }

    private void startConversion() {
        if (sourceImage == null) {
            return;
        }
        final int token = ++conversionToken;
        final BufferedImage image = sourceImage;
        final BeadConverter.Options options = new BeadConverter.Options();
        options.columns = ((Integer) widthSpinner.getValue()).intValue();
        options.maxColors = ((Integer) colorSpinner.getValue()).intValue();
        options.dither = ditherBox.isSelected();
        options.keepTransparent = transparentBox.isSelected();

        previewStatsLabel.setText("生成中…");
        previewStatsLabel.setForeground(Theme.ACCENT_DARK);
        statusLabel.setText("正在把图片排成豆…");
        statusTimer.stop();

        SwingWorker<BeadConverter.Pattern, Void> worker = new SwingWorker<BeadConverter.Pattern, Void>() {
            @Override
            protected BeadConverter.Pattern doInBackground() {
                return BeadConverter.convert(image, options);
            }

            @Override
            protected void done() {
                if (token != conversionToken) {
                    return;
                }
                try {
                    BeadConverter.Pattern result = get();
                    applyPattern(result);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    showError("生成失败", messageOf(cause));
                    previewStatsLabel.setText("生成失败");
                    previewStatsLabel.setForeground(Theme.ACCENT);
                    statusLabel.setText(HINT);
                }
            }
        };
        worker.execute();
    }

    private void applyPattern(BeadConverter.Pattern result) {
        pattern = result;
        preview.setPattern(pattern);
        usageModel.clear();
        int max = 1;
        for (BeadConverter.Usage usage : pattern.usage) {
            usageModel.addElement(usage);
            max = Math.max(max, usage.count);
        }
        usageRenderer.setMaxCount(max);

        dimValue.setText(pattern.columns + "×" + pattern.rows);
        colorValue.setText(String.valueOf(pattern.colorCount()));
        beadValue.setText(formatNumber(pattern.beadCount));
        previewStatsLabel.setText(pattern.columns + " × " + pattern.rows
                + " · " + pattern.colorCount() + " 色 · " + formatNumber(pattern.beadCount) + " 颗");
        previewStatsLabel.setForeground(Theme.MUTED);
        usageSubtitle.setText(pattern.colorCount() + " 色 · 按用量排序");

        CardLayout cards = (CardLayout) usageCards.getLayout();
        if (pattern.colorCount() > 0) {
            cards.show(usageCards, LIST);
        } else {
            cards.show(usageCards, EMPTY);
        }
        updateActionsEnabled(pattern.colorCount() > 0);
        if (pattern.colorCount() == 0) {
            showTransientStatus("这张图片完全是透明区域，当前没有需要放置的豆。");
        } else {
            showTransientStatus("完成：使用 " + pattern.colorCount() + " 种 MARD 色号，共 "
                    + formatNumber(pattern.beadCount) + " 颗豆。");
        }
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                fitPreview();
            }
        });
    }

    private void updateActionsEnabled(boolean hasPattern) {
        copyButton.setEnabled(hasPattern);
        csvButton.setEnabled(hasPattern);
        exportChartButton.setEnabled(hasPattern);
        exportPixelButton.setEnabled(hasPattern);
    }

    private void fitPreview() {
        JComponent viewport = null;
        Component parent = preview.getParent();
        if (parent instanceof javax.swing.JViewport) {
            viewport = (JComponent) parent;
        }
        if (viewport != null) {
            preview.fitTo(viewport.getWidth(), viewport.getHeight());
        } else {
            preview.fitTo(preview.getParent() == null ? 600 : preview.getParent().getWidth(),
                    preview.getParent() == null ? 460 : preview.getParent().getHeight());
        }
    }

    private void copyUsage() {
        if (pattern == null) {
            return;
        }
        StringSelection selection = new StringSelection(ChartExporter.usageAsText(pattern));
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(selection, selection);
        showTransientStatus("用量清单已复制到剪贴板。");
    }

    private void exportChart() {
        if (pattern == null || !exportChartButton.isEnabled()) {
            return;
        }
        final File file = chooseSaveFile("导出拼豆图纸", defaultBaseName() + "-图纸.png",
                "PNG 图片 (*.png)", "png");
        if (file == null) {
            return;
        }
        final BeadConverter.Pattern snapshot = pattern;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        statusLabel.setText("正在渲染图纸…");
        statusTimer.stop();
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                ChartExporter.exportChart(snapshot, file);
                return null;
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    get();
                    showTransientStatus("图纸已导出：" + file.getName());
                    statusLabel.setToolTipText(file.getAbsolutePath());
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    showError("图纸导出失败", messageOf(cause));
                    statusLabel.setText(HINT);
                }
            }
        };
        worker.execute();
    }

    private void exportPixelArt() {
        if (pattern == null || !exportPixelButton.isEnabled()) {
            return;
        }
        final File file = chooseSaveFile("导出像素图", defaultBaseName() + "-像素图.png",
                "PNG 图片 (*.png)", "png");
        if (file == null) {
            return;
        }
        final BeadConverter.Pattern snapshot = pattern;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                ChartExporter.exportPixelArt(snapshot, file);
                return null;
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    get();
                    showTransientStatus("像素图已导出：" + file.getName());
                    statusLabel.setToolTipText(file.getAbsolutePath());
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    showError("像素图导出失败", messageOf(cause));
                    statusLabel.setText(HINT);
                }
            }
        };
        worker.execute();
    }

    private void exportCsv() {
        if (pattern == null || !csvButton.isEnabled()) {
            return;
        }
        final File file = chooseSaveFile("导出用量 CSV", defaultBaseName() + "-用量.csv",
                "CSV 表格 (*.csv)", "csv");
        if (file == null) {
            return;
        }
        try {
            ChartExporter.exportCsv(pattern, file);
            showTransientStatus("用量表已导出：" + file.getName());
            statusLabel.setToolTipText(file.getAbsolutePath());
        } catch (IOException ex) {
            showError("CSV 导出失败", messageOf(ex));
        }
    }

    private File chooseSaveFile(String title, String defaultName, String filterText,
            String extension) {
        JFileChooser chooser = new JFileChooser(lastDirectory != null ? lastDirectory : picturesDirectory());
        chooser.setDialogTitle(title);
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(filterText, extension));
        chooser.setSelectedFile(new File(defaultName));
        int result = chooser.showSaveDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith("." + extension)) {
            file = new File(file.getParentFile(), file.getName() + "." + extension);
        }
        if (file.exists()) {
            int overwrite = JOptionPane.showConfirmDialog(this,
                    "文件已存在，要覆盖吗？\n" + file.getName(),
                    "确认覆盖", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (overwrite != JOptionPane.YES_OPTION) {
                return null;
            }
        }
        if (file.getParentFile() != null) {
            lastDirectory = file.getParentFile();
        }
        return file;
    }

    private String defaultBaseName() {
        String name = sourceFile == null ? "拼豆图案" : stripExtension(sourceFile.getName());
        name = name.replaceAll("[\\\\/:*?\"<>|]", "-").trim();
        if (name.isEmpty()) {
            name = "拼豆图案";
        }
        int columns = pattern == null ? ((Integer) widthSpinner.getValue()).intValue() : pattern.columns;
        int rows = pattern == null ? columns : pattern.rows;
        return name + "-MARD-" + columns + "x" + rows;
    }

    private void installGlobalDropTarget() {
        TransferHandler handler = new TransferHandler() {
            @Override
            public boolean canImport(TransferSupport support) {
                return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }

            @Override
            public boolean importData(TransferSupport support) {
                try {
                    Transferable transferable = support.getTransferable();
                    @SuppressWarnings("unchecked")
                    List<File> files = (List<File>) transferable.getTransferData(DataFlavor.javaFileListFlavor);
                    if (files != null && !files.isEmpty()) {
                        openFile(files.get(0));
                        return true;
                    }
                } catch (Exception ex) {
                    showError("拖放失败", messageOf(ex));
                }
                return false;
            }
        };
        ((JComponent) getContentPane()).setTransferHandler(handler);
    }

    private void showTransientStatus(String message) {
        statusLabel.setText(message);
        statusLabel.setToolTipText(message);
        statusTimer.restart();
    }

    private void showError(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }

    private static String messageOf(Throwable throwable) {
        String message = throwable.getMessage();
        if (message == null || message.trim().isEmpty()) {
            message = throwable.getClass().getSimpleName();
        }
        return message;
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static File picturesDirectory() {
        File pictures = new File(System.getProperty("user.home"), "Pictures");
        return pictures.isDirectory() ? pictures : new File(System.getProperty("user.home"));
    }

    private static JSpinner makeSpinner(int value, int min, int max, int step) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, min, max, step));
        spinner.setFont(Theme.monoBold(13));
        spinner.setPreferredSize(new Dimension(70, 30));
        spinner.setMaximumSize(new Dimension(78, 30));
        spinner.setMinimumSize(new Dimension(60, 28));
        JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
        JTextField field = editor.getTextField();
        field.setFont(Theme.monoBold(13));
        field.setHorizontalAlignment(JTextField.CENTER);
        field.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        return spinner;
    }

    private static JCheckBox makeCheckBox(String text, boolean selected, String tooltip) {
        JCheckBox box = new JCheckBox(text, selected);
        box.setOpaque(false);
        box.setFont(Theme.ui(11));
        box.setForeground(Theme.TEXT);
        box.setFocusPainted(false);
        box.setToolTipText(tooltip);
        box.setIconTextGap(7);
        return box;
    }

    private static JLabel fieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.ui(11));
        label.setForeground(Theme.TEXT);
        return label;
    }

    private static JLabel statValue() {
        JLabel label = new JLabel("—");
        label.setFont(Theme.monoBold(13));
        label.setForeground(Theme.TEXT);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }

    private static JPanel statCell(JLabel value, String caption) {
        JPanel cell = transparentPanel(null);
        cell.setLayout(new BoxLayout(cell, BoxLayout.Y_AXIS));
        value.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel label = new JLabel(caption);
        label.setFont(Theme.ui(9));
        label.setForeground(Theme.MUTED);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        cell.add(Box.createVerticalGlue());
        cell.add(value);
        cell.add(Box.createVerticalStrut(1));
        cell.add(label);
        cell.add(Box.createVerticalGlue());
        return cell;
    }

    private static JPanel transparentPanel(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    private void setSizeForScreen() {
        Rectangle bounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width = Math.min(1320, Math.max(1080, bounds.width - 60));
        int height = Math.min(860, Math.max(680, bounds.height - 60));
        setSize(width, height);
    }

    private static String formatNumber(int number) {
        return String.format(Locale.US, "%,d", number);
    }

    private static BufferedImage buildAppIcon() {
        int size = 64;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        Theme.antialias(g);
        g.setColor(new Color(0x302B27));
        g.fillRoundRect(0, 0, size - 1, size - 1, 16, 16);
        Color[] colors = {
                Theme.ACCENT, new Color(0xE7B35A), Theme.GREEN,
                new Color(0xD98B70), new Color(0xF2D9BA), new Color(0x8AA386)
        };
        for (int y = 0; y < 2; y++) {
            for (int x = 0; x < 2; x++) {
                g.setColor(colors[y * 2 + x]);
                g.fillOval(13 + x * 20, 13 + y * 20, 15, 15);
            }
        }
        g.setColor(new Color(0x7D8C79));
        g.fillOval(35, 35, 15, 15);
        g.dispose();
        return image;
    }

    // ---- 自定义绘制组件 ----

    private static class HeaderPanel extends JPanel {
        HeaderPanel() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            g2.setColor(Theme.HEADER);
            g2.fillRect(0, 0, getWidth(), getHeight());
            // 右侧淡淡的豆点装饰
            int[][] dots = {
                    {0, 0, 2}, {1, 1, 3}, {2, 0, 5}, {3, 1, 4}
            };
            Color[] dotColors = {
                    Theme.alpha(Theme.ACCENT, 42), Theme.alpha(new Color(0xE7B35A), 26),
                    Theme.alpha(Theme.GREEN, 35), Theme.alpha(Theme.ACCENT, 20)
            };
            for (int i = 0; i < dots.length; i++) {
                int cx = getWidth() - 390 + dots[i][0] * 34;
                int cy = 20 + dots[i][1] * 34;
                int r = 14 + dots[i][2] * 2;
                g2.setColor(dotColors[i]);
                g2.fillOval(cx - r / 2, cy - r / 2, r, r);
            }
            g2.setColor(Theme.alpha(Color.WHITE, 16));
            g2.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class LogoMark extends JPanel {
        LogoMark() {
            setOpaque(false);
            setPreferredSize(new Dimension(42, 42));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            g2.setColor(new Color(0x423B35));
            g2.fillRoundRect(0, 0, 41, 41, 13, 13);
            Color[] colors = {Theme.ACCENT, new Color(0xE7B35A), Theme.GREEN,
                    new Color(0x8AA386), new Color(0xF2D9BA), Theme.ACCENT};
            for (int y = 0; y < 2; y++) {
                for (int x = 0; x < 2; x++) {
                    g2.setColor(colors[y * 2 + x]);
                    g2.fillOval(8 + x * 13, 8 + y * 13, 11, 11);
                }
            }
            g2.setColor(new Color(0xD98B70));
            g2.fillOval(21, 21, 11, 11);
            g2.dispose();
        }
    }

    private static class BeadStackIcon implements Icon {
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            Color[] colors = {Theme.alpha(Theme.ACCENT, 150), Theme.alpha(Theme.GREEN, 120),
                    Theme.alpha(new Color(0xE7B35A), 150)};
            for (int i = 0; i < 3; i++) {
                g2.setColor(colors[i]);
                g2.fillRoundRect(x + i * 11, y + (i == 1 ? 0 : 6), 16, 16, 6, 6);
            }
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return 44;
        }

        @Override
        public int getIconHeight() {
            return 30;
        }
    }

    private static class UsageRenderer extends JPanel implements ListCellRenderer<BeadConverter.Usage> {
        private BeadConverter.Usage usage;
        private int maxCount = 1;

        UsageRenderer() {
            setOpaque(true);
        }

        void setMaxCount(int maxCount) {
            this.maxCount = Math.max(1, maxCount);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends BeadConverter.Usage> list,
                BeadConverter.Usage value, int index, boolean isSelected, boolean cellHasFocus) {
            this.usage = value;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(Theme.CARD);
            g2.fillRect(0, 0, w, h);
            g2.setColor(Theme.BORDER);
            g2.drawLine(2, h - 1, w - 2, h - 1);

            if (usage != null) {
                int swatchSize = 24;
                int sy = (h - swatchSize) / 2 - 2;
                g2.setColor(usage.color.awt);
                g2.fillRoundRect(3, sy, swatchSize, swatchSize, 7, 7);
                g2.setColor(Theme.alpha(Theme.BORDER_STRONG, 180));
                g2.drawRoundRect(3, sy, swatchSize, swatchSize, 7, 7);

                g2.setFont(Theme.monoBold(12));
                g2.setColor(Theme.TEXT);
                g2.drawString(usage.color.code, 36, h / 2 - 1);

                g2.setFont(Theme.mono(9));
                g2.setColor(Theme.MUTED);
                int hexX = 36;
                g2.drawString(usage.color.hex, hexX, h / 2 + 13);
                int groupX = hexX + g2.getFontMetrics().stringWidth(usage.color.hex) + 6;
                g2.setFont(Theme.ui(9));
                g2.drawString(usage.color.group, groupX, h / 2 + 13);

                String count = formatNumber(usage.count);
                g2.setFont(Theme.monoBold(11));
                FontMetrics fm = g2.getFontMetrics();
                int countWidth = fm.stringWidth(count);
                g2.setColor(Theme.TEXT);
                g2.drawString(count, w - 35 - countWidth, h / 2 + 1);
                g2.setFont(Theme.ui(9));
                g2.setColor(Theme.MUTED);
                g2.drawString("颗", w - 27, h / 2 + 1);

                int barLeft = 36;
                int barRight = w - 8;
                int barY = h - 7;
                g2.setColor(new Color(0xF3ECE5));
                g2.fillRoundRect(barLeft, barY, barRight - barLeft, 3, 3, 3);
                int fill = (int) Math.round((barRight - barLeft)
                        * (usage.count / (double) maxCount));
                g2.setColor(Theme.alpha(usage.color.awt, 130));
                g2.fillRoundRect(barLeft, barY, Math.max(2, fill), 3, 3, 3);
            }
            g2.dispose();
        }
    }
}