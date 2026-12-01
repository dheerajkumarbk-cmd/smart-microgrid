package microgrid.ai;

/**
 * Solves A x = b (n equations, n unknowns) by GAUSSIAN ELIMINATION,
 * the same method taught in school maths:
 *
 *   1. Forward elimination: use row k to make every number BELOW A[k][k] zero.
 *      After this the matrix is "upper triangular" (zeros under the diagonal).
 *   2. Back substitution: the last row now has one unknown, so solve it;
 *      put that answer into the row above, solve the next unknown, and so on.
 *
 * PARTIAL PIVOTING: before using row k, swap in the row whose number in
 * column k is biggest (ignoring the sign). Dividing by a tiny number would blow up
 * rounding errors; dividing by the biggest available number keeps the answer accurate.
 */
final class LinearSystem {

    private static final double TINY = 1e-12;

    private LinearSystem() { } // only static methods

    /** Returns x. The inputs are copied, not changed. */
    static double[] solve(double[][] matrix, double[] rhs) {
        int n = rhs.length;
        double[][] a = new double[n][];
        for (int i = 0; i < n; i++) a[i] = matrix[i].clone();
        double[] b = rhs.clone();

        // 1. forward elimination
        for (int k = 0; k < n; k++) {
            int pivot = k;
            for (int i = k + 1; i < n; i++) {
                if (Math.abs(a[i][k]) > Math.abs(a[pivot][k])) pivot = i;
            }
            if (Math.abs(a[pivot][k]) < TINY) {
                throw new IllegalStateException("Equations have no single solution (matrix is singular)");
            }
            double[] rowSwap = a[k]; a[k] = a[pivot]; a[pivot] = rowSwap;
            double bSwap = b[k];     b[k] = b[pivot]; b[pivot] = bSwap;

            for (int i = k + 1; i < n; i++) {
                double factor = a[i][k] / a[k][k];       // how many "row k"s to subtract
                for (int j = k; j < n; j++) a[i][j] -= factor * a[k][j];
                b[i] -= factor * b[k];
            }
        }

        // 2. back substitution
        double[] x = new double[n];
        for (int i = n - 1; i >= 0; i--) {
            double sum = b[i];
            for (int j = i + 1; j < n; j++) sum -= a[i][j] * x[j];
            x[i] = sum / a[i][i];
        }
        return x;
    }
}
