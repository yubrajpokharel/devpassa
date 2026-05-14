package com.devpassa.intellij.ui;

import com.devpassa.intellij.tool.TimestampTools;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBTextArea;
import com.intellij.util.ui.JBUI;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class TimestampToolPanel extends JPanel {
    private final Project project;
    private final JBTextArea inputArea = ToolPanelSupport.textArea(3);
    private final JTextField manualField = new JTextField(19);
    private final JComboBox<String> timezoneCombo = new JComboBox<>();
    private final JLabel status = new JLabel("");
    private final DefaultTableModel tableModel = ToolPanelSupport.tableModel("Format", "Value");
    private TimestampTools.Result currentResult;

    public TimestampToolPanel(Project project) {
        super(new BorderLayout());
        this.project = project;
        setBorder(JBUI.Borders.empty(10));

        populateTimezones();

        JButton convertButton = ToolPanelSupport.button("Convert");
        JButton nowButton = ToolPanelSupport.button("Now");
        JButton manualButton = ToolPanelSupport.button("Convert Manual");
        JButton loadButton = ToolPanelSupport.button("Load Selection");
        JButton copyButton = ToolPanelSupport.button("Copy");
        JButton clearButton = ToolPanelSupport.button("Clear");

        convertButton.addActionListener(event -> convertInput());
        nowButton.addActionListener(event -> useNow());
        manualButton.addActionListener(event -> convertManual());
        loadButton.addActionListener(event -> loadFromEditor());
        copyButton.addActionListener(event -> ToolPanelSupport.copyText(
                currentResult == null ? "" : currentResult.asText(),
                status
        ));
        clearButton.addActionListener(event -> clear());
        timezoneCombo.addActionListener(event -> {
            if (currentResult != null) {
                render(TimestampTools.convert(String.valueOf(currentResult.instant().toEpochMilli()), selectedZone()));
            }
        });

        JPanel timezoneRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        timezoneRow.setBorder(JBUI.Borders.emptyBottom(8));
        timezoneRow.add(new JLabel("Timezone"));
        timezoneRow.add(timezoneCombo);
        timezoneRow.add(new JLabel("Manual"));
        timezoneRow.add(manualField);
        timezoneRow.add(manualButton);

        JPanel top = new JPanel(new BorderLayout());
        top.add(ToolPanelSupport.buttonRow(convertButton, nowButton, loadButton, copyButton, clearButton), BorderLayout.NORTH);
        top.add(timezoneRow, BorderLayout.CENTER);
        top.add(status, BorderLayout.SOUTH);

        JTable table = ToolPanelSupport.table(tableModel);

        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.add(ToolPanelSupport.section("Input", ToolPanelSupport.scroll(inputArea)), BorderLayout.NORTH);
        center.add(ToolPanelSupport.section("Output", ToolPanelSupport.scroll(table)), BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);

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

        useNow();
    }

    private void convertInput() {
        try {
            render(TimestampTools.convert(inputArea.getText(), selectedZone()));
            ToolPanelSupport.setStatus(status, "Timestamp converted.", false);
        } catch (RuntimeException e) {
            currentResult = null;
            clearOutput();
            ToolPanelSupport.setStatus(status, e.getMessage(), true);
        }
    }

    private void convertManual() {
        try {
            Instant instant = TimestampTools.fromManualLocalDateTime(manualField.getText(), selectedZone());
            inputArea.setText(String.valueOf(instant.toEpochMilli()));
            render(TimestampTools.convert(inputArea.getText(), selectedZone()));
            ToolPanelSupport.setStatus(status, "Manual time converted.", false);
        } catch (RuntimeException e) {
            currentResult = null;
            clearOutput();
            ToolPanelSupport.setStatus(status, e.getMessage(), true);
        }
    }

    private void useNow() {
        inputArea.setText(String.valueOf(Instant.now().toEpochMilli()));
        convertInput();
    }

    private void loadFromEditor() {
        String editorText = ToolPanelSupport.loadSelectedEditorText(project, status);

        if (editorText != null) {
            inputArea.setText(editorText.trim());
            inputArea.setCaretPosition(0);
            convertInput();
        }
    }

    private void render(TimestampTools.Result result) {
        currentResult = result;
        clearOutput();
        for (TimestampTools.Row row : result.rows()) {
            tableModel.addRow(new Object[]{row.label(), row.value()});
        }
        manualField.setText(TimestampTools.manualText(result.instant(), selectedZone()));
    }

    private void clear() {
        inputArea.setText("");
        manualField.setText("");
        currentResult = null;
        clearOutput();
        updateMeta();
    }

    private void clearOutput() {
        tableModel.setRowCount(0);
    }

    private void updateMeta() {
        int length = inputArea.getText().length();
        ToolPanelSupport.setStatus(status, length + " " + (length == 1 ? "char" : "chars"), false);
    }

    private ZoneId selectedZone() {
        Object item = timezoneCombo.getSelectedItem();
        return ZoneId.of(item == null ? ZoneId.systemDefault().toString() : item.toString());
    }

    private void populateTimezones() {
        String local = ZoneId.systemDefault().toString();
        Set<String> zones = new LinkedHashSet<>();
        zones.add(local);
        zones.add("UTC");

        List<String> sorted = new ArrayList<>(ZoneId.getAvailableZoneIds());
        sorted.sort(Comparator.naturalOrder());
        zones.addAll(sorted);

        for (String zone : zones) {
            timezoneCombo.addItem(zone);
        }
        timezoneCombo.setSelectedItem(local);
        timezoneCombo.setPrototypeDisplayValue("America/Argentina/Buenos_Aires");
    }
}
