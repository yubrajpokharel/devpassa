package com.devpassa.intellij.ui;

import com.devpassa.intellij.tool.JwtTools;
import com.google.gson.JsonElement;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBTextArea;
import com.intellij.util.ui.JBUI;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;

public final class JwtToolPanel extends JPanel {
    private final Project project;

    public JwtToolPanel(Project project) {
        super(new BorderLayout());
        this.project = project;
        setBorder(JBUI.Borders.empty(10));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Decode", createDecodePanel());
        tabs.addTab("Encode", createEncodePanel());
        add(tabs, BorderLayout.CENTER);
    }

    private JPanel createDecodePanel() {
        DecodeState state = new DecodeState();
        state.tokenInput = ToolPanelSupport.textArea(4);
        state.headerOutput = ToolPanelSupport.textArea(8);
        state.payloadOutput = ToolPanelSupport.textArea(8);
        state.signatureOutput = ToolPanelSupport.textArea(3);
        state.headerOutput.setEditable(false);
        state.payloadOutput.setEditable(false);
        state.signatureOutput.setEditable(false);
        state.status = new JLabel("");
        state.summaryModel = ToolPanelSupport.tableModel("Claim", "Value");
        state.claimsModel = ToolPanelSupport.tableModel("Key", "Value");

        JButton decodeButton = ToolPanelSupport.button("Decode");
        JButton loadButton = ToolPanelSupport.button("Load Selection");
        JButton copyButton = ToolPanelSupport.button("Copy Decoded");
        JButton clearButton = ToolPanelSupport.button("Clear");

        decodeButton.addActionListener(event -> decodeJwt(state));
        loadButton.addActionListener(event -> loadDecodeInput(state));
        copyButton.addActionListener(event -> ToolPanelSupport.copyText(
                state.decoded == null ? "" : state.decoded.asPrettyJson(),
                state.status
        ));
        clearButton.addActionListener(event -> clearDecode(state));

        JTable summaryTable = ToolPanelSupport.table(state.summaryModel);
        JTable claimsTable = ToolPanelSupport.table(state.claimsModel);

        JTabbedPane outputTabs = new JTabbedPane();
        outputTabs.addTab("Summary", ToolPanelSupport.scroll(summaryTable));
        outputTabs.addTab("Header", ToolPanelSupport.scroll(state.headerOutput));
        outputTabs.addTab("Payload", ToolPanelSupport.scroll(state.payloadOutput));
        outputTabs.addTab("Claims", ToolPanelSupport.scroll(claimsTable));
        outputTabs.addTab("Signature", ToolPanelSupport.scroll(state.signatureOutput));

        JSplitPane splitPane = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                ToolPanelSupport.section("Token", ToolPanelSupport.scroll(state.tokenInput)),
                outputTabs
        );
        splitPane.setResizeWeight(0.32);

