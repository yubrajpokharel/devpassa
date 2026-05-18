package com.devpassa.intellij.ui;

import com.cronutils.model.CronType;
import com.devpassa.intellij.tool.CronTools;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBTextArea;
import com.intellij.util.ui.JBUI;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class CronToolPanel extends JPanel {
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z");

    @SuppressWarnings("unused")
    private final Project project;

    private final JTextField expressionField = new JTextField(28);
    private final JComboBox<CronTypeChoice> typeCombo = new JComboBox<>(CronTypeChoice.values());
    private final JComboBox<String> timezoneCombo = new JComboBox<>();
    private final JTextField baseTimeField = new JTextField(19);
    private final JSpinner countSpinner = new JSpinner(new SpinnerNumberModel(10, 1, 200, 1));

    private final JComboBox<BuilderPreset> presetCombo = new JComboBox<>(BuilderPreset.values());
    private final JSpinner everyNSpinner = new JSpinner(new SpinnerNumberModel(5, 1, 59, 1));
    private final JSpinner hourSpinner = new JSpinner(new SpinnerNumberModel(9, 0, 23, 1));
    private final JSpinner minuteSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 59, 1));
    private final JSpinner secondSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 59, 1));
    private final JSpinner dayOfMonthSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 31, 1));
    private final JCheckBox[] dowChecks = new JCheckBox[]{
            new JCheckBox("Mon"),
            new JCheckBox("Tue"),
            new JCheckBox("Wed"),
            new JCheckBox("Thu"),
            new JCheckBox("Fri"),
            new JCheckBox("Sat"),
            new JCheckBox("Sun")
    };

    private final JLabel status = new JLabel("");
    private final JLabel description = new JLabel("");

    private final DefaultTableModel tableModel = ToolPanelSupport.tableModel("#", "Next Run");
    private final JTable table = ToolPanelSupport.table(tableModel);

    public CronToolPanel(Project project) {
        super(new BorderLayout());
        this.project = project;
        setBorder(JBUI.Borders.empty(10));

        populateTimezones();
        typeCombo.setSelectedItem(CronTypeChoice.UNIX);
        expressionField.setText("*/5 * * * *");
        baseTimeField.setText(CronTools.formatBaseTime(ZonedDateTime.now(selectedZone())));

        JButton evalButton = ToolPanelSupport.button("Evaluate");
        JButton nowButton = ToolPanelSupport.button("Use Now");
        JButton clearButton = ToolPanelSupport.button("Clear");
        JButton copyButton = ToolPanelSupport.button("Copy");
        JButton applyBuilderButton = ToolPanelSupport.button("Apply Builder");

        evalButton.addActionListener(e -> evaluate());
        nowButton.addActionListener(e -> baseTimeField.setText(CronTools.formatBaseTime(ZonedDateTime.now(selectedZone()))));
        clearButton.addActionListener(e -> clear());
        copyButton.addActionListener(e -> ToolPanelSupport.copyText(renderText(), status));
        applyBuilderButton.addActionListener(e -> applyBuilderToExpression());
        presetCombo.addActionListener(e -> updateBuilderVisibility());
        typeCombo.addActionListener(e -> updateBuilderVisibility());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        controls.setBorder(JBUI.Borders.emptyBottom(8));
        controls.add(new JLabel("Type"));
        controls.add(typeCombo);
        controls.add(new JLabel("TZ"));
        controls.add(timezoneCombo);
        controls.add(new JLabel("Count"));
        controls.add(countSpinner);

        JPanel builder = buildBuilderPanel(applyBuilderButton);

        JPanel inputs = new JPanel(new BorderLayout(0, 8));
        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row1.add(new JLabel("Cron"));
        row1.add(expressionField);
        row1.add(evalButton);
        row1.add(copyButton);
        row1.add(clearButton);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row2.add(new JLabel("Base"));
        row2.add(baseTimeField);
        row2.add(nowButton);

        inputs.add(row1, BorderLayout.NORTH);
        inputs.add(builder, BorderLayout.CENTER);
        inputs.add(row2, BorderLayout.SOUTH);

        JPanel header = new JPanel(new BorderLayout());
        header.add(controls, BorderLayout.NORTH);
        header.add(inputs, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(description, BorderLayout.NORTH);
        bottom.add(status, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout());
        top.add(header, BorderLayout.NORTH);
        top.add(bottom, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(ToolPanelSupport.section("Next Runs", ToolPanelSupport.scroll(table)), BorderLayout.CENTER);

        dowChecks[0].setSelected(true);
        dowChecks[1].setSelected(true);
        dowChecks[2].setSelected(true);
        dowChecks[3].setSelected(true);
        dowChecks[4].setSelected(true);
        updateBuilderVisibility();
        applyBuilderToExpression();
        evaluate();
    }

    private JPanel buildBuilderPanel(JButton applyBuilderButton) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(JBUI.Borders.emptyBottom(6));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 6, 10);
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0;
        panel.add(new JLabel("Builder"), gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        panel.add(presetCombo, gbc);
        gbc.gridx = 2;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        panel.add(applyBuilderButton, gbc);

        gbc.gridy = 1;
        gbc.gridx = 0;
        panel.add(new JLabel("Every N"), gbc);
        gbc.gridx = 1;
        panel.add(everyNSpinner, gbc);

        gbc.gridy = 2;
        gbc.gridx = 0;
        panel.add(new JLabel("Time"), gbc);
        gbc.gridx = 1;
        JPanel timeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        timeRow.add(new JLabel("H"));
        timeRow.add(hourSpinner);
        timeRow.add(new JLabel("M"));
        timeRow.add(minuteSpinner);
        timeRow.add(new JLabel("S"));
        timeRow.add(secondSpinner);
        panel.add(timeRow, gbc);

        gbc.gridy = 3;
        gbc.gridx = 0;
        panel.add(new JLabel("Weekdays"), gbc);
        gbc.gridx = 1;
        JPanel dowRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        for (JCheckBox checkBox : dowChecks) {
            dowRow.add(checkBox);
        }
        panel.add(dowRow, gbc);

        gbc.gridy = 4;
        gbc.gridx = 0;
        panel.add(new JLabel("Day of Month"), gbc);
        gbc.gridx = 1;
        panel.add(dayOfMonthSpinner, gbc);

        return panel;
    }

    private void updateBuilderVisibility() {
        BuilderPreset preset = (BuilderPreset) presetCombo.getSelectedItem();
        if (preset == null) preset = BuilderPreset.EVERY_N_MINUTES;

        boolean quartz = ((CronTypeChoice) typeCombo.getSelectedItem()).type == com.cronutils.model.CronType.QUARTZ;
        secondSpinner.setEnabled(quartz && preset.usesTime());

        everyNSpinner.setEnabled(preset == BuilderPreset.EVERY_N_MINUTES);
        hourSpinner.setEnabled(preset.usesTime());
        minuteSpinner.setEnabled(preset.usesTime());
        dayOfMonthSpinner.setEnabled(preset == BuilderPreset.MONTHLY);

        boolean showDow = preset == BuilderPreset.WEEKLY;
        for (JCheckBox checkBox : dowChecks) {
            checkBox.setEnabled(showDow);
        }
    }

    private void applyBuilderToExpression() {
        CronTypeChoice typeChoice = (CronTypeChoice) typeCombo.getSelectedItem();
        BuilderPreset preset = (BuilderPreset) presetCombo.getSelectedItem();
        if (typeChoice == null) typeChoice = CronTypeChoice.UNIX;
        if (preset == null) preset = BuilderPreset.EVERY_N_MINUTES;

        int n = (Integer) everyNSpinner.getValue();
        int hh = (Integer) hourSpinner.getValue();
        int mm = (Integer) minuteSpinner.getValue();
        int ss = (Integer) secondSpinner.getValue();
        int dom = (Integer) dayOfMonthSpinner.getValue();

        String expr;
        boolean quartz = typeChoice.type == com.cronutils.model.CronType.QUARTZ;

        if (preset == BuilderPreset.EVERY_N_MINUTES) {
            expr = quartz ? (ss + " */" + n + " * * * ?") : ("*/" + n + " * * * *");
        } else if (preset == BuilderPreset.HOURLY) {
            expr = quartz ? (ss + " " + mm + " * * * ?") : (mm + " * * * *");
        } else if (preset == BuilderPreset.DAILY) {
            expr = quartz ? (ss + " " + mm + " " + hh + " * * ?") : (mm + " " + hh + " * * *");
        } else if (preset == BuilderPreset.WEEKLY) {
            String dow = selectedDow();
            if (dow.isBlank()) {
                ToolPanelSupport.setStatus(status, "Select at least one weekday.", true);
                return;
            }
            expr = quartz ? (ss + " " + mm + " " + hh + " ? * " + dow) : (mm + " " + hh + " * * " + dow);
        } else { // MONTHLY
            expr = quartz ? (ss + " " + mm + " " + hh + " " + dom + " * ?") : (mm + " " + hh + " " + dom + " * *");
        }

        expressionField.setText(expr);
        ToolPanelSupport.setStatus(status, "Builder applied.", false);
    }

    private String selectedDow() {
        String[] quartzNames = {"MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"};
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < dowChecks.length; i++) {
            if (dowChecks[i].isSelected()) {
                if (builder.length() > 0) builder.append(',');
                builder.append(quartzNames[i]);
            }
        }
        return builder.toString();
    }

    private void evaluate() {
        tableModel.setRowCount(0);
        description.setText("");

        try {
            com.cronutils.model.CronType type = ((CronTypeChoice) typeCombo.getSelectedItem()).type;
            String expr = expressionField.getText();
            int count = (Integer) countSpinner.getValue();
            CronTools.Result result = CronTools.evaluate(expr, type, selectedZone(), baseTimeField.getText(), count);

            if (!result.description().isBlank()) {
                description.setText("Description: " + result.description());
            }

            for (CronTools.NextRun run : result.nextRuns()) {
                tableModel.addRow(new Object[]{run.index(), DISPLAY.format(run.time())});
            }

            ToolPanelSupport.setStatus(status,
                    result.nextRuns().isEmpty() ? "No next execution found." : "Computed " + result.nextRuns().size() + " run(s).",
                    result.nextRuns().isEmpty());
        } catch (RuntimeException e) {
            ToolPanelSupport.setStatus(status, e.getMessage(), true);
        }
    }

    private String renderText() {
        int rows = tableModel.getRowCount();
        if (rows == 0) return "";
        StringBuilder builder = new StringBuilder();
        if (description.getText() != null && !description.getText().isBlank()) {
            builder.append(description.getText()).append('\n');
        }
        for (int i = 0; i < rows; i++) {
            builder.append(tableModel.getValueAt(i, 0)).append(": ").append(tableModel.getValueAt(i, 1)).append('\n');
        }
        return builder.toString().trim();
    }

    private void clear() {
        expressionField.setText("");
        baseTimeField.setText("");
        description.setText("");
        tableModel.setRowCount(0);
        ToolPanelSupport.setStatus(status, "", false);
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

    private enum CronTypeChoice {
        UNIX("UNIX (min hour dom mon dow)", com.cronutils.model.CronType.UNIX),
        QUARTZ("Quartz (sec min hour dom mon dow [year])", com.cronutils.model.CronType.QUARTZ);

        final String label;
        final com.cronutils.model.CronType type;

        CronTypeChoice(String label, com.cronutils.model.CronType type) {
            this.label = label;
            this.type = type;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum BuilderPreset {
        EVERY_N_MINUTES("Every N minutes"),
        HOURLY("Hourly"),
        DAILY("Daily"),
        WEEKLY("Weekly"),
        MONTHLY("Monthly");

        final String label;

        BuilderPreset(String label) {
            this.label = label;
        }

        boolean usesTime() {
            return this != EVERY_N_MINUTES;
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
