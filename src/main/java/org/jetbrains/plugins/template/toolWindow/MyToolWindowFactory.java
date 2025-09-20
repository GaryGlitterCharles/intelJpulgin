package org.jetbrains.plugins.template.toolWindow;

import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.components.JBPanel;
import com.intellij.ui.components.JBTextArea;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.content.ContentFactory;
import com.intellij.util.ui.JBUI;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.Timer;
import java.util.TimerTask;

public class MyToolWindowFactory implements ToolWindowFactory {
    private static final Logger LOG = Logger.getInstance(MyToolWindowFactory.class);

    @Override
    public void createToolWindowContent(Project project, ToolWindow toolWindow) {
        PPMCopilotToolWindow copilotWindow = new PPMCopilotToolWindow(project);
        var content = ContentFactory.getInstance().createContent(copilotWindow.getContent(), null, false);
        toolWindow.getContentManager().addContent(content);
    }

    @Override
    public boolean shouldBeAvailable(Project project) {
        return true;
    }

    public static class PPMCopilotToolWindow {
        private final Project project;
        private final JBTextArea inputArea;
        private final JBTextArea outputArea;
        private final JBLabel statusLabel;
        private Timer debounceTimer;
        private boolean isProcessing = false;

        public PPMCopilotToolWindow(Project project) {
            this.project = project;
            this.inputArea = new JBTextArea();
            this.outputArea = new JBTextArea();
            this.statusLabel = new JBLabel("Ready");
        }

        public JBPanel<?> getContent() {
            JBPanel<?> mainPanel = new JBPanel<>(new BorderLayout());
            mainPanel.setBorder(JBUI.Borders.empty(8));

            // Create input panel
            JBPanel<?> inputPanel = createInputPanel();
            mainPanel.add(inputPanel, BorderLayout.NORTH);

            // Create output panel
            JBPanel<?> outputPanel = createOutputPanel();
            mainPanel.add(outputPanel, BorderLayout.CENTER);

            // Create status panel
            JBPanel<?> statusPanel = createStatusPanel();
            mainPanel.add(statusPanel, BorderLayout.SOUTH);

            return mainPanel;
        }

        private JBPanel<?> createInputPanel() {
            JBPanel<?> panel = new JBPanel<>(new BorderLayout());
            
            JBLabel inputLabel = new JBLabel("Input:");
            inputLabel.setFont(inputLabel.getFont().deriveFont(Font.BOLD));
            panel.add(inputLabel, BorderLayout.NORTH);

            inputArea.setRows(3);
            inputArea.setLineWrap(true);
            inputArea.setWrapStyleWord(true);
            inputArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            
            // Add real-time typing capture
            inputArea.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    handleInputChange();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    handleInputChange();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    handleInputChange();
                }
            });

            // Add keyboard shortcuts
            inputArea.addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    if (e.isControlDown() && e.getKeyCode() == KeyEvent.VK_ENTER) {
                        processInput();
                    }
                }
            });

            JScrollPane inputScrollPane = new JScrollPane(inputArea);
            inputScrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
            panel.add(inputScrollPane, BorderLayout.CENTER);

            return panel;
        }

        private JBPanel<?> createOutputPanel() {
            JBPanel<?> panel = new JBPanel<>(new BorderLayout());
            
            JBLabel outputLabel = new JBLabel("Suggestions:");
            outputLabel.setFont(outputLabel.getFont().deriveFont(Font.BOLD));
            panel.add(outputLabel, BorderLayout.NORTH);

            outputArea.setRows(8);
            outputArea.setLineWrap(true);
            outputArea.setWrapStyleWord(true);
            outputArea.setEditable(false);
            outputArea.setBackground(UIManager.getColor("Panel.background"));
            outputArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            
            JScrollPane outputScrollPane = new JScrollPane(outputArea);
            outputScrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
            panel.add(outputScrollPane, BorderLayout.CENTER);

            return panel;
        }

        private JBPanel<?> createStatusPanel() {
            JBPanel<?> panel = new JBPanel<>(new BorderLayout());
            
            statusLabel.setFont(statusLabel.getFont().deriveFont(Font.ITALIC, 10f));
            statusLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
            panel.add(statusLabel, BorderLayout.WEST);

            // Add hint text
            JBLabel hintLabel = new JBLabel("Ctrl+Enter to process • Type to get suggestions");
            hintLabel.setFont(hintLabel.getFont().deriveFont(Font.ITALIC, 10f));
            hintLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
            panel.add(hintLabel, BorderLayout.EAST);

            return panel;
        }

        private void handleInputChange() {
            if (isProcessing) return;

            // Cancel previous timer
            if (debounceTimer != null) {
                debounceTimer.cancel();
            }

            // Set up debounced processing
            debounceTimer = new Timer();
            debounceTimer.schedule(new TimerTask() {
                @Override
                public void run() {
                    SwingUtilities.invokeLater(() -> {
                        String input = inputArea.getText().trim();
                        if (!input.isEmpty()) {
                            updateStatus("Processing...");
                            // TODO: Connect to API endpoint
                            simulateAPIResponse(input);
                        } else {
                            outputArea.setText("");
                            updateStatus("Ready");
                        }
                    });
                }
            }, 500); // 500ms delay
        }

        private void processInput() {
            String input = inputArea.getText().trim();
            if (input.isEmpty()) return;

            updateStatus("Processing...");
            // TODO: Connect to API endpoint
            simulateAPIResponse(input);
        }

        private void simulateAPIResponse(String input) {
            // Simulate API call delay
            Timer apiTimer = new Timer();
            apiTimer.schedule(new TimerTask() {
                @Override
                public void run() {
                    SwingUtilities.invokeLater(() -> {
                        // Simulate different responses based on input
                        String response = generateMockResponse(input);
                        outputArea.setText(response);
                        updateStatus("Ready");
                        isProcessing = false;
                    });
                }
            }, 1000);
        }

        private String generateMockResponse(String input) {
            // Mock responses for demonstration
            if (input.toLowerCase().contains("function") || input.toLowerCase().contains("def")) {
                return "// Suggested function implementation:\n" +
                       "function " + extractFunctionName(input) + "() {\n" +
                       "    // TODO: Implement function logic\n" +
                       "    return null;\n" +
                       "}";
            } else if (input.toLowerCase().contains("class")) {
                return "// Suggested class structure:\n" +
                       "public class " + extractClassName(input) + " {\n" +
                       "    // TODO: Add class members\n" +
                       "}";
            } else if (input.toLowerCase().contains("loop") || input.toLowerCase().contains("for")) {
                return "// Suggested loop:\n" +
                       "for (int i = 0; i < length; i++) {\n" +
                       "    // TODO: Add loop body\n" +
                       "}";
            } else {
                return "// Suggestion for: \"" + input + "\"\n" +
                       "// This is a mock response. Connect to your API endpoint to get real suggestions.";
            }
        }

        private String extractFunctionName(String input) {
            // Simple extraction logic
            if (input.contains("function")) {
                return "myFunction";
            }
            return "function";
        }

        private String extractClassName(String input) {
            // Simple extraction logic
            if (input.contains("class")) {
                return "MyClass";
            }
            return "ClassName";
        }

        private void updateStatus(String status) {
            statusLabel.setText(status);
        }
    }
}