        JPanel top = new JPanel(new BorderLayout());
        top.add(ToolPanelSupport.buttonRow(decodeButton, loadButton, copyButton, clearButton), BorderLayout.CENTER);
        top.add(state.status, BorderLayout.SOUTH);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(top, BorderLayout.NORTH);
        panel.add(splitPane, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createEncodePanel() {
        EncodeState state = new EncodeState();
        state.headerInput = ToolPanelSupport.textArea(5);
        state.payloadInput = ToolPanelSupport.textArea(8);
        state.tokenOutput = ToolPanelSupport.textArea(5);
        state.tokenOutput.setEditable(false);
        state.algorithmCombo = new JComboBox<>(new String[]{"none", "HS256", "HS384", "HS512"});
        state.secretField = new JPasswordField();
        state.status = new JLabel("");

        long now = Instant.now().getEpochSecond();
        state.headerInput.setText("{\n  \"alg\": \"HS256\",\n  \"typ\": \"JWT\"\n}");
        state.payloadInput.setText("{\n  \"sub\": \"1234567890\",\n  \"name\": \"Jane Developer\",\n  \"iat\": " + now + ",\n  \"exp\": " + (now + 3600) + "\n}");
        state.algorithmCombo.setSelectedItem("HS256");
        updateSecretState(state);

        JButton encodeButton = ToolPanelSupport.button("Encode");
        JButton copyButton = ToolPanelSupport.button("Copy Token");
        JButton loadPayloadButton = ToolPanelSupport.button("Payload From Selection");
        JButton clearButton = ToolPanelSupport.button("Clear");

        encodeButton.addActionListener(event -> encodeJwt(state));
        copyButton.addActionListener(event -> ToolPanelSupport.copyText(state.tokenOutput.getText(), state.status));
        loadPayloadButton.addActionListener(event -> loadPayloadFromEditor(state));
        clearButton.addActionListener(event -> {
            state.tokenOutput.setText("");
            ToolPanelSupport.setStatus(state.status, "", false);
        });
        state.algorithmCombo.addActionListener(event -> updateSecretState(state));

        JPanel settings = new JPanel(new GridBagLayout());
        settings.setBorder(JBUI.Borders.emptyBottom(8));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 6, 8);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.gridy = 0;

        gbc.gridx = 0;
        settings.add(new JLabel("Algorithm"), gbc);
        gbc.gridx = 1;
        settings.add(state.algorithmCombo, gbc);
        gbc.gridx = 2;
        settings.add(new JLabel("Secret"), gbc);
        gbc.gridx = 3;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        settings.add(state.secretField, gbc);

        JPanel top = new JPanel(new BorderLayout());
        top.add(settings, BorderLayout.NORTH);
        top.add(ToolPanelSupport.buttonRow(encodeButton, loadPayloadButton, copyButton, clearButton), BorderLayout.CENTER);
        top.add(state.status, BorderLayout.SOUTH);

        JSplitPane inputSplit = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                ToolPanelSupport.section("Header", ToolPanelSupport.scroll(state.headerInput)),
                ToolPanelSupport.section("Payload", ToolPanelSupport.scroll(state.payloadInput))
        );
        inputSplit.setResizeWeight(0.45);

