package com.devpassa.intellij.ui;

import com.devpassa.intellij.tool.JsonTools;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBTextArea;
import com.intellij.util.ui.JBUI;
import com.google.gson.JsonElement;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTree;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TreeSelectionEvent;
import javax.swing.event.TreeSelectionListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;

public final class JsonToolPanel extends JPanel {
    private final Project project;
    private final JBTextArea inputArea = ToolPanelSupport.textArea(10);
    private final JBTextArea outputArea = ToolPanelSupport.textArea(10);
    private final JLabel status = new JLabel("0 chars");
    private String outputText = "";
    private JsonElement parsedRoot;

    private final JTabbedPane outputTabs = new JTabbedPane();
    private final JTree tree = new JTree(new DefaultMutableTreeNode("No JSON yet."));

    public JsonToolPanel(Project project) {
        super(new BorderLayout());
        this.project = project;
        setBorder(JBUI.Borders.empty(10));

        outputArea.setEditable(false);

        JButton formatButton = ToolPanelSupport.button("Format");
        JButton minifyButton = ToolPanelSupport.button("Minify");
        JButton escapeButton = ToolPanelSupport.button("Escape");
        JButton unescapeButton = ToolPanelSupport.button("Unescape");
        JButton treeButton = ToolPanelSupport.button("Tree View");
        JButton loadButton = ToolPanelSupport.button("Load Selection");
        JButton replaceButton = ToolPanelSupport.button("Replace Selection");
        JButton copyButton = ToolPanelSupport.button("Copy");
        JButton clearButton = ToolPanelSupport.button("Clear");

        formatButton.addActionListener(event -> runJsonOperation("Formatted JSON.", JsonMode.PARSED_TEXT, () -> JsonTools.format(inputArea.getText())));
        minifyButton.addActionListener(event -> runJsonOperation("Minified JSON.", JsonMode.PARSED_TEXT, () -> JsonTools.minify(inputArea.getText())));
        escapeButton.addActionListener(event -> runJsonOperation("Escaped JSON string.", () -> JsonTools.escape(inputArea.getText())));
        unescapeButton.addActionListener(event -> runJsonOperation("Unescaped text.", JsonMode.TRY_PARSE_OUTPUT, () -> JsonTools.unescape(inputArea.getText())));
        treeButton.addActionListener(event -> showTreeView());
        loadButton.addActionListener(event -> loadFromEditor());
        replaceButton.addActionListener(event -> ToolPanelSupport.replaceSelectedEditorText(project, outputText, status));
        copyButton.addActionListener(event -> ToolPanelSupport.copyText(outputText, status));
        clearButton.addActionListener(event -> clear());

        JPanel buttonRow = ToolPanelSupport.buttonRow(
                formatButton,
                minifyButton,
                escapeButton,
                unescapeButton,
                treeButton,
                loadButton,
                replaceButton,
                copyButton,
                clearButton
        );

        outputTabs.addTab("Text", ToolPanelSupport.scroll(outputArea));
        outputTabs.addTab("Tree", buildTreePanel());

        JSplitPane splitPane = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                ToolPanelSupport.section("Input", ToolPanelSupport.scroll(inputArea)),
                ToolPanelSupport.section("Output", outputTabs)
        );
        splitPane.setResizeWeight(0.5);
        splitPane.setBorder(JBUI.Borders.empty());

        JPanel top = new JPanel(new BorderLayout());
        top.add(buttonRow, BorderLayout.CENTER);
        top.add(status, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(splitPane, BorderLayout.CENTER);

        inputArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateMeta();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateMeta();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateMeta();
            }
        });
    }

    private void runJsonOperation(String successMessage, Operation operation) {
        runJsonOperation(successMessage, JsonMode.TEXT_ONLY, operation);
    }

    private void runJsonOperation(String successMessage, JsonMode mode, Operation operation) {
        String input = inputArea.getText();

        if (input == null || input.isBlank()) {
            ToolPanelSupport.setStatus(status, "Paste JSON or text to begin.", false);
            return;
        }

        try {
            outputText = operation.run();
            outputArea.setText(outputText);
            outputArea.setCaretPosition(0);

            if (mode == JsonMode.PARSED_TEXT) {
                setParsedJson(JsonTools.parse(input));
            } else if (mode == JsonMode.TRY_PARSE_OUTPUT) {
                try {
                    setParsedJson(JsonTools.parse(outputText));
                } catch (RuntimeException ignored) {
                    setParsedJson(null);
                }
            }

            ToolPanelSupport.setStatus(status, successMessage, false);
        } catch (RuntimeException e) {
            outputText = "";
            outputArea.setText("");
            setParsedJson(null);
            ToolPanelSupport.setStatus(status, e.getMessage(), true);
        }
    }

    private JPanel buildTreePanel() {
        tree.setRootVisible(true);
        tree.setShowsRootHandles(true);
        tree.addTreeSelectionListener(new TreeSelectionListener() {
            @Override
            public void valueChanged(TreeSelectionEvent e) {
                TreePath path = e.getPath();
                if (path == null) {
                    return;
                }
                Object last = path.getLastPathComponent();
                if (!(last instanceof DefaultMutableTreeNode node)) {
                    return;
                }
                Object userObject = node.getUserObject();
                if (!(userObject instanceof JsonViewSupport.NodeData data)) {
                    return;
                }
            }
        });

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(new JScrollPane(tree), BorderLayout.CENTER);
        return panel;
    }

    private void showTreeView() {
        ensureParsedJsonFromInput();
        outputTabs.setSelectedIndex(1);
    }

    private void ensureParsedJsonFromInput() {
        String input = inputArea.getText();
        if (input == null || input.isBlank()) {
            ToolPanelSupport.setStatus(status, "Paste JSON to begin.", false);
            return;
        }

        try {
            setParsedJson(JsonTools.parse(input));
            ToolPanelSupport.setStatus(status, "Rendered JSON view.", false);
        } catch (RuntimeException e) {
            setParsedJson(null);
            ToolPanelSupport.setStatus(status, e.getMessage(), true);
        }
    }

    private void setParsedJson(JsonElement root) {
        parsedRoot = root;
        refreshTree();
    }

    private void refreshTree() {
        if (parsedRoot == null) {
            tree.setModel(new DefaultTreeModel(new DefaultMutableTreeNode("No JSON yet.")));
            return;
        }

        DefaultMutableTreeNode rootNode = JsonViewSupport.buildTree(parsedRoot);
        tree.setModel(new DefaultTreeModel(rootNode));
        tree.expandRow(0);
    }

    private void loadFromEditor() {
        String editorText = ToolPanelSupport.loadSelectedEditorText(project, status);

        if (editorText != null) {
            inputArea.setText(editorText);
            inputArea.setCaretPosition(0);
            ToolPanelSupport.setStatus(status, "Loaded editor text.", false);
        }
    }

    private void clear() {
        inputArea.setText("");
        outputArea.setText("");
        outputText = "";
        setParsedJson(null);
        updateMeta();
        inputArea.requestFocusInWindow();
    }

    private void updateMeta() {
        int length = inputArea.getText().length();
        ToolPanelSupport.setStatus(status, length + " " + (length == 1 ? "char" : "chars"), false);
    }

    @FunctionalInterface
    private interface Operation {
        String run();
    }

    private enum JsonMode {
        TEXT_ONLY,
        PARSED_TEXT,
        TRY_PARSE_OUTPUT
    }
}
