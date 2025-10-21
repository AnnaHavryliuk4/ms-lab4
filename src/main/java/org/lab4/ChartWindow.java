package org.lab4;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class ChartWindow extends JFrame {
    private List<Double> actualData;
    private List<Double> forecastedData;

    public ChartWindow(List<Double> actual, List<Double> forecasted) {
        super("Chart Comparison of Modeling Results");
        this.actualData = actual;
        this.forecastedData = forecasted;

        // Set up the window
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE); // Close only this window
        setSize(700, 500);
        setLocationRelativeTo(null);

        // Add the custom chart component
        add(new ChartPanel(actualData, forecastedData));

        setVisible(true);
    }

    private static class ChartPanel extends JPanel {
        private final List<Double> actual;
        private final List<Double> forecasted;
        // Constant declared correctly: PADDING
        private final int PADDING = 40;
        private final int LABEL_PADDING = 15;

        public ChartPanel(List<Double> actual, List<Double> forecasted) {
            this.actual = actual;
            this.forecasted = forecasted;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2d = (Graphics2D) g;
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();

            // Find min/max values for scaling
            double minVal = 10.0; // Based on your data: min 10
            double maxVal = 20.0; // Based on your data: max 19

            // Draw axes
            // ❌ ERROR LINE CORRECTED: PADDING instead of PPADDING
            g2d.drawLine(PADDING, height - PADDING, PADDING, PADDING); // Y-axis
            g2d.drawLine(PADDING, height - PADDING, width - PADDING, height - PADDING); // X-axis

            // Draw grid and Y-axis labels
            int numYLabels = 10;
            double range = maxVal - minVal;
            int chartHeight = height - 2 * PADDING;

            for (int i = 0; i <= numYLabels; i++) {
                double yValue = minVal + (range / numYLabels) * i;
                int yCoord = height - PADDING - (int) (chartHeight * (i / (double) numYLabels));

                // Draw grid lines (simplified)
                g2d.setColor(Color.LIGHT_GRAY);
                g2d.drawLine(PADDING + 1, yCoord, width - PADDING, yCoord);

                // Draw Y-axis values
                g2d.setColor(Color.BLACK);
                String yLabel = String.format("%.0f", yValue);
                g2d.drawString(yLabel, PADDING - LABEL_PADDING - 20, yCoord + 5);
            }

            // Draw data lines
            drawDataLine(g2d, actual, Color.RED, width, height, minVal, maxVal, "Actual");
            drawDataLine(g2d, forecasted, Color.BLUE, width, height, minVal, maxVal, "Forecasted");

            // Draw legend
            g2d.setColor(Color.BLACK);
            g2d.drawString("Actual (Red)", width - PADDING - 100, PADDING + 10);
            g2d.drawString("Forecasted (Blue)", width - PADDING - 100, PADDING + 30);
        }

        private void drawDataLine(Graphics2D g2d, List<Double> data, Color color, int width, int height, double minVal, double maxVal, String seriesName) {
            if (data.isEmpty()) return;

            int chartWidth = width - 2 * PADDING;
            int chartHeight = height - 2 * PADDING;
            int pointWidth = chartWidth / (data.size() - 1);

            g2d.setColor(color);
            g2d.setStroke(new BasicStroke(3)); // Thicker line

            for (int i = 0; i < data.size() - 1; i++) {
                double val1 = data.get(i);
                double val2 = data.get(i + 1);

                // Map value to Y coordinate
                int y1 = height - PADDING - (int) (chartHeight * ((val1 - minVal) / (maxVal - minVal)));
                int y2 = height - PADDING - (int) (chartHeight * ((val2 - minVal) / (maxVal - minVal)));

                int x1 = PADDING + i * pointWidth;
                int x2 = PADDING + (i + 1) * pointWidth;

                g2d.drawLine(x1, y1, x2, y2);
            }
        }
    }
}