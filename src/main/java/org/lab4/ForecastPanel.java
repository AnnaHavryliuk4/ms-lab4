package org.lab4;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;
import java.util.stream.Collectors;

public class ForecastPanel extends JPanel {
    private JTable dataTable;
    private JTable resultsTable;
    private JTable coefficientsTable;
    private JTextArea modelLabel;

    private JSpinner spinLearn;
    private JSpinner spinForecast;
    private JSpinner spinStart;
    private JSpinner spinCoeff; // In the context of KGM, this maps to 'memory'

    private KolmogorovGaborModel model;
    private List<Double> currentForecastedData;

    // Initial data structure for table reset
    private static final Object[][] INITIAL_DATA = {
            {1, 10.0}, {2, 15.0}, {3, 13.0}, {4, 19.0},
            {5, 14.0}, {6, 18.0}, {7, 17.0}, {8, 11.0}
    };

    // Ridge regularization parameter (lambda)
    private static final double RIDGE_LAMBDA = 1e-6;

    public ForecastPanel() {
        setLayout(new BorderLayout(10, 10));

        JPanel buttonPanel = createButtonPanel();

        JPanel centerRightPanel = new JPanel(new BorderLayout(10, 0));
        centerRightPanel.add(createDataSettingsPanel(), BorderLayout.EAST);
        centerRightPanel.add(createDataInputTable(), BorderLayout.CENTER);

        JPanel resultsPanel = createResultsPanel();

        JPanel topPanel = new JPanel(new BorderLayout(10, 10));
        topPanel.add(buttonPanel, BorderLayout.WEST);
        topPanel.add(centerRightPanel, BorderLayout.CENTER);

        add(topPanel, BorderLayout.NORTH);
        add(resultsPanel, BorderLayout.CENTER);

        // Initial setup of coefficients and display
        initializeModelDisplay();
    }

    /**
     * Finds coefficients using the REAL KGM engine and updates the GUI display.
     */
    private void initializeModelDisplay() {
        List<Double> actualFind = getActualData();
        int memory = (Integer) spinCoeff.getValue(); // Use 'spinCoeff' for memory 'm'
        int degree = 1; // Assuming linear model (degree 1) for simplicity based on AR(2)

        if (actualFind.stream().filter(d -> !d.isNaN()).count() <= memory) {
            modelLabel.setText("Forecast Model: Error: Not enough data for AR(" + memory + ")");
            return;
        }

        // 1. Create and Fit Model
        try {
            model = new KolmogorovGaborModel(memory, degree, RIDGE_LAMBDA);
            model.fit(actualFind);

            double[] coeffs = model.getCoeffs();

            // 2. Update Model Label (Task 1 & 2)
            StringBuilder modelStr = new StringBuilder("Forecast Model: ");
            List<int[]> exponents = model.getExponents();

            for(int i = 0; i < exponents.size(); i++) {
                int[] expo = exponents.get(i);
                String term = "a" + i;
                boolean isConstant = true;
                for(int j = 0; j < expo.length; j++) {
                    if (expo[j] > 0) {
                        term += "*x" + (j+1);
                        if (expo[j] > 1) term += "^" + expo[j];
                        isConstant = false;
                    }
                }
                if (i > 0) modelStr.append(" + ");
                modelStr.append(term);
            }
            modelLabel.setText(modelStr.toString());

            // 3. Update Coefficients Table
            DefaultTableModel coeffModel = (DefaultTableModel) coefficientsTable.getModel();
            coeffModel.setRowCount(0);
            for (int i = 0; i < coeffs.length; i++) {
                coeffModel.addRow(new Object[]{"a(" + i + ")", String.format("%.7f", coeffs[i]).replace('.', ',')});
            }

        } catch (IllegalArgumentException | IllegalStateException e) {
            modelLabel.setText("Model Error: " + e.getMessage());
            // Clear coefficients table on error
            ((DefaultTableModel) coefficientsTable.getModel()).setRowCount(0);
        }
    }


