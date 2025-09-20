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
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URI;
import java.time.Duration;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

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

        // API Configuration - Updated for Beeceptor endpoint
        private static final String API_ENDPOINT = "https://testggpo.free.beeceptor.com";
        private static final String MODEL = "mistral";
        private static final int TIMEOUT_SECONDS = 30;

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
                            callAPI(input);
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
            callAPI(input);
        }

        private void callAPI(String input) {
            // Run API call in background thread to avoid blocking UI
            new Thread(() -> {
                try {
                    updateStatus("Connecting to API...");
                    
                    // Create HTTP client
                    HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(TIMEOUT_SECONDS))
                        .build();
                    
                    // Prepare request body according to your API specification
                    JsonObject requestBody = new JsonObject();
                    requestBody.addProperty("model", MODEL);
                    requestBody.addProperty("prompt", input);
                    requestBody.addProperty("stream", false);
                    
                    // Create HTTP request
                    HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(API_ENDPOINT))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(new Gson().toJson(requestBody)))
                        .timeout(Duration.ofSeconds(60))
                        .build();
                    
                    // Send request
                    HttpResponse<String> response = client.send(request, 
                        HttpResponse.BodyHandlers.ofString());
                    
                    // Process response
                    if (response.statusCode() == 200) {
                        String responseBody = response.body();
                        
                        // Update UI on EDT
                        SwingUtilities.invokeLater(() -> {
                            outputArea.setText(responseBody);
                            updateStatus("Ready");
                            isProcessing = false;
                        });
                    } else {
                        // Handle error
                        SwingUtilities.invokeLater(() -> {
                            outputArea.setText("Error: API returned status " + response.statusCode() + "\nResponse: " + response.body());
                            updateStatus("Error");
                            isProcessing = false;
                        });
                    }
                    
                } catch (Exception e) {
                    // Handle exceptions
                    SwingUtilities.invokeLater(() -> {
                        outputArea.setText("Error: " + e.getMessage());
                        updateStatus("Error");
                        isProcessing = false;
                    });
                }
            }).start();
        }

        private void updateStatus(String status) {
            statusLabel.setText(status);
        }
    }
}
