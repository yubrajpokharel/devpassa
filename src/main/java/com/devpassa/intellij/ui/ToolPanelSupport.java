package com.devpassa.intellij.ui;

import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.SelectionModel;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.util.NlsContexts;
import com.intellij.ui.JBColor;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTextArea;
import com.intellij.util.ui.JBUI;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.datatransfer.StringSelection;

public final class ToolPanelSupport {
    private ToolPanelSupport() {
    }

    public static JBTextArea textArea(int rows) {
        JBTextArea area = new JBTextArea(rows, 40);
        area.setLineWrap(true);
        area.setWrapStyleWord(false);
        area.setBorder(JBUI.Borders.empty(8));
        return area;
    }

    public static JBScrollPane scroll(Component component) {
        JBScrollPane scrollPane = new JBScrollPane(component);
        scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        return scrollPane;
    }

    public static JPanel section(String title, Component component) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(JBColor.border()),
                title
        ));
        panel.add(component, BorderLayout.CENTER);
        return panel;
    }

    public static JPanel buttonRow(Component... components) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setBorder(JBUI.Borders.empty(0, 0, 8, 0));
        for (Component component : components) {
            row.add(component);
        }
        return row;
    }

    public static JButton button(String text) {
        return new JButton(text);
    }

    public static void setStatus(JLabel label, String message, boolean error) {
        label.setText(message == null ? "" : message);
        label.setForeground(error ? JBColor.RED : JBColor.GRAY);
    }

    public static void copyText(String text, JLabel status) {
        if (text == null || text.isBlank()) {
            setStatus(status, "Nothing to copy yet.", false);
            return;
        }

        com.intellij.openapi.ide.CopyPasteManager.getInstance().setContents(new StringSelection(text));
        setStatus(status, "Copied.", false);
    }

    public static String loadSelectedEditorText(Project project, JLabel status) {
        Editor editor = FileEditorManager.getInstance(project).getSelectedTextEditor();

        if (editor == null) {
            setStatus(status, "No active editor.", true);
            return null;
        }

        SelectionModel selection = editor.getSelectionModel();
        String text = selection.hasSelection()
                ? selection.getSelectedText()
                : editor.getDocument().getText();

        if (text == null || text.isEmpty()) {
            setStatus(status, "Editor text is empty.", false);
            return null;
        }

        return text;
    }

    public static void replaceSelectedEditorText(Project project, String replacement, JLabel status) {
        Editor editor = FileEditorManager.getInstance(project).getSelectedTextEditor();

        if (editor == null) {
            setStatus(status, "No active editor.", true);
            return;
        }

        if (replacement == null) {
            setStatus(status, "Nothing to replace with.", false);
            return;
        }

        SelectionModel selection = editor.getSelectionModel();
        WriteCommandAction.runWriteCommandAction(project, "Replace with Dev Passa output", null, () -> {
            if (selection.hasSelection()) {
                editor.getDocument().replaceString(selection.getSelectionStart(), selection.getSelectionEnd(), replacement);
            } else {
                editor.getDocument().setText(replacement);
            }
        });
        setStatus(status, "Editor updated.", false);
    }

    public static DefaultTableModel tableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    public static JTable table(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setFillsViewportHeight(true);
        table.setShowGrid(false);
        table.setRowHeight(JBUI.scale(24));
        return table;
    }

    public static void showError(Project project, @NlsContexts.DialogMessage String message) {
        Messages.showErrorDialog(project, message, "Dev Passa");
    }

    public static JPanel paddedPanel(Component center) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(JBUI.Borders.empty(10));
        panel.add(center, BorderLayout.CENTER);
        return panel;
    }

    public static JTextArea readonlyArea(int rows) {
        JBTextArea area = textArea(rows);
        area.setEditable(false);
        return area;
    }
}