    // --- Button Panel ---
    private JPanel createButtonPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new GridLayout(6, 1, 10, 10));

        String[] buttonNames = {
                "Input Data", "Clear", "Find Forecast Model",
                "Forecast", "Build Chart", "Save Data to Excel"
        };

        for (String name : buttonNames) {
            JButton button = new JButton(name);
            button.setFont(new Font("Serif", Font.BOLD, 14));
            button.addActionListener(new ButtonClickListener(name));
            panel.add(button);
        }

        return panel;
    }

    // --- Data Input Table ---
    private JScrollPane createDataInputTable() {
        String[] columnNames = {"N p/p", "F(x)"};

        DefaultTableModel model = new DefaultTableModel(INITIAL_DATA.length, columnNames.length);
        model.setColumnIdentifiers(columnNames);

        for (Object[] row : INITIAL_DATA) {
            model.addRow(row);
        }

        dataTable = new JTable(model);
        dataTable.setPreferredScrollableViewportSize(new Dimension(150, 150));

        JPanel dataWrapper = new JPanel(new BorderLayout());
        dataWrapper.setBorder(BorderFactory.createTitledBorder("Distribution Values"));
        dataWrapper.add(dataTable.getTableHeader(), BorderLayout.NORTH);
        dataWrapper.add(dataTable, BorderLayout.CENTER);

        return new JScrollPane(dataWrapper);
    }

    // --- Settings Panel ---
    private JPanel createDataSettingsPanel() {
        JPanel panel = new JPanel(new GridLayout(4, 2, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));

        panel.add(new JLabel("Number of Training Elements:"));
        spinLearn = new JSpinner(new SpinnerNumberModel(8, 1, 100, 1));
        panel.add(spinLearn);

        panel.add(new JLabel("Number of Forecast Elements:"));
        spinForecast = new JSpinner(new SpinnerNumberModel(4, 1, 100, 1));
        panel.add(spinForecast);

        panel.add(new JLabel("Initial Training Point:"));
        spinStart = new JSpinner(new SpinnerNumberModel(3, 1, 100, 1));
        panel.add(spinStart);

        panel.add(new JLabel("Number of Forecast Model Coeffs:"));
        // This JSpinner controls 'memory' (m) for the AR model
        spinCoeff = new JSpinner(new SpinnerNumberModel(2, 1, 4, 1));
        panel.add(spinCoeff);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(panel, BorderLayout.NORTH);
        return wrapper;
    }

    // --- Results Panel ---
    private JPanel createResultsPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout(5, 5));

        // Model and Coefficients
        JPanel modelCoeffPanel = new JPanel(new BorderLayout(10, 5));
        modelLabel = new JTextArea("Forecast Model: a0+a1*x1+a2*x2");
        modelLabel.setEditable(false);
        modelLabel.setFont(new Font("Serif", Font.PLAIN, 14));
        modelLabel.setBackground(getBackground());

        // Coefficients Table
        String[] coeffCols = {"", "Value"};
        DefaultTableModel coeffModel = new DefaultTableModel(0, coeffCols.length);
        coeffModel.setColumnIdentifiers(coeffCols);
        coefficientsTable = new JTable(coeffModel);
        coefficientsTable.setPreferredScrollableViewportSize(new Dimension(150, 80));

        JPanel coeffWrapper = new JPanel(new BorderLayout());
        coeffWrapper.setBorder(BorderFactory.createTitledBorder("Forecast Model Coefficients"));
        coeffWrapper.add(coefficientsTable.getTableHeader(), BorderLayout.NORTH);
        coeffWrapper.add(coefficientsTable, BorderLayout.CENTER);

        modelCoeffPanel.add(modelLabel, BorderLayout.NORTH);
        modelCoeffPanel.add(coeffWrapper, BorderLayout.WEST);

        // Comparative Characteristics Table
        String[] resultsCols = {"N p/p", "Actual", "Forecasted", "Error"};
        DefaultTableModel resultsModel = new DefaultTableModel(0, resultsCols.length);
        resultsModel.setColumnIdentifiers(resultsCols);

        // Populate initial rows
        for (int i = 0; i < INITIAL_DATA.length; i++) {
            resultsModel.addRow(new Object[]{i + 1, INITIAL_DATA[i][1], "-", "-"});
        }

        resultsTable = new JTable(resultsModel);
        resultsTable.setPreferredScrollableViewportSize(new Dimension(500, 150));

        JScrollPane resultsScrollPane = new JScrollPane(resultsTable);
        resultsScrollPane.setBorder(BorderFactory.createTitledBorder("Comparative Characteristics of Modeling Results"));

        // Layout
        mainPanel.add(modelCoeffPanel, BorderLayout.NORTH);
        mainPanel.add(resultsScrollPane, BorderLayout.CENTER);

        return mainPanel;
    }

    // --- LOGIC IMPLEMENTATION (Data Read) ---
    private List<Double> getActualData() {
        DefaultTableModel model = (DefaultTableModel) dataTable.getModel();
        List<Double> data = new ArrayList<>();
        for (int i = 0; i < model.getRowCount(); i++) {
            try {
                Object val = model.getValueAt(i, 1);
                if (val == null || val.toString().trim().isEmpty()) {
                    data.add(Double.NaN);
                } else if (val instanceof Number) {
                    data.add(((Number) val).doubleValue());
                } else {
                    data.add(Double.parseDouble(val.toString().trim().replace(',', '.')));
                }
            } catch (Exception e) {
                data.add(Double.NaN);
            }
        }
        return data;
    }

    // --- Button Actions (Integrated with KGM) ---
    private class ButtonClickListener implements ActionListener {
        private String command;

        public ButtonClickListener(String command) {
            this.command = command;
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            switch (command) {
                case "Input Data":
                    JOptionPane.showMessageDialog(ForecastPanel.this,
                            "Data must be manually entered or loaded from file (function not implemented).");
                    break;

                case "Clear":
                    // Reset input data table to initial values
                    DefaultTableModel dataModel = (DefaultTableModel) dataTable.getModel();
                    dataModel.setRowCount(0);
                    for (Object[] row : INITIAL_DATA) {
                        dataModel.addRow(row);
                    }
                    // Clear results table and recalculate coefficients based on reset data
                    ((DefaultTableModel) resultsTable.getModel()).setRowCount(0);
                    initializeModelDisplay();
                    JOptionPane.showMessageDialog(ForecastPanel.this, "All data cleared and reset.");
                    break;

                case "Find Forecast Model":
                    // *** REAL KGM IMPLEMENTATION (Task 1 & 2) ***
                    initializeModelDisplay();
                    JOptionPane.showMessageDialog(ForecastPanel.this, "Model coefficients determined using REAL Kolmogorov-Gabor Regression (Least Squares).");
                    break;

                case "Forecast":
                    // *** REAL KGM IMPLEMENTATION (Task 3) ***
                    List<Double> actual = getActualData();
                    int startPoint = (Integer) spinStart.getValue();
                    int numForecast = (Integer) spinForecast.getValue();

                    if (model == null || model.getCoeffs() == null) {
                        JOptionPane.showMessageDialog(ForecastPanel.this,
                                "Please run 'Find Forecast Model' first to train the model.", "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }

                    // The KGM class forecasts *past* the end of the current series.
                    // We need to calculate the in-sample prediction separately for error calculation.

                    // 1. Get the full predicted list, including recursive forecasts
                    List<Double> fullSeries = model.forecastRecursive(actual, numForecast);

                    // 2. Extract only the forecast data corresponding to the original points for error calculation
                    List<Double> forecasted = new ArrayList<>();
                    int memory = (Integer) spinCoeff.getValue();

                    for (int i = 0; i < actual.size(); i++) {
                        // Prediction is possible only after the memory lag
                        if (i >= memory) {
                            // Predict the point Y_i using Y_{i-1} ... Y_{i-m} (actual values)
                            double[] lags = new double[memory];
                            for(int k = 0; k < memory; k++) {
                                lags[k] = actual.get(i - 1 - k);
                            }
                            forecasted.add(model.predictSingle(lags));
                        } else {
                            forecasted.add(Double.NaN);
                        }
                    }

                    // 3. Update Results Table (Task 3)
                    DefaultTableModel resultsModel = (DefaultTableModel) resultsTable.getModel();
                    resultsModel.setRowCount(0);
                    currentForecastedData = new ArrayList<>();

                    for (int i = 0; i < actual.size(); i++) {
                        String actualVal = actual.get(i).isNaN() ? "-" : String.format("%.0f", actual.get(i));
                        String forecastVal = "-";
                        String errorVal = "-";

                        double fVal = Double.NaN;

                        if (i >= memory) {
                            fVal = forecasted.get(i);
                            forecastVal = String.format("%.7f", fVal).replace('.', ',');

                            if (!actual.get(i).isNaN()) {
                                double error = Math.abs(fVal - actual.get(i));
                                errorVal = String.format("%.6f", error).replace('.', ',');
                            }
                        }

                        resultsModel.addRow(new Object[]{i + 1, actualVal, forecastVal, errorVal});
                        currentForecastedData.add(fVal);
                    }

                    JOptionPane.showMessageDialog(ForecastPanel.this, "Forecasting and error characteristics calculated using KGM.");
                    break;

                case "Build Chart":
                    // *** REAL KGM IMPLEMENTATION (Task 4) ***
                    if (currentForecastedData == null || currentForecastedData.isEmpty()) {
                        JOptionPane.showMessageDialog(ForecastPanel.this, "Please run 'Forecast' first to generate chart data.", "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }

                    // Collect actual data points for the graph
                    List<Double> actualC = getActualData();

                    // The ChartWindow expects one data list for the ACTUAL series
                    // and one list for the FORECASTED series (where NaN represents training/non-forecasted points).

                    if (actualC.isEmpty()) {
                        JOptionPane.showMessageDialog(ForecastPanel.this, "No data to build the chart.");
                    } else {
                        // Use the last calculated forecast data
                        new ChartWindow(actualC, currentForecastedData);
                    }
                    break;

                case "Save Data to Excel":
                    // ... (Export logic remains the same) ...
                    final String separator = "\t";
                    final String fileName = "forecast_results.xls";

                    try (PrintWriter writer = new PrintWriter(new FileWriter(fileName))) {
                        DefaultTableModel resultsModelSave = (DefaultTableModel) resultsTable.getModel();

                        StringBuilder headerBuilder = new StringBuilder();
                        int columnCount = resultsModelSave.getColumnCount();

                        for (int i = 0; i < columnCount; i++) {
                            headerBuilder.append(resultsModelSave.getColumnName(i));
                            if (i < columnCount - 1) {
                                headerBuilder.append(separator);
                            }
                        }
                        writer.println(headerBuilder.toString());

                        for (int i = 0; i < resultsModelSave.getRowCount(); i++) {
                            StringBuilder lineBuilder = new StringBuilder();
                            for (int j = 0; j < columnCount; j++) {
                                Object cellValue = resultsModelSave.getValueAt(i, j);
                                lineBuilder.append(cellValue.toString().replace(',', '.'));
                                if (j < columnCount - 1) {
                                    lineBuilder.append(separator);
                                }
                            }
                            writer.println(lineBuilder.toString());
                        }

                        JOptionPane.showMessageDialog(ForecastPanel.this,
                                "Data successfully saved to " + fileName +
                                        "\n(This is a tab-separated file compatible with Excel).");
                    } catch (IOException ioException) {
                        JOptionPane.showMessageDialog(ForecastPanel.this,
                                "Error saving data: " + ioException.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                    }
                    break;
            }
        }
    }
}