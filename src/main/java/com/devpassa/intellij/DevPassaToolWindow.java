package com.devpassa.intellij;

import com.devpassa.intellij.ui.JsonToolPanel;
import com.devpassa.intellij.ui.JwtToolPanel;
import com.devpassa.intellij.ui.ScreenshotToolPanel;
import com.devpassa.intellij.ui.TimestampToolPanel;
import com.intellij.openapi.project.Project;
import com.intellij.util.ui.JBUI;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;

public final class DevPassaToolWindow extends JPanel {
    public DevPassaToolWindow(Project project) {
        super(new BorderLayout());
        setBorder(JBUI.Borders.empty(6));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Screenshot", new ScreenshotToolPanel(project));
        tabs.addTab("JSON", new JsonToolPanel(project));
        tabs.addTab("JWT", new JwtToolPanel(project));
        tabs.addTab("Timestamp", new TimestampToolPanel(project));

        add(tabs, BorderLayout.CENTER);
    }
}
