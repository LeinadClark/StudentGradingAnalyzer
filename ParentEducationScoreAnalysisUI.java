import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.List;

public class ParentEducationScoreAnalysisUI extends JFrame {

    private JTextArea summaryTextArea;
    private BarChartPanel chartPanel;
    private String csvFilePath;
    // Map to store average scores per Parent_Education_Level
    private Map<String, Double> avgScores = new LinkedHashMap<>();

    public ParentEducationScoreAnalysisUI() {
        super("Student Grading Analysis");
        initUI();
    }

    /**
     * Initialize the UI with a coffee-themed color palette.
     */
    private void initUI() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 700);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(new Color(39, 26, 19)); // Dark coffee background

        // Control Panel at the top
        JPanel controlPanel = new JPanel();
        controlPanel.setBackground(new Color(92, 64, 51)); // Medium coffee color
        JButton selectFileButton = createStyledButton("Select CSV File");
        JButton processDataButton = createStyledButton("Process Data");
        JButton exportDataButton = createStyledButton("Export Data");
        JButton toggleScaleButton = createStyledButton("Toggle Scale Mode");

        controlPanel.add(selectFileButton);
        controlPanel.add(processDataButton);
        controlPanel.add(exportDataButton);
        controlPanel.add(toggleScaleButton);
        add(controlPanel, BorderLayout.NORTH);

        // Summary Text Area at the bottom
        summaryTextArea = new JTextArea(8, 80);
        summaryTextArea.setEditable(false);
        summaryTextArea.setBackground(new Color(242, 235, 220)); // Light coffee
        summaryTextArea.setForeground(new Color(50, 25, 0)); // Dark brown text
        summaryTextArea.setBorder(new TitledBorder("Summary"));
        JScrollPane scrollPane = new JScrollPane(summaryTextArea);
        add(scrollPane, BorderLayout.SOUTH);

        // Chart Panel (custom drawing with animation and smooth zoom)
        chartPanel = new BarChartPanel(avgScores);
        chartPanel.setPreferredSize(new Dimension(800, 400));
        add(chartPanel, BorderLayout.CENTER);

        // Button Actions
        selectFileButton.addActionListener(e -> {
            csvFilePath = selectCSVFile();
            if (csvFilePath != null) {
                summaryTextArea.append("Selected file: " + csvFilePath + "\n");
            }
        });

        processDataButton.addActionListener(e -> {
            if (csvFilePath == null) {
                JOptionPane.showMessageDialog(this, "Please select a CSV file first.", "File Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            if (!processCSVFile(csvFilePath)) {
                JOptionPane.showMessageDialog(this, "Error: The selected file is not a valid CSV or missing required columns.", "File Format Error", JOptionPane.ERROR_MESSAGE);
            } else {
                updateSummary();
                // Refresh chart with new data and restart bar animation
                chartPanel.setData(avgScores);
                chartPanel.repaint();
            }
        });

        exportDataButton.addActionListener(e -> {
            // Let user choose export type: CSV, JPG, or PNG.
            if (avgScores.isEmpty()) {
                JOptionPane.showMessageDialog(this, "No processed data to export. Please process the file first.", "Export Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            String[] options = {"CSV", "JPG", "PNG"};
            int choice = JOptionPane.showOptionDialog(this, "Select export format:", "Export Options", 
                    JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
            if (choice == 0) {
                // Export CSV
                String outputFile = "ProcessedData.csv";
                exportProcessedData(outputFile, avgScores);
                JOptionPane.showMessageDialog(this, "Data exported to " + outputFile, "Export Successful", JOptionPane.INFORMATION_MESSAGE);
            } else if (choice == 1 || choice == 2) {
                // Export chart as image
                String ext = (choice == 1) ? "jpg" : "png";
                JFileChooser fileChooser = new JFileChooser();
                fileChooser.setDialogTitle("Save chart as " + ext.toUpperCase());
                fileChooser.setSelectedFile(new File("ChartExport." + ext));
                int userSelection = fileChooser.showSaveDialog(this);
                if (userSelection == JFileChooser.APPROVE_OPTION) {
                    File file = fileChooser.getSelectedFile();
                    // Ensure file extension is present
                    if (!file.getName().toLowerCase().endsWith("." + ext)) {
                        file = new File(file.getAbsolutePath() + "." + ext);
                    }
                    try {
                        BufferedImage image = new BufferedImage(chartPanel.getWidth(), chartPanel.getHeight(), BufferedImage.TYPE_INT_RGB);
                        Graphics2D g2 = image.createGraphics();
                        chartPanel.paint(g2);
                        g2.dispose();
                        ImageIO.write(image, ext, file);
                        JOptionPane.showMessageDialog(this, "Chart exported to " + file.getAbsolutePath(), "Export Successful", JOptionPane.INFORMATION_MESSAGE);
                    } catch (IOException ex) {
                        JOptionPane.showMessageDialog(this, "Error exporting chart: " + ex.getMessage(), "Export Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        });

        toggleScaleButton.addActionListener(e -> {
            // Toggle scaling mode
            chartPanel.setZoomMode(!chartPanel.isZoomMode());
            if (chartPanel.isZoomMode()) {
                toggleScaleButton.setText("Zoom Mode");
            } else {
                toggleScaleButton.setText("Full Scale Mode");
            }
            // Start smooth zoom animation when toggling scale mode
            chartPanel.startZoomAnimation();
        });
    }

    /**
     * Create a styled JButton with a coffee theme.
     */
    private JButton createStyledButton(String text) {
        JButton button = new JButton(text);
        button.setBackground(new Color(121, 85, 72)); // Coffee brown
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setFont(new Font("Arial", Font.BOLD, 12));
        button.setBorder(BorderFactory.createRaisedBevelBorder());
        return button;
    }

    /**
     * Open a file chooser to select the CSV file.
     */
    private String selectCSVFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select CSV File");
        int userSelection = fileChooser.showOpenDialog(this);
        if (userSelection == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            if (!file.getName().toLowerCase().endsWith(".csv")) {
                JOptionPane.showMessageDialog(this, "Please select a file with a .csv extension.", "Invalid File Type", JOptionPane.ERROR_MESSAGE);
                return null;
            }
            return file.getAbsolutePath();
        }
        return null;
    }

    /**
     * Processes the CSV file and calculates the average Total_Score per Parent_Education_Level.
     */
    private boolean processCSVFile(String csvFile) {
        Map<String, List<Double>> scoresMap = new LinkedHashMap<>();
        avgScores.clear();
        summaryTextArea.append("Processing file...\n");

        try (BufferedReader br = new BufferedReader(new FileReader(csvFile))) {
            String line;
            String header = br.readLine();
            if (header == null) {
                summaryTextArea.append("CSV file is empty.\n");
                return false;
            }
            String[] headers = header.split(",");
            int parentEduIndex = -1, totalScoreIndex = -1;
            for (int i = 0; i < headers.length; i++) {
                if (headers[i].trim().equalsIgnoreCase("Parent_Education_Level")) {
                    parentEduIndex = i;
                }
                if (headers[i].trim().equalsIgnoreCase("Total_Score")) {
                    totalScoreIndex = i;
                }
            }
            if (parentEduIndex == -1 || totalScoreIndex == -1) {
                summaryTextArea.append("Required columns not found in CSV file.\n");
                return false;
            }

            while ((line = br.readLine()) != null) {
                String[] tokens = line.split(",");
                if (tokens.length <= Math.max(parentEduIndex, totalScoreIndex)) continue;
                String parentEdu = tokens[parentEduIndex].trim();
                String totalScoreStr = tokens[totalScoreIndex].trim();
                if (parentEdu.isEmpty() || totalScoreStr.isEmpty()) continue;
                try {
                    double score = Double.parseDouble(totalScoreStr);
                    scoresMap.putIfAbsent(parentEdu, new ArrayList<>());
                    scoresMap.get(parentEdu).add(score);
                } catch (NumberFormatException ignored) { }
            }
        } catch (IOException e) {
            summaryTextArea.append("Error reading CSV file: " + e.getMessage() + "\n");
            return false;
        }

        for (Map.Entry<String, List<Double>> entry : scoresMap.entrySet()) {
            double avg = entry.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0);
            avgScores.put(entry.getKey(), avg);
        }
        summaryTextArea.append("Processing complete.\n");
        return true;
    }

    /**
     * Exports the processed data (averages) into a CSV file.
     */
    private void exportProcessedData(String outputCsv, Map<String, Double> avgScores) {
        try (PrintWriter pw = new PrintWriter(outputCsv)) {
            pw.println("Parent_Education_Level,Average_Total_Score");
            for (Map.Entry<String, Double> entry : avgScores.entrySet()) {
                pw.println(entry.getKey() + "," + entry.getValue());
            }
            summaryTextArea.append("Processed data exported successfully to " + outputCsv + "\n");
        } catch (IOException e) {
            summaryTextArea.append("Error writing CSV file: " + e.getMessage() + "\n");
        }
    }

    /**
     * Updates the text summary area with the calculated average scores.
     */
    private void updateSummary() {
        summaryTextArea.append("Summary of Average Total Scores:\n");
        for (Map.Entry<String, Double> entry : avgScores.entrySet()) {
            summaryTextArea.append("Level: " + entry.getKey() + ", Average Score: " + String.format("%.2f", entry.getValue()) + "\n");
        }
    }

    /**
     * Custom JPanel that draws a bar chart representing the average scores.
     * Supports two scaling modes (zoom and full scale) with smooth zoom transition.
     * Bars are drawn using a range of brown hues.
     * In full scale mode, Y-axis labels are rounded to whole numbers (by 10's).
     */
    private static class BarChartPanel extends JPanel {
        private Map<String, Double> data;
        private int padding = 50;
        private int labelPadding = 50;
        private Color axisColor = new Color(50, 25, 0);
        private int numberYDivisions = 10;
        // For bar growth animation
        private double animationProgress = 0.0;
        private javax.swing.Timer barTimer;
        // For zoom animation: current and target scale bounds
        private double currentLowerBound, currentUpperBound;
        private double targetLowerBound, targetUpperBound;
        private javax.swing.Timer zoomTimer;
        // Mode flag: true = Zoom mode; false = Full scale mode.
        private boolean zoomMode = true;

        public BarChartPanel(Map<String, Double> data) {
            this.data = data;
            setBackground(new Color(242, 235, 220)); // Light coffee background for chart area
        }

        public void setData(Map<String, Double> data) {
            this.data = data;
            if (data != null && !data.isEmpty()) {
                if (zoomMode) {
                    double minScore = Collections.min(data.values());
                    double maxScore = Collections.max(data.values());
                    double margin = 0.2;
                    currentLowerBound = minScore - margin;
                    currentUpperBound = maxScore + margin;
                } else {
                    double maxScore = Collections.max(data.values());
                    currentLowerBound = 0;
                    // Round up to next multiple of 10
                    currentUpperBound = Math.ceil((maxScore * 1.1) / 10.0) * 10.0;
                }
            }
            restartBarAnimation();
        }

        public boolean isZoomMode() {
            return zoomMode;
        }

        public void setZoomMode(boolean zoomMode) {
            this.zoomMode = zoomMode;
            repaint();
        }

        /**
         * Restarts the bar growth animation.
         */
        private void restartBarAnimation() {
            animationProgress = 0.0;
            if (barTimer != null && barTimer.isRunning()) {
                barTimer.stop();
            }
            barTimer = new javax.swing.Timer(20, e -> {
                animationProgress += 0.02;
                if (animationProgress >= 1.0) {
                    animationProgress = 1.0;
                    barTimer.stop();
                }
                repaint();
            });
            barTimer.start();
        }

        /**
         * Starts a smooth zoom animation that interpolates the scale bounds.
         */
        public void startZoomAnimation() {
            if (data == null || data.isEmpty()) return;
            if (zoomMode) {
                double minScore = Collections.min(data.values());
                double maxScore = Collections.max(data.values());
                double margin = 0.2;
                targetLowerBound = minScore - margin;
                targetUpperBound = maxScore + margin;
            } else {
                double maxScore = Collections.max(data.values());
                targetLowerBound = 0;
                targetUpperBound = Math.ceil((maxScore * 1.1) / 10.0) * 10.0;
            }
            final int animationDuration = 1000; // milliseconds
            final int delay = 20;
            final int steps = animationDuration / delay;
            final double startLower = currentLowerBound;
            final double startUpper = currentUpperBound;
            final int[] stepCount = {0};
            if (zoomTimer != null && zoomTimer.isRunning()) {
                zoomTimer.stop();
            }
            zoomTimer = new javax.swing.Timer(delay, null);
            zoomTimer.addActionListener(e -> {
                stepCount[0]++;
                double t = (double) stepCount[0] / steps;
                if (t > 1.0) t = 1.0;
                currentLowerBound = startLower + t * (targetLowerBound - startLower);
                currentUpperBound = startUpper + t * (targetUpperBound - startUpper);
                repaint();
                if (t >= 1.0) {
                    zoomTimer.stop();
                }
            });
            zoomTimer.start();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (data == null || data.isEmpty()) {
                g.drawString("No data to display. Please process a CSV file.", getWidth() / 2 - 100, getHeight() / 2);
                return;
            }
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            int height = getHeight();

            // Draw axes
            g2.setColor(axisColor);
            g2.drawLine(padding + labelPadding, height - padding, padding + labelPadding, padding);
            g2.drawLine(padding + labelPadding, height - padding, width - padding, height - padding);

            double range = currentUpperBound - currentLowerBound;

            // Draw Y-axis grid lines and labels using current scale bounds.
            for (int i = 0; i <= numberYDivisions; i++) {
                int x0 = padding + labelPadding;
                int x1 = width - padding;
                int y = height - padding - i * (height - 2 * padding) / numberYDivisions;
                g2.setColor(new Color(200, 190, 170));
                g2.drawLine(x0, y, x1, y);
                g2.setColor(axisColor);
                double labelValue = currentLowerBound + (range * i) / numberYDivisions;
                String yLabel;
                if (zoomMode) {
                    yLabel = String.format("%.2f", labelValue);
                } else {
                    yLabel = String.format("%d", Math.round(labelValue));
                }
                int labelWidth = g2.getFontMetrics().stringWidth(yLabel);
                g2.drawString(yLabel, x0 - labelWidth - 5, y + 5);
            }

            // Calculate bar width and gap.
            int numBars = data.size();
            int gap = 10;
            int availableWidth = width - 2 * padding - labelPadding - (numBars + 1) * gap;
            int barWidth = availableWidth / numBars;

            // Draw each bar with a brown hue.
            int index = 0;
            for (Map.Entry<String, Double> entry : data.entrySet()) {
                double value = entry.getValue();
                int fullBarHeight = (int) (((value - currentLowerBound) / range) * (height - 2 * padding));
                int animatedBarHeight = (int) (fullBarHeight * animationProgress);
                int x = padding + labelPadding + gap + index * (barWidth + gap);
                int y = height - padding - animatedBarHeight;
                // Compute a brown hue using HSB (hue ~0.1, saturation 0.7) with brightness varying by bar index.
                float brightness = 0.6f + (index / (float) numBars) * 0.3f;
                Color barColor = Color.getHSBColor(0.1f, 0.7f, brightness);
                g2.setColor(barColor);
                g2.fillRect(x, y, barWidth - 10, animatedBarHeight);
                g2.setColor(axisColor);
                g2.drawRect(x, y, barWidth - 10, animatedBarHeight);
                // Draw category label centered below the bar.
                String label = entry.getKey();
                int labelWidth = g2.getFontMetrics().stringWidth(label);
                g2.drawString(label, x + (barWidth - 10 - labelWidth) / 2, height - padding + 15);
                index++;
            }

            // Draw chart title.
            String title = "Average Total Score by Parent Education Level";
            g2.setFont(new Font("SansSerif", Font.BOLD, 16));
            int titleWidth = g2.getFontMetrics().stringWidth(title);
            g2.drawString(title, (width - titleWidth) / 2, padding / 2);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ParentEducationScoreAnalysisUI ui = new ParentEducationScoreAnalysisUI();
            ui.setVisible(true);
        });
    }
}