        JSplitPane outerSplit = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                inputSplit,
                ToolPanelSupport.section("Token", ToolPanelSupport.scroll(state.tokenOutput))
        );
        outerSplit.setResizeWeight(0.68);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(top, BorderLayout.NORTH);
        panel.add(outerSplit, BorderLayout.CENTER);
        return panel;
    }

    private void decodeJwt(DecodeState state) {
        String token = state.tokenInput.getText().trim();

        if (token.isEmpty()) {
            ToolPanelSupport.setStatus(state.status, "Paste a JWT token.", false);
            return;
        }

        try {
            JwtTools.DecodedJwt decoded = JwtTools.decode(token);
            state.decoded = decoded;
            state.headerOutput.setText(JwtTools.pretty(decoded.header()));
            state.payloadOutput.setText(JwtTools.pretty(decoded.payload()));
            state.signatureOutput.setText(decoded.signature().isEmpty() ? "(empty)" : decoded.signature());
            state.headerOutput.setCaretPosition(0);
            state.payloadOutput.setCaretPosition(0);
            renderSummary(state, decoded);
            renderClaims(state, decoded);
            ToolPanelSupport.setStatus(state.status, "Token decoded.", false);
        } catch (RuntimeException e) {
            state.decoded = null;
            clearTables(state);
            state.headerOutput.setText("");
            state.payloadOutput.setText("");
            state.signatureOutput.setText("");
            ToolPanelSupport.setStatus(state.status, e.getMessage(), true);
        }
    }

    private void renderSummary(DecodeState state, JwtTools.DecodedJwt decoded) {
        clearTable(state.summaryModel);
        Map<String, String> rows = Map.of(
                "Algorithm", JwtTools.getString(decoded.header(), "alg"),
                "Type", JwtTools.getString(decoded.header(), "typ"),
                "Subject", JwtTools.getString(decoded.payload(), "sub"),
                "Issuer", JwtTools.getString(decoded.payload(), "iss"),
                "Audience", JwtTools.getString(decoded.payload(), "aud")
        );

        for (Map.Entry<String, String> row : rows.entrySet()) {
            state.summaryModel.addRow(new Object[]{row.getKey(), blank(row.getValue())});
        }

        state.summaryModel.addRow(new Object[]{"Issued At", numericDate(decoded.payload(), "iat", false)});
        state.summaryModel.addRow(new Object[]{"Not Before", numericDate(decoded.payload(), "nbf", false)});
        state.summaryModel.addRow(new Object[]{"Expires", numericDate(decoded.payload(), "exp", true)});
    }

    private void renderClaims(DecodeState state, JwtTools.DecodedJwt decoded) {
        clearTable(state.claimsModel);

        for (Map.Entry<String, JsonElement> entry : decoded.payload().entrySet()) {
            JsonElement value = entry.getValue();
            String text = value == null || value.isJsonNull()
                    ? "null"
                    : value.isJsonPrimitive()
                    ? value.getAsString()
                    : JwtTools.pretty(value);

            state.claimsModel.addRow(new Object[]{entry.getKey(), text});
        }
    }

    private String numericDate(com.google.gson.JsonObject object, String key, boolean includeState) {
        Long value = JwtTools.getLong(object, key);

        if (value == null) {
            return "-";
        }

        Instant instant = Instant.ofEpochSecond(value);
        String text = DateTimeFormatter.RFC_1123_DATE_TIME.format(instant.atZone(ZoneId.systemDefault()));

        if (!includeState) {
            return text;
        }

        return text + (Instant.now().isAfter(instant) ? " (expired)" : " (valid)");
    }

    private void encodeJwt(EncodeState state) {
        try {
            String algorithm = (String) state.algorithmCombo.getSelectedItem();
            JwtTools.EncodedJwt encoded = JwtTools.encode(
                    state.headerInput.getText(),
                    state.payloadInput.getText(),
                    algorithm,
                    state.secretField.getPassword()
            );
            state.tokenOutput.setText(encoded.token());
            state.tokenOutput.setCaretPosition(0);
            ToolPanelSupport.setStatus(state.status, "Token encoded.", false);
        } catch (RuntimeException e) {
            state.tokenOutput.setText("");
            ToolPanelSupport.setStatus(state.status, e.getMessage(), true);
        }
    }

    private void loadDecodeInput(DecodeState state) {
        String editorText = ToolPanelSupport.loadSelectedEditorText(project, state.status);

        if (editorText != null) {
            state.tokenInput.setText(editorText.trim());
            state.tokenInput.setCaretPosition(0);
            ToolPanelSupport.setStatus(state.status, "Loaded editor text.", false);
        }
    }

    private void loadPayloadFromEditor(EncodeState state) {
        String editorText = ToolPanelSupport.loadSelectedEditorText(project, state.status);

        if (editorText != null) {
            state.payloadInput.setText(editorText.trim());
            state.payloadInput.setCaretPosition(0);
            ToolPanelSupport.setStatus(state.status, "Loaded payload text.", false);
        }
    }

    private void clearDecode(DecodeState state) {
        state.tokenInput.setText("");
        state.headerOutput.setText("");
        state.payloadOutput.setText("");
        state.signatureOutput.setText("");
        state.decoded = null;
        clearTables(state);
        ToolPanelSupport.setStatus(state.status, "", false);
    }

    private void clearTables(DecodeState state) {
        clearTable(state.summaryModel);
        clearTable(state.claimsModel);
    }

    private void clearTable(DefaultTableModel model) {
        model.setRowCount(0);
    }

    private void updateSecretState(EncodeState state) {
        boolean requiresSecret = !"none".equals(state.algorithmCombo.getSelectedItem());
        state.secretField.setEnabled(requiresSecret);
        state.secretField.setToolTipText(requiresSecret ? "HMAC signing secret" : "Not used for alg=none");
    }

    private String blank(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private static final class DecodeState {
        private JBTextArea tokenInput;
        private JBTextArea headerOutput;
        private JBTextArea payloadOutput;
        private JBTextArea signatureOutput;
        private JLabel status;
        private DefaultTableModel summaryModel;
        private DefaultTableModel claimsModel;
        private JwtTools.DecodedJwt decoded;
    }

    private static final class EncodeState {
        private JBTextArea headerInput;
        private JBTextArea payloadInput;
        private JBTextArea tokenOutput;
        private JComboBox<String> algorithmCombo;
        private JPasswordField secretField;
        private JLabel status;
    }
}
