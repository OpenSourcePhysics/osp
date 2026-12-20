/*
 * Open Source Physics software is free software as described near the bottom of this code file.
 *
 * For additional information and documentation on Open Source Physics please see:
 * <http://www.opensourcephysics.org/>
 */

package org.opensourcephysics.numerics;

/**
 * Lower Upper Permutation (LUP) decomposition See Object Oriented
 * Implementation of Numerical Methods by Didier H. Besset.
 * 
 * Adapted for OSP by Bob Hanson, with public static interfaces:
 * 
 * 
 * public static void solveHessian(double[][] aH, double[] aD, double[] answers)
 * 
 * -- solve the given Hessian for 
 * 
 * public static double[] invertAndSolve(double[][] matrix, double[] coefficients)
 * 
 * -- invert the matrix and solve for the given coefficients
 * 
 * 
 * public static double[][] invert(double[][] matrix)
 * 
 * -- just invert the matrix
 * 
 * 
 *
 * 
 * @author Didier H. Besset
 */
public class LUPDecomposition {

	private final static int PARITY_EVEN = 1;
	private final static int PARITY_ODD = -1;
	private final static int PARITY_FAILED = 0;

	/**
	 * dimension
	 */
	private final int m;

	/**
	 * Rows of the system
	 */
	private final double[][] rows;

	/**
	 * current permutation
	 */
	private int[] permutation = null;

	/**
	 * permutation's parity, either 1 or -1; 0 indicates failure
	 */
	private int parity = PARITY_EVEN;

	/**
	 * temporary array for forwardSubstitution
	 */
	private double[] temp;

	/**
	 * Constructor method
	 * 
	 * @param components double[][]
	 * @throws IllegalArgumentException
	 */
	private LUPDecomposition(double[][] components) throws IllegalArgumentException {
		m = components.length;
		if (components[0].length != m) {
			throw new IllegalArgumentException("Illegal system: a" + m + " by " //$NON-NLS-1$ //$NON-NLS-2$
					+ components[0].length + " matrix is not a square matrix"); //$NON-NLS-1$
		}
		rows = new double[m][m];
		for (int i = 0; i < m; i++) { // loop over the rows
			System.arraycopy(components[i], 0, rows[i], 0, m);
		}
		temp = new double[m];
		permutation = null;
		parity = PARITY_EVEN;
	}

	/**
	 * Given a Hessian matrix and its associate diagonal matrix (as an array)
	 * 
	 * @param aH the Hessian matrix
	 * @param aD the diagonal matrix, indicating curvature
	 * @param dx the return values indicating the desired differentials to use in
	 *           the minimization
	 */
	public static void solveHessian(double[][] aH, double[] aD, double[] dx) {
		new LUPDecomposition(aH).solve(aD, dx);
	}

	/**
	 * Invert a matrix and solve it for the given constants
	 * @param matrix
	 * @param constants
	 * @return
	 */
	public static double[] invertAndSolve(double[][] matrix, double[] constants) {
	    LUPDecomposition lupSystem = new LUPDecomposition(matrix);
	    double[][] components = lupSystem.decomposeAndInvert();
	    if (components == null)
	      return null;
	    symmetrizeComponents(components);
	    double[] answers = new double[constants.length];
	    return lupSystem.solve(constants, answers);
	}

	/**
	 * Just invert the matrix.
	 * 
	 * @param matrix
	 * @return null if failed to invert
	 */
	public static double[][] invert(double[][] matrix) {
		return new LUPDecomposition(matrix).decomposeAndInvert();
	}

	/**
	 * Solve the decomposition for a given set of coefficients.
	 * 
	 * @param c coefficients
	 * @param ret return value holder
	 * @return ret
	 */
	private double[] solve(double[] c, double[] ret) {
		if (c.length != m)
			throw new RuntimeException("LUPDecomposition c.length " + c.length + " != " + m);
		return (decompose() ? backwardSubstitution(forwardSubstitution(c), ret) : null);
	}

	/**
	 * Single-use function to generate the decomposition.
	 * 
	 * @return boolean true if decomposition was successful
	 */
	private boolean decompose() {
		if (permutation == null && parity != PARITY_FAILED) {
			// only once, and only if we have not already set parity to 0
			permutation = new int[m];
			for (int i = 0; i < m; i++) {
				permutation[i] = i;
			}
			parity = PARITY_EVEN;
			// do the decomposition
			try {
				for (int i = 0; i < m; i++) {
					swapRows(i, largestPivot(i));
					pivot(i);
				}
			} catch (ArithmeticException e) {
				parity = PARITY_FAILED;
				permutation = null;
			}
		}
		return (parity != PARITY_FAILED);
	}

	/**
	 * @param c coefficients
	 * @return xTilde as temporary 
	 */
	private double[] forwardSubstitution(double[] c) {
		for (int i = 0; i < m; i++) {
			temp[i] = c[permutation[i]];
			for (int j = 0; j < i; j++) {
				temp[i] -= rows[i][j] * temp[j];
			}
		}
		return temp;
	}

