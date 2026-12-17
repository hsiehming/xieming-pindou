import java.io.File;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;

/** 程序入口。 */
public class Main {
    public static void main(final String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // 使用 Java 默认外观。
        }
        installFontsAndTexts();

        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                final MainFrame frame = new MainFrame();
                frame.setVisible(true);
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        frame.centerOnScreen();
                        frame.toFront();
                    }
                });
                if (args.length > 0) {
                    final File file = new File(args[0]);
                    if (file.isFile()) {
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override
                            public void run() {
                                frame.openFile(file);
                            }
                        });
                    }
                }
            }
        });
    }

    private static void installFontsAndTexts() {
        FontUIResource normal = new FontUIResource(Theme.ui(12));
        FontUIResource normal13 = new FontUIResource(Theme.ui(13));
        FontUIResource bold = new FontUIResource(Theme.uiBold(12));

        UIManager.put("Label.font", normal);
        UIManager.put("Button.font", normal);
        UIManager.put("ToggleButton.font", normal);
        UIManager.put("CheckBox.font", normal);
        UIManager.put("RadioButton.font", normal);
        UIManager.put("ComboBox.font", normal);
        UIManager.put("Spinner.font", normal13);
        UIManager.put("TextField.font", normal13);
        UIManager.put("FormattedTextField.font", normal13);
        UIManager.put("List.font", normal);
        UIManager.put("Table.font", normal);
        UIManager.put("ToolTip.font", normal);
        UIManager.put("OptionPane.messageFont", normal13);
        UIManager.put("OptionPane.buttonFont", normal);
        UIManager.put("FileChooser.font", normal);
        UIManager.put("Menu.font", normal);
        UIManager.put("MenuItem.font", normal);
        UIManager.put("TabbedPane.font", bold);

        UIManager.put("ToolTip.background", new java.awt.Color(0x332E2A));
        UIManager.put("ToolTip.foreground", new java.awt.Color(0xFFFBF7));
        UIManager.put("ToolTip.border", javax.swing.BorderFactory.createEmptyBorder(6, 8, 6, 8));

        UIManager.put("FileChooser.openDialogTitleText", "打开图片");
        UIManager.put("FileChooser.saveDialogTitleText", "保存文件");
        UIManager.put("FileChooser.lookInLabelText", "位置");
        UIManager.put("FileChooser.fileNameLabelText", "文件名");
        UIManager.put("FileChooser.filesOfTypeLabelText", "文件类型");
        UIManager.put("FileChooser.openButtonText", "打开");
        UIManager.put("FileChooser.openButtonToolTipText", "打开所选文件");
        UIManager.put("FileChooser.saveButtonText", "保存");
        UIManager.put("FileChooser.saveButtonToolTipText", "保存文件");
        UIManager.put("FileChooser.cancelButtonText", "取消");
        UIManager.put("FileChooser.cancelButtonToolTipText", "取消");
        UIManager.put("FileChooser.upFolderToolTipText", "上一级");
        UIManager.put("FileChooser.homeFolderToolTipText", "主目录");
        UIManager.put("FileChooser.newFolderToolTipText", "新建文件夹");
        UIManager.put("FileChooser.listViewButtonToolTipText", "列表");
        UIManager.put("FileChooser.detailsViewButtonToolTipText", "详细信息");
        UIManager.put("FileChooser.acceptAllFileFilterText", "所有文件");

        UIManager.put("OptionPane.okButtonText", "确定");
        UIManager.put("OptionPane.cancelButtonText", "取消");
        UIManager.put("OptionPane.yesButtonText", "是");
        UIManager.put("OptionPane.noButtonText", "否");
    }

}