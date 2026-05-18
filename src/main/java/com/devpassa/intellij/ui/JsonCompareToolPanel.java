package com.devpassa.intellij.ui;

import com.devpassa.intellij.tool.JsonDiffTools;
import com.devpassa.intellij.tool.JsonTools;
import com.google.gson.JsonElement;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBTextArea;
import com.intellij.util.ui.JBUI;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.List;

public final class JsonCompareToolPanel extends JPanel {
    private final Project project;
    private final JBTextArea leftInput = ToolPanelSupport.textArea(10);
    private final JBTextArea rightInput = ToolPanelSupport.textArea(10);
    private final JLabel status = new JLabel("");
    private final JBCheckBox ignoreArrayOrder = new JBCheckBox("Ignore array order");
    private final DefaultTableModel tableModel = ToolPanelSupport.tableModel("Path", "Left", "Right");
    private final JTable table = ToolPanelSupport.table(tableModel);

    public JsonCompareToolPanel(Project project) {
        super(new BorderLayout());
        this.project = project;
        setBorder(JBUI.Borders.empty(10));

        JButton compareButton = ToolPanelSupport.button("Compare");
        JButton copyButton = ToolPanelSupport.button("Copy Diff");
        JButton clearButton = ToolPanelSupport.button("Clear");

        compareButton.addActionListener(e -> compare());
        copyButton.addActionListener(e -> ToolPanelSupport.copyText(renderDiffText(), status));
        clearButton.addActionListener(e -> clear());

        JPanel controls = new JPanel(new BorderLayout());
        JPanel buttons = ToolPanelSupport.buttonRow(compareButton, copyButton, clearButton);
        controls.add(buttons, BorderLayout.CENTER);

        JPanel options = new JPanel(new BorderLayout());
        options.add(ignoreArrayOrder, BorderLayout.WEST);
        options.add(status, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout());
        top.add(controls, BorderLayout.NORTH);
        top.add(options, BorderLayout.SOUTH);

        JSplitPane inputs = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                ToolPanelSupport.section("Left JSON", ToolPanelSupport.scroll(leftInput)),
                ToolPanelSupport.section("Right JSON", ToolPanelSupport.scroll(rightInput))
        );
        inputs.setResizeWeight(0.5);
        inputs.setBorder(JBUI.Borders.empty());

        JPanel result = ToolPanelSupport.section("Differences", ToolPanelSupport.scroll(table));

        JSplitPane outer = new JSplitPane(JSplitPane.VERTICAL_SPLIT, inputs, result);
        outer.setResizeWeight(0.6);
        outer.setBorder(JBUI.Borders.empty());

        add(top, BorderLayout.NORTH);
        add(outer, BorderLayout.CENTER);
    }

    private void compare() {
        tableModel.setRowCount(0);
        String leftText = leftInput.getText();
        String rightText = rightInput.getText();

        if (leftText == null || leftText.isBlank() || rightText == null || rightText.isBlank()) {
            ToolPanelSupport.setStatus(status, "Paste JSON in both sides.", false);
            return;
        }

        try {
            JsonElement left = JsonTools.parse(leftText);
            JsonElement right = JsonTools.parse(rightText);
            List<JsonDiffTools.Difference> diffs = JsonDiffTools.diff(left, right, ignoreArrayOrder.isSelected());

            for (JsonDiffTools.Difference diff : diffs) {
                tableModel.addRow(new Object[]{diff.path(), diff.left(), diff.right()});
            }

            ToolPanelSupport.setStatus(status, diffs.isEmpty() ? "No differences." : "Found " + diffs.size() + " differences.", diffs.size() > 0);
        } catch (RuntimeException e) {
            ToolPanelSupport.setStatus(status, e.getMessage(), true);
        }
    }

    private String renderDiffText() {
        int rows = tableModel.getRowCount();
        if (rows == 0) {
            return "";
        }

        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < rows; i++) {
            builder.append(tableModel.getValueAt(i, 0)).append(": ")
                    .append(tableModel.getValueAt(i, 1)).append(" -> ")
                    .append(tableModel.getValueAt(i, 2)).append('\n');
        }
        return builder.toString().trim();
    }

    private void clear() {
        leftInput.setText("");
        rightInput.setText("");
        tableModel.setRowCount(0);
        ToolPanelSupport.setStatus(status, "", false);
    }
}
