package com.devpassa.intellij.ui;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.WindowManager;
import com.intellij.util.ui.JBUI;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.AWTException;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class ScreenshotToolPanel extends JPanel {
    private static final DateTimeFormatter FILENAME_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss");

    private final Project project;
    private final JLabel status = new JLabel("");
    private final JLabel previewLabel = new JLabel("Capture a screenshot to begin.", SwingConstants.CENTER);
    private final JScrollPane previewScroll = new JScrollPane(previewLabel);

    private final JButton editButton = ToolPanelSupport.button("Edit");
    private final JButton copyButton = ToolPanelSupport.button("Copy");
    private final JButton saveButton = ToolPanelSupport.button("Save");
    private final JButton clearButton = ToolPanelSupport.button("Clear");

    private JComponent actionsToolbar;
    private BufferedImage currentImage;

    public ScreenshotToolPanel(Project project) {
        super(new BorderLayout());
        this.project = project;
        setBorder(JBUI.Borders.empty(10));

        JButton captureIdeButton = ToolPanelSupport.button("Capture IDE");
        JButton captureScreenButton = ToolPanelSupport.button("Capture Screen");
        JButton selectAreaButton = ToolPanelSupport.button("Select Area");

        captureIdeButton.addActionListener(event -> capture(this::captureIdeWindow, "IDE window captured."));
        captureScreenButton.addActionListener(event -> capture(this::captureEntireScreen, "Screen captured."));
        selectAreaButton.addActionListener(event -> capture(this::captureSelectedArea, "Area captured."));

        editButton.addActionListener(event -> editScreenshot());
        copyButton.addActionListener(event -> copyImage());
        saveButton.addActionListener(event -> saveImage());
        clearButton.addActionListener(event -> clear());

        JComponent captureToolbar = buildToolbar(captureIdeButton, captureScreenButton, selectAreaButton);
        actionsToolbar = buildToolbar(editButton, copyButton, saveButton, clearButton);
        actionsToolbar.setVisible(false);

        JPanel toolbars = new JPanel(new BorderLayout());
        toolbars.add(captureToolbar, BorderLayout.NORTH);
        toolbars.add(actionsToolbar, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout());
        top.add(toolbars, BorderLayout.CENTER);
        top.add(status, BorderLayout.SOUTH);

        previewLabel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        previewScroll.setBorder(BorderFactory.createTitledBorder("Preview"));
        previewScroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                updatePreview();
            }
        });

        add(top, BorderLayout.NORTH);
        add(previewScroll, BorderLayout.CENTER);
        setHasScreenshot(false);
    }

    private JComponent buildToolbar(JButton... buttons) {
        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);
        toolBar.setRollover(true);
        toolBar.setBorder(JBUI.Borders.empty(0, 0, 8, 0));

        for (int i = 0; i < buttons.length; i++) {
            toolBar.add(buttons[i]);
            if (i == 2) {
                toolBar.addSeparator(JBUI.size(10, 0));
            }
        }

        JScrollPane scrollPane = new JScrollPane(toolBar);
        scrollPane.setBorder(null);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scrollPane.getHorizontalScrollBar().setUnitIncrement(JBUI.scale(16));
        return scrollPane;
    }

    private void setHasScreenshot(boolean hasScreenshot) {
        actionsToolbar.setVisible(hasScreenshot);
        editButton.setEnabled(hasScreenshot);
        copyButton.setEnabled(hasScreenshot);
        saveButton.setEnabled(hasScreenshot);
        clearButton.setEnabled(hasScreenshot);
    }

    private void capture(CaptureOperation operation, String successMessage) {
        try {
            BufferedImage image = operation.capture();
            if (image == null) {
                ToolPanelSupport.setStatus(status, "Selection cancelled.", false);
                return;
            }

            currentImage = image;
            updatePreview();
            setHasScreenshot(true);
            ToolPanelSupport.setStatus(status, successMessage + " " + image.getWidth() + "x" + image.getHeight() + ".", false);
        } catch (RuntimeException | AWTException e) {
            ToolPanelSupport.setStatus(status, "Screenshot failed: " + e.getMessage(), true);
        }
    }

    private void editScreenshot() {
        if (currentImage == null) {
            ToolPanelSupport.setStatus(status, "Capture a screenshot first.", false);
            return;
        }

        Window owner = SwingUtilities.getWindowAncestor(this);
        ScreenshotEditDialog dialog = new ScreenshotEditDialog(owner, currentImage);
        dialog.setVisible(true);

        BufferedImage updated = dialog.getResult();
        if (updated != null) {
            currentImage = updated;
            updatePreview();
            ToolPanelSupport.setStatus(status, "Edited screenshot applied.", false);
        }
    }

    private void updatePreview() {
        if (currentImage == null) {
            previewLabel.setIcon(null);
            previewLabel.setText("Capture a screenshot to begin.");
            return;
        }

        Dimension viewSize = previewScroll.getViewport().getExtentSize();
        int maxWidth = Math.max(240, viewSize.width - 24);
        int maxHeight = Math.max(180, viewSize.height - 24);
        double scale = Math.min(1.0, Math.min(maxWidth / (double) currentImage.getWidth(), maxHeight / (double) currentImage.getHeight()));
        int width = Math.max(1, (int) Math.round(currentImage.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(currentImage.getHeight() * scale));
        Image scaled = currentImage.getScaledInstance(width, height, Image.SCALE_SMOOTH);

        previewLabel.setText("");
        previewLabel.setIcon(new javax.swing.ImageIcon(scaled));
    }

    private void copyImage() {
        if (currentImage == null) {
            ToolPanelSupport.setStatus(status, "Nothing to copy yet.", false);
            return;
        }

        Toolkit.getDefaultToolkit()
                .getSystemClipboard()
                .setContents(new ImageTransferable(currentImage), null);
        ToolPanelSupport.setStatus(status, "Copied image.", false);
    }

    private void saveImage() {
        if (currentImage == null) {
            ToolPanelSupport.setStatus(status, "Nothing to save yet.", false);
            return;
        }

        JFileChooser chooser = new JFileChooser(defaultDirectory());
        chooser.setDialogTitle("Save Screenshot");
        chooser.setFileFilter(new FileNameExtensionFilter("PNG image", "png"));
        chooser.setSelectedFile(new File("screenshot-" + FILENAME_TIME.format(LocalDateTime.now()) + ".png"));

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = ensurePngExtension(chooser.getSelectedFile());

        try {
            ImageIO.write(currentImage, "png", file);
            ToolPanelSupport.setStatus(status, "Saved " + file.getName() + ".", false);
        } catch (IOException e) {
            ToolPanelSupport.setStatus(status, "Unable to save image: " + e.getMessage(), true);
        }
    }

    private void clear() {
        currentImage = null;
        setHasScreenshot(false);
        updatePreview();
        ToolPanelSupport.setStatus(status, "", false);
    }

    private File defaultDirectory() {
        String basePath = project.getBasePath();

        if (basePath != null) {
            return new File(basePath);
        }

        return new File(System.getProperty("user.home"));
    }

    private File ensurePngExtension(File file) {
        if (file.getName().toLowerCase().endsWith(".png")) {
            return file;
        }

        return new File(file.getParentFile(), file.getName() + ".png");
    }

    private BufferedImage captureIdeWindow() throws AWTException {
        Frame frame = WindowManager.getInstance().getFrame(project);

        if (frame == null || !frame.isShowing()) {
            throw new IllegalStateException("IDE window is not available.");
        }

        Rectangle bounds = new Rectangle(frame.getLocationOnScreen(), frame.getSize());
        Robot robot = createRobot(frame.getGraphicsConfiguration());
        return robot.createScreenCapture(bounds);
    }

    private BufferedImage captureEntireScreen() throws AWTException {
        Rectangle bounds = getAllScreenBounds();
        Robot robot = new Robot();
        return robot.createScreenCapture(bounds);
    }

    private BufferedImage captureSelectedArea() throws AWTException {
        Rectangle screenBounds = getAllScreenBounds();
        BufferedImage screen = new Robot().createScreenCapture(screenBounds);
        Window owner = SwingUtilities.getWindowAncestor(this);
        Rectangle selected = AreaSelectionDialog.choose(owner, screen, screenBounds);

        if (selected == null) {
            return null;
        }

        return copyImage(screen.getSubimage(selected.x, selected.y, selected.width, selected.height));
    }

    private Robot createRobot(GraphicsConfiguration configuration) throws AWTException {
        GraphicsDevice device = configuration == null ? null : configuration.getDevice();
        return device == null ? new Robot() : new Robot(device);
    }

    private Rectangle getAllScreenBounds() {
        GraphicsEnvironment environment = GraphicsEnvironment.getLocalGraphicsEnvironment();
        Rectangle bounds = null;

        for (GraphicsDevice device : environment.getScreenDevices()) {
            Rectangle deviceBounds = device.getDefaultConfiguration().getBounds();
            bounds = bounds == null ? new Rectangle(deviceBounds) : bounds.union(deviceBounds);
        }

        if (bounds == null || bounds.isEmpty()) {
            throw new IllegalStateException("No screen devices found.");
        }

        return bounds;
    }

    private BufferedImage copyImage(BufferedImage source) {
        BufferedImage copy = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = copy.createGraphics();
        graphics.drawImage(source, 0, 0, null);
        graphics.dispose();
        return copy;
    }

    @FunctionalInterface
    private interface CaptureOperation {
        BufferedImage capture() throws AWTException;
    }

    private static final class ImageTransferable implements Transferable {
        private final Image image;

        private ImageTransferable(Image image) {
            this.image = image;
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }

            return image;
        }
    }

    private enum Tool {
        RECTANGLE,
        HIGHLIGHT,
        TEXT
    }

    private enum ColorChoice {
        RED(new Color(0xE5, 0x39, 0x35), new Color(0xE5, 0x39, 0x35, 60)),
        GREEN(new Color(0x18, 0x84, 0x5B), new Color(0x18, 0x84, 0x5B, 60));

        final Color stroke;
        final Color highlight;

        ColorChoice(Color stroke, Color highlight) {
            this.stroke = stroke;
            this.highlight = highlight;
        }
    }

    private static final class Annotation {
        final Tool tool;
        final ColorChoice color;
        final int strokeSize;
        final int fontSize;
        final int x;
        final int y;
        final int width;
        final int height;
        final String text;

        private Annotation(Tool tool, ColorChoice color, int strokeSize, int fontSize, int x, int y, int width, int height, String text) {
            this.tool = tool;
            this.color = color;
            this.strokeSize = strokeSize;
            this.fontSize = fontSize;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.text = text;
        }
    }

    private static final class ScreenshotEditor extends JComponent {
        private BufferedImage image;
        private Tool tool = Tool.RECTANGLE;
        private ColorChoice color = ColorChoice.RED;
        private int strokeSize = 4;
        private int fontSize = 30;

        private boolean drawing;
        private Point startPoint;
        private Point currentPoint;
        private Annotation preview;
        private final List<Annotation> annotations = new ArrayList<>();
        private double scale = 1.0;

        private final Component dialogParent;

        private ScreenshotEditor(Component dialogParent) {
            this.dialogParent = dialogParent;
            setOpaque(true);
            setBackground(new Color(0x22, 0x22, 0x22));
            setBorder(new EmptyBorder(12, 12, 12, 12));

            MouseAdapter mouseAdapter = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (image == null || e.getButton() != MouseEvent.BUTTON1) {
                        return;
                    }
                    requestFocusInWindow();
                    Point imgPoint = toImagePoint(e.getPoint());
                    if (tool == Tool.TEXT) {
                        String text = promptText();
                        if (text != null && !text.trim().isEmpty()) {
                            annotations.add(new Annotation(Tool.TEXT, color, strokeSize, fontSize, imgPoint.x, imgPoint.y, 0, 0, text.trim()));
                            repaint();
                        }
                        return;
                    }
                    drawing = true;
                    startPoint = imgPoint;
                    currentPoint = imgPoint;
                    preview = buildBoxAnnotation(startPoint, currentPoint);
                    repaint();
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (!drawing || image == null || startPoint == null) {
                        return;
                    }
                    currentPoint = toImagePoint(e.getPoint());
                    preview = buildBoxAnnotation(startPoint, currentPoint);
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (!drawing || image == null || startPoint == null) {
                        return;
                    }
                    currentPoint = toImagePoint(e.getPoint());
                    Annotation box = buildBoxAnnotation(startPoint, currentPoint);
                    if (box.width > 2 && box.height > 2) {
                        annotations.add(box);
                    }
                    drawing = false;
                    startPoint = null;
                    currentPoint = null;
                    preview = null;
                    repaint();
                }
            };

            addMouseListener(mouseAdapter);
            addMouseMotionListener(mouseAdapter);
        }

        void setImage(BufferedImage image) {
            this.image = image;
            annotations.clear();
            preview = null;
            drawing = false;
            startPoint = null;
            currentPoint = null;
            scale = 1.0;
            revalidate();
            repaint();
        }

        void setTool(Tool tool) {
            this.tool = tool;
        }

        void setColor(ColorChoice color) {
            this.color = color;
        }

        void setStrokeSize(int strokeSize) {
            this.strokeSize = strokeSize;
        }

        void setFontSize(int fontSize) {
            this.fontSize = fontSize;
        }

        boolean hasAnnotations() {
            return !annotations.isEmpty();
        }

        void undo() {
            if (!annotations.isEmpty()) {
                annotations.remove(annotations.size() - 1);
                repaint();
            }
        }

        void clearAnnotations() {
            if (!annotations.isEmpty()) {
                annotations.clear();
                repaint();
            }
        }

        void fitToViewport(Dimension viewport) {
            if (image == null || viewport == null) {
                return;
            }
            int maxWidth = Math.max(520, viewport.width - 24);
            int maxHeight = Math.max(420, viewport.height - 24);
            double next = Math.min(1.0, Math.min(maxWidth / (double) image.getWidth(), maxHeight / (double) image.getHeight()));
            if (Double.compare(next, scale) != 0) {
                scale = next;
                revalidate();
                repaint();
            }
        }

        BufferedImage renderComposite() {
            if (image == null) {
                return null;
            }
            BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = out.createGraphics();
            try {
                g2.drawImage(image, 0, 0, null);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                for (Annotation annotation : annotations) {
                    paintAnnotation(g2, annotation);
                }
            } finally {
                g2.dispose();
            }
            return out;
        }

        @Override
        public Dimension getPreferredSize() {
            if (image == null) {
                return new Dimension(720, 520);
            }
            int w = (int) Math.round(image.getWidth() * scale) + getInsets().left + getInsets().right;
            int h = (int) Math.round(image.getHeight() * scale) + getInsets().top + getInsets().bottom;
            return new Dimension(Math.max(720, w), Math.max(520, h));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (image == null) {
                    return;
                }
                int ox = getInsets().left;
                int oy = getInsets().top;
                int w = (int) Math.round(image.getWidth() * scale);
                int h = (int) Math.round(image.getHeight() * scale);
                g2.drawImage(image, ox, oy, w, h, null);

                g2.translate(ox, oy);
                g2.scale(scale, scale);
                for (Annotation annotation : annotations) {
                    paintAnnotation(g2, annotation);
                }
                if (preview != null) {
                    paintAnnotation(g2, preview);
                }
            } finally {
                g2.dispose();
            }
        }

        private void paintAnnotation(Graphics2D g2, Annotation annotation) {
            if (annotation.tool == Tool.RECTANGLE) {
                g2.setColor(annotation.color.stroke);
                g2.setStroke(new BasicStroke(annotation.strokeSize));
                g2.drawRect(annotation.x, annotation.y, annotation.width, annotation.height);
                return;
            }

            if (annotation.tool == Tool.HIGHLIGHT) {
                g2.setColor(annotation.color.highlight);
                g2.fillRect(annotation.x, annotation.y, annotation.width, annotation.height);
                return;
            }

            if (annotation.tool == Tool.TEXT) {
                paintText(g2, annotation);
            }
        }

        private void paintText(Graphics2D g2, Annotation annotation) {
            String[] lines = annotation.text.split("\\R");
            float size = Math.max(10, annotation.fontSize);
            g2.setFont(g2.getFont().deriveFont(java.awt.Font.BOLD, size));
            g2.setColor(new Color(255, 255, 255, 230));
            float y = annotation.y;
            float lineHeight = size * 1.25f;

            for (String line : lines) {
                g2.drawString(line, annotation.x + 1, (int) (y + size + 1));
                y += lineHeight;
            }

            g2.setColor(annotation.color.stroke);
            y = annotation.y;
            for (String line : lines) {
                g2.drawString(line, annotation.x, (int) (y + size));
                y += lineHeight;
            }
        }

        private Annotation buildBoxAnnotation(Point start, Point end) {
            int x = Math.min(start.x, end.x);
            int y = Math.min(start.y, end.y);
            int w = Math.abs(end.x - start.x);
            int h = Math.abs(end.y - start.y);
            return new Annotation(tool, color, strokeSize, fontSize, x, y, w, h, null);
        }

        private Point toImagePoint(Point point) {
            if (image == null) {
                return new Point(0, 0);
            }
            int ox = getInsets().left;
            int oy = getInsets().top;
            double px = (point.x - ox) / scale;
            double py = (point.y - oy) / scale;
            int x = clamp((int) Math.round(px), 0, image.getWidth());
            int y = clamp((int) Math.round(py), 0, image.getHeight());
            return new Point(x, y);
        }

        private int clamp(int value, int min, int max) {
            return Math.min(Math.max(value, min), max);
        }

        private String promptText() {
            JTextArea area = new JTextArea(6, 28);
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
            JScrollPane scroll = new JScrollPane(area);
            scroll.setPreferredSize(new Dimension(420, 180));

            int result = JOptionPane.showConfirmDialog(
                    dialogParent,
                    scroll,
                    "Add Text",
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE
            );

            if (result != JOptionPane.OK_OPTION) {
                return null;
            }

            return area.getText();
        }
    }

    private static final class ScreenshotEditDialog extends JDialog {
        private BufferedImage result;

        private final ScreenshotEditor editor;
        private final JButton undoButton = new JButton("Undo");
        private final JButton clearMarksButton = new JButton("Clear Marks");

        private ScreenshotEditDialog(Window owner, BufferedImage image) {
            super(owner);
            setTitle("Edit Screenshot");
            setModal(true);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);

            editor = new ScreenshotEditor(this);
            editor.setImage(image);

            JScrollPane scrollPane = new JScrollPane(editor);
            scrollPane.setBorder(BorderFactory.createTitledBorder("Editor"));

            JComponent toolbar = buildAnnotationToolbar();

            JButton apply = new JButton("Apply");
            JButton cancel = new JButton("Cancel");
            apply.addActionListener(e -> {
                result = editor.renderComposite();
                dispose();
            });
            cancel.addActionListener(e -> {
                result = null;
                dispose();
            });

            JPanel bottom = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 0));
            bottom.setBorder(JBUI.Borders.empty(8, 0, 0, 0));
            bottom.add(cancel);
            bottom.add(apply);

            JPanel root = new JPanel(new BorderLayout());
            root.setBorder(JBUI.Borders.empty(10));
            root.add(toolbar, BorderLayout.NORTH);
            root.add(scrollPane, BorderLayout.CENTER);
            root.add(bottom, BorderLayout.SOUTH);
            setContentPane(root);

            setSize(980, 760);
            setLocationRelativeTo(owner);

            scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    editor.fitToViewport(scrollPane.getViewport().getExtentSize());
                    updateButtons();
                }
            });

            undoButton.addActionListener(e -> {
                editor.undo();
                updateButtons();
            });
            clearMarksButton.addActionListener(e -> {
                editor.clearAnnotations();
                updateButtons();
            });

            updateButtons();
            editor.fitToViewport(scrollPane.getViewport().getExtentSize());
        }

        BufferedImage getResult() {
            return result;
        }

        private void updateButtons() {
            boolean has = editor.hasAnnotations();
            undoButton.setEnabled(has);
            clearMarksButton.setEnabled(has);
        }

        private JComponent buildAnnotationToolbar() {
            JToolBar toolBar = new JToolBar();
            toolBar.setFloatable(false);
            toolBar.setRollover(true);
            toolBar.setBorder(JBUI.Borders.empty(0, 0, 8, 0));

            JToggleButton rectTool = new JToggleButton("Rect");
            rectTool.setToolTipText("Draw a rectangle");
            JToggleButton highlightTool = new JToggleButton("Highlight");
            highlightTool.setToolTipText("Draw a highlight box");
            JToggleButton textTool = new JToggleButton("Text");
            textTool.setToolTipText("Place a text label");

            ButtonGroup toolGroup = new ButtonGroup();
            toolGroup.add(rectTool);
            toolGroup.add(highlightTool);
            toolGroup.add(textTool);
            rectTool.setSelected(true);
            editor.setTool(Tool.RECTANGLE);

            rectTool.addActionListener(e -> editor.setTool(Tool.RECTANGLE));
            highlightTool.addActionListener(e -> editor.setTool(Tool.HIGHLIGHT));
            textTool.addActionListener(e -> editor.setTool(Tool.TEXT));

            JToggleButton red = new JToggleButton("Red");
            red.setToolTipText("Red color");
            JToggleButton green = new JToggleButton("Green");
            green.setToolTipText("Green color");
            ButtonGroup colorGroup = new ButtonGroup();
            colorGroup.add(red);
            colorGroup.add(green);
            red.setSelected(true);
            editor.setColor(ColorChoice.RED);
            red.addActionListener(e -> editor.setColor(ColorChoice.RED));
            green.addActionListener(e -> editor.setColor(ColorChoice.GREEN));

            JSpinner strokeSpinner = new JSpinner(new SpinnerNumberModel(4, 1, 40, 1));
            strokeSpinner.setToolTipText("Stroke size");
            strokeSpinner.addChangeListener(e -> editor.setStrokeSize((Integer) strokeSpinner.getValue()));

            JSpinner fontSpinner = new JSpinner(new SpinnerNumberModel(30, 10, 160, 2));
            fontSpinner.setToolTipText("Font size");
            fontSpinner.addChangeListener(e -> editor.setFontSize((Integer) fontSpinner.getValue()));

            toolBar.add(new JLabel("Tool"));
            toolBar.add(rectTool);
            toolBar.add(highlightTool);
            toolBar.add(textTool);
            toolBar.addSeparator(JBUI.size(10, 0));
            toolBar.add(new JLabel("Color"));
            toolBar.add(red);
            toolBar.add(green);
            toolBar.addSeparator(JBUI.size(10, 0));
            toolBar.add(new JLabel("Stroke"));
            toolBar.add(strokeSpinner);
            toolBar.addSeparator(JBUI.size(10, 0));
            toolBar.add(new JLabel("Font"));
            toolBar.add(fontSpinner);
            toolBar.addSeparator(JBUI.size(10, 0));
            toolBar.add(undoButton);
            toolBar.add(clearMarksButton);

            JScrollPane scrollPane = new JScrollPane(toolBar);
            scrollPane.setBorder(null);
            scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
            scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
            scrollPane.getHorizontalScrollBar().setUnitIncrement(JBUI.scale(16));
            return scrollPane;
        }
    }

    private static final class AreaSelectionDialog extends JDialog {
        private Rectangle selectedRectangle;

        private AreaSelectionDialog(Window owner, BufferedImage screen, Rectangle screenBounds) {
            super(owner);
            setModal(true);
            setUndecorated(true);
            setAlwaysOnTop(true);
            setBounds(screenBounds);
            setContentPane(new SelectionPane(screen));
            getRootPane().registerKeyboardAction(
                    event -> dispose(),
                    javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                    javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW
            );
        }

        private static Rectangle choose(Window owner, BufferedImage screen, Rectangle screenBounds) {
            AreaSelectionDialog dialog = new AreaSelectionDialog(owner, screen, screenBounds);
            dialog.setVisible(true);
            return dialog.selectedRectangle;
        }

        private final class SelectionPane extends JComponent {
            private final BufferedImage screen;
            private Point start;
            private Point end;

            private SelectionPane(BufferedImage screen) {
                this.screen = screen;
                setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));

                MouseAdapter mouseAdapter = new MouseAdapter() {
                    @Override
                    public void mousePressed(MouseEvent e) {
                        start = e.getPoint();
                        end = start;
                        repaint();
                    }

                    @Override
                    public void mouseDragged(MouseEvent e) {
                        end = e.getPoint();
                        repaint();
                    }

                    @Override
                    public void mouseReleased(MouseEvent e) {
                        end = e.getPoint();
                        Rectangle rectangle = normalizedSelection();

                        if (rectangle.width > 3 && rectangle.height > 3) {
                            selectedRectangle = rectangle;
                        }

                        dispose();
                    }
                };

                addMouseListener(mouseAdapter);
                addMouseMotionListener(mouseAdapter);
                putEscapeAction(this);
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(screen.getWidth(), screen.getHeight());
            }

            @Override
            public void paint(Graphics g) {
                Graphics2D graphics = (Graphics2D) g.create();
                graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                graphics.drawImage(screen, 0, 0, null);
                graphics.setComposite(AlphaComposite.SrcOver.derive(0.45f));
                graphics.setColor(Color.BLACK);
                graphics.fillRect(0, 0, getWidth(), getHeight());
                graphics.setComposite(AlphaComposite.SrcOver);

                Rectangle selection = normalizedSelection();
                if (selection != null) {
                    graphics.drawImage(
                            screen,
                            selection.x,
                            selection.y,
                            selection.x + selection.width,
                            selection.y + selection.height,
                            selection.x,
                            selection.y,
                            selection.x + selection.width,
                            selection.y + selection.height,
                            null
                    );
                    graphics.setColor(new Color(47, 125, 89));
                    graphics.setStroke(new BasicStroke(2f));
                    graphics.draw(selection);
                    graphics.setColor(Color.WHITE);
                    graphics.setStroke(new BasicStroke(1f));
                    graphics.drawRect(selection.x + 2, selection.y + 2, Math.max(1, selection.width - 4), Math.max(1, selection.height - 4));
                }

                graphics.dispose();
            }

            private Rectangle normalizedSelection() {
                if (start == null || end == null) {
                    return null;
                }

                int x1 = clamp(Math.min(start.x, end.x), 0, getWidth());
                int y1 = clamp(Math.min(start.y, end.y), 0, getHeight());
                int x2 = clamp(Math.max(start.x, end.x), 0, getWidth());
                int y2 = clamp(Math.max(start.y, end.y), 0, getHeight());
                return new Rectangle(x1, y1, Math.max(0, x2 - x1), Math.max(0, y2 - y1));
            }

            private int clamp(int value, int min, int max) {
                return Math.min(Math.max(value, min), max);
            }
        }

        private void putEscapeAction(Component component) {
            component.addKeyListener(new java.awt.event.KeyAdapter() {
                @Override
                public void keyPressed(java.awt.event.KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                        dispose();
                    }
                }
            });
        }
    }
}