	/**
	 * Backward substition using forward result.
	 * 
	 * @param xTilde
	 * @param ret  return value holder
	 * @return solution in ret[]
	 */
	private double[] backwardSubstitution(double[] xTilde, double[] ret) {
		int n = rows.length;
		for (int i = n - 1; i >= 0; i--) {
			ret[i] = xTilde[i];
			for (int j = i + 1; j < n; j++) {
				ret[i] -= rows[i][j] * ret[j];
			}
			ret[i] /= rows[i][i];
		}
		return ret;
	}

	/**
	 * Calculate the inverse matrix.
	 *
	 * @return the matrix inverse or null if the inverse does not exist
	 */
	private double[][] decomposeAndInvert() {
		if (!decompose()) {
			return null;
		}
		int n = rows.length;
		double[][] inverseMatrix = new double[n][n];
		double[] column = new double[n];
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				column[j] = 0;
			}
			column[i] = 1;
			column = solve(column, new double[n]);
			for (int j = 0; j < n; j++) {
				if (Double.isNaN(column[j])) {
					return null;
				}
				inverseMatrix[j][i] = column[j];
			}
		}
		return inverseMatrix;
	}

	/**
	 * Make sure the supplied matrix components are those of a symmetric matrix
	 * 
	 * @param components double
	 */
	private static void symmetrizeComponents(double[][] components) {
		for (int i = 0; i < components.length; i++) {
			for (int j = i + 1; j < components.length; j++) {
				components[i][j] += components[j][i];
				components[i][j] /= 2;
				components[j][i] = components[i][j];
			}
		}
	}

	/**
	 * For a given column, find the row with the largest absolute value.
	 * @param col int
	 * @return row
	 */
	private int largestPivot(int col) {
		double maximum = Math.abs(rows[col][col]);
		int row = col;
		for (int i = col + 1; i < rows.length; i++) {
			double abs = Math.abs(rows[i][col]);
			if (abs > maximum) {
				maximum = abs;
				row = i;
			}
		}
		return row;
	}

	/**
	 * Carry out the pivot.
	 * 
	 * @param k the current column
	 */
	private void pivot(int k) {
		double inversePivot = 1 / rows[k][k];
		int k1 = k + 1;
		for (int i = k1; i < m; i++) {
			rows[i][k] *= inversePivot;
			for (int j = k1; j < m; j++) {
				rows[i][j] -= rows[i][k] * rows[k][j];
			}
		}
	}

	/**
	 * Swap two rows i and k, indicating the swap in permutation[] and flipping the parity.
	 * 
	 * @param i 
	 * @param k
	 */
	private void swapRows(int i, int k) {
		if (i != k) {
			double temp;
			for (int j = 0; j < m; j++) {
				temp = rows[i][j];
				rows[i][j] = rows[k][j];
				rows[k][j] = temp;
			}
			int nTemp;
			nTemp = permutation[i];
			permutation[i] = permutation[k];
			permutation[k] = nTemp;
			parity = (parity == PARITY_EVEN ? PARITY_ODD : PARITY_EVEN);
		}
	}

//  not used; not particularly useful?	
//	/**
//	 * Gets the determinant.
//	 *
//	 * @return double[]
//	 */
//	public double determinant() {
//		if (!decompose()) {
//			return Double.NaN;
//		}
//		double determinant = parity;
//		for (int i = 0; i < rows.length; i++) {
//			determinant *= rows[i][i];
//		}
//		return determinant;
//	}

//	/**
//	 * not implemented - for debugging only
//	 * Returns a String that represents the value of this object.
//	 * 
//	 * @return a string representation of the receiver
//	 */
//	@Override
//	public String toString() {
//		StringBuffer sb = new StringBuffer();
//		char[] separator = { '[', ' ' };
//		int n = rows.length;
//		for (int i = 0; i < n; i++) {
//			separator[0] = '{';
//			for (int j = 0; j < n; j++) {
//				sb.append(separator);
//				sb.append(rows[i][j]);
//				separator[0] = ' ';
//			}
//			sb.append('}');
//			sb.append('\n');
//		}
//		if (permutation != null) {
//			sb.append((parity == PARITY_EVEN) ? '+' : '-');
//			sb.append("( " + permutation[0]); //$NON-NLS-1$
//			for (int i = 1; i < n; i++) {
//				sb.append(", " + permutation[i]); //$NON-NLS-1$
//			}
//			sb.append(')');
//			sb.append('\n');
//		}
//		return sb.toString();
//	}
//
}

/*
 * Open Source Physics software is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License (GPL) as
 * published by the Free Software Foundation; either version 2 of the License,
 * or(at your option) any later version.
 * 
 * Code that uses any portion of the code in the org.opensourcephysics package
 * or any subpackage (subdirectory) of this package must must also be be
 * released under the GNU GPL license.
 *
 * This software is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU General Public License for more
 * details.
 *
 * You should have received a copy of the GNU General Public License along with
 * this; if not, write to the Free Software Foundation, Inc., 59 Temple Place,
 * Suite 330, Boston MA 02111-1307 USA or view the license online at
 * http://www.gnu.org/copyleft/gpl.html
 *
 * Copyright (c) 2026 The Open Source Physics project
 * http://www.opensourcephysics.org
 */
