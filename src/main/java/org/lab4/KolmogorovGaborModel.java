package org.lab4;

import java.util.*;

/**
 * Kolmogorov-Gabor (polynomial) model for time series forecasting.
 * - memory: number of lags m (Y_{t-1}..Y_{t-m})
 * - degree: max total degree of monomials
 * - lambda: ridge regularization
 */
public class KolmogorovGaborModel {

    private int memory;
    private int degree;
    private double lambda;
    private List<int[]> exponents; // list of exponent multi-indices for monomials
    private double[] coeffs; // learned coefficients (length = exponents.size())

    public KolmogorovGaborModel(int memory, int degree, double lambda) {
        this.memory = memory;
        this.degree = degree;
        this.lambda = lambda;
        this.exponents = generateExponents(memory, degree);
    }

    // Generate all exponent vectors (e1..em) with sum <= degree (include zero vector for constant term)
    private static List<int[]> generateExponents(int m, int maxDegree) {
        List<int[]> out = new ArrayList<>();
        int[] cur = new int[m];
        generateRec(out, cur, 0, maxDegree);
        return out;
    }
    private static void generateRec(List<int[]> out, int[] cur, int pos, int remaining) {
        if (pos == cur.length) {
            // accept any with sum <= original maxDegree (handled by remaining)
            out.add(cur.clone());
            return;
        }
        for (int k = 0; k <= remaining; k++) {
            cur[pos] = k;
            generateRec(out, cur, pos + 1, remaining - k);
        }
    }

    // Build feature vector (monomials) for a given lag vector x (length = memory)
    private double[] buildFeatures(double[] x) {
        double[] features = new double[exponents.size()];
        for (int i = 0; i < exponents.size(); i++) {
            int[] expo = exponents.get(i);
            double val = 1.0;
            for (int j = 0; j < expo.length; j++) {
                int e = expo[j];
                if (e == 0) continue;
                val *= Math.pow(x[j], e);
            }
            features[i] = val;
        }
        return features;
    }

    // Fit using ridge regression (normal equations)
    public void fit(List<Double> series) {
        int N = series.size();
        int rows = Math.max(0, N - memory);
        if (rows <= 0) {
            throw new IllegalArgumentException("Series too short for given memory");
        }
        int p = exponents.size();
        double[][] X = new double[rows][p];
        double[] y = new double[rows];

        for (int t = memory; t < N; t++) {
            double[] x = new double[memory];
            for (int k = 0; k < memory; k++) {
                x[k] = series.get(t - 1 - k); // Y_{t-1}, Y_{t-2}, ...
            }
            X[t - memory] = buildFeatures(x);
            y[t - memory] = series.get(t);
        }

        // Compute X^T X and X^T y
        double[][] XtX = new double[p][p];
        double[] Xty = new double[p];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < p; j++) {
                Xty[j] += X[i][j] * y[i];
                for (int k = 0; k < p; k++) {
                    XtX[j][k] += X[i][j] * X[i][k];
                }
            }
        }
        // Add ridge lambda to diagonal
        for (int i = 0; i < p; i++) XtX[i][i] += lambda;

        // Solve XtX * beta = Xty
        coeffs = solveLinearSystem(XtX, Xty); // Gauss-Jordan / inversion
    }

    // Predict single-step for given lag vector (length = memory)
    public double predictSingle(double[] lags) {
        if (coeffs == null) throw new IllegalStateException("Model not trained");
        double[] features = buildFeatures(lags);
        double sum = 0.0;
        for (int i = 0; i < coeffs.length; i++) sum += coeffs[i] * features[i];
        return sum;
    }

    // Multi-step recursive forecasts: startPoint = index in series from which to forecast (0-based),
    // numForecasts = H (how many steps ahead), returns list of length = series.size() + numForecasts,
    // with original values preserved and added forecasts at the end.
    public List<Double> forecastRecursive(List<Double> series, int numForecasts) {
        List<Double> out = new ArrayList<>(series);
        for (int h = 0; h < numForecasts; h++) {
            // prepare lags from most recent values in out
            double[] lags = new double[memory];
            int n = out.size();
            for (int k = 0; k < memory; k++) {
                int idx = n - 1 - k;
                if (idx >= 0) lags[k] = out.get(idx);
                else lags[k] = 0.0; // or handle differently
            }
            double yhat = predictSingle(lags);
            out.add(yhat);
        }
        return out;
    }

    // Simple linear solver using Gauss-Jordan elimination for Ax=b
    private static double[] solveLinearSystem(double[][] A, double[] b) {
        int n = A.length;
        double[][] M = new double[n][n+1];
        for (int i = 0; i < n; i++) {
            System.arraycopy(A[i], 0, M[i], 0, n);
            M[i][n] = b[i];
        }

        int row = 0;
        for (int col = 0; col < n && row < n; col++) {
            // pivot
            int sel = row;
            for (int i = row; i < n; i++) {
                if (Math.abs(M[i][col]) > Math.abs(M[sel][col])) sel = i;
            }
            if (Math.abs(M[sel][col]) < 1e-12) continue; // skip zero column
            double[] tmp = M[row]; M[row] = M[sel]; M[sel] = tmp;

            double inv = 1.0 / M[row][col];
            for (int j = col; j <= n; j++) M[row][j] *= inv;

            for (int i = 0; i < n; i++) {
                if (i == row) continue;
                double factor = M[i][col];
                if (Math.abs(factor) < 1e-15) continue;
                for (int j = col; j <= n; j++) M[i][j] -= factor * M[row][j];
            }
            row++;
        }

        double[] x = new double[n];
        for (int i = 0; i < n; i++) x[i] = M[i][n];
        return x;
    }

    // getters for analysis
    public List<int[]> getExponents() { return exponents; }
    public double[] getCoeffs() { return coeffs; }
}
