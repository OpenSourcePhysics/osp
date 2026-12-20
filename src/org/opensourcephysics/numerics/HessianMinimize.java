package org.opensourcephysics.numerics;

/**
 * The method is similar to the Newton method but for the derivative of a
 * 
 * general function. The idea is that to "minimize" a multivariable function
 * 
 * f({X}), we need the guess {Xnew}={Xold}+inverse{H}*{D}, so here we find
 * 
 * H and D for f. Ref: Computational Physics by P. L. Devries (J. Wiley, 1993)
 * 
 * Input:
 * 
 * f - the function of m parameters whose minimum is sought
 * 
 * x - the parameters
 * 
 * dx - the size of the variations used in the derivatives
 * 
 * 
 * LevenbergMarquardt options (minimize with lambda > 0) performs a minimization
 * of a nonlinear multivariable function using the Levenberg-Marquardt
 * algorithm.
 * 
 * Use the Levenberg-Marquardt alogorithm along with the modified Hessian for an
 * equation of several variables start with a reasonable guess. The
 * Levenberg-Marquardt algorithm adds Lambda to the Hessian diagonals.
 * 
 * We find the modified H and D for f. Here Lambda is a parameter to be changed.
 * 
 * Ref: K. Madsen, H. B. Nielsen, O. Tngleff, Methods for Non-Linear
 * 
 * Uses:
 * 
 * H - the square matrix containing the calculated Hessian as a return
 * 
 * the Hessian is a square matrix of 2nd order partial derivatives of
 * 
 * of Veq with respect to the variables
 * 
 * D - the 1st order negative partial derivative of Veq
 * 
 * builds the Hessian H - used in a multidimensional newton method
 * 
 * the arrays contain:
 * 
 * x - the variable parameters of function Veq
 * 
 * x - x[1], ..., x[i],..., x[m]
 * 
 * xp - x[1], ..., x[i]+dx[i],..., x[m]
 * 
 * xm - x[1], ..., x[i]-dx[i],..., x[m]
 * 
 * xpp - x[1],..,x[i]+dx[i],..., x[j]+dx[j],..., x[m]
 * 
 * xpm - x[1],..,x[i]+dx[i],..., x[j]-dx[j],..., x[m]
 * 
 * xmp - x[1],..,x[i]-dx[i],..., x[j]+dx[j],..., x[m]
 * 
 * xmm - x[1],..,x[i]-dx[i],..., x[j]-dx[j],..., x[m]
 * 
 * Copyright (c) 2026
 * 
 * This software is to support the Open Source Physics library
 * 
 * http://www.opensourcephysics.org under the terms of the GNU General Public
 * 
 * License (GPL) as published by the Free Software Foundation.
 * 
 * Refactored extensively by Bob Hanson 12/2026.
 * 
 * @author J E Hasbun 2007.
 */
public class HessianMinimize {

	private final static int CRUDE_GUESS_MAX = 5;
	private final static double CRUDE_GUESS_STEP = 0.35;

	/**
	 * the dimension
	 */
	private int m;

	/**
	 * the working set
	 */
	private double[] xTest;

	/**
	 * the best values, past from the client as "x0" and updated here
	 */
	private double[] xBest;

	/**
	 * the previous best guess for LevenbergMarquardt variation
	 */
	private double[] xPrev;

	/**
	 * temporary array and return from LUP Decomposition
	 */
	private double[] dx;

	/**
	 * the Hessian matrix
	 */
	private double[][] aH;

	/**
	 * the diagonal matrix of the Hessian in array form
	 */
	private double[] aD;

	// more temporary arrays
	private double[] xp, xm, xpp, xpm, xmp, xmm;

	/**
	 * the best rmsd found so far
	 */
	private double rmsdBest;

	private double err, relerr;

	private MultiVarFunction f;

	/**
	 * Initialize temporary arrays, xTest, rmsdBest, dx, err, and relerr. Make a
	 * crude guess if desired.
	 * 
	 * @param doGuess
	 */
	private void initialize(boolean doGuess) {
		if (xp == null || xp.length != m) {
			aH = new double[m][m];
			aD = new double[m];
			xp = new double[m];
			xm = new double[m];
			xpp = new double[m];
			xpm = new double[m];
			xmp = new double[m];
			xmm = new double[m];
			aH = new double[m][m];
			xTest = new double[m];
			xPrev = new double[m];
			// temporary arrays
			dx = new double[m];
		}
		System.arraycopy(xBest, 0, xTest, 0, m);
		rmsdBest = f.evaluate(xBest);
		if (doGuess) {
			crudeGuess(); // obtain a crude guess
			// if xTest is better, it will be copied to x0, and rmsd0 will be updated
			if (!check_rmsd()) {
				// We must reset xTest to the original values
				System.arraycopy(xBest, 0, xTest, 0, m);
			}
		}
		setDX(1e5);
		err = relerr = 9999;
	}

	/**
	 * A crude method to obtain better starting guesses for the multiple funtion
	 * variable minimization problem. It uses a Naive Newton Raphson step for each
	 * of the variables. Ref: Computational Physics by P. L. Devries (J. Wiley,
	 * 1993)
	 * 
	 */
	private void crudeGuess() {
		int n = 0; // cycle counter
		// set relatively large step sizes for the finite derivatives
		setDX(1e3);
		// Cycle through each parameter
		while (n < CRUDE_GUESS_MAX) {
			n++;
			for (int i = 0; i < m; i++) {
				// The function will be evaluated with the parameters xTest, xp, and xm
				double dxi = dx[i];
				for (int k = 0; k < m; k++) {
					if (k == i) {
						xp[i] = xTest[i] + dxi;
						xm[i] = xTest[i] - dxi;
					} else {
						xp[k] = xm[k] = xTest[k];
					}
				}
				double s0 = f.evaluate(xTest);
				double sp = f.evaluate(xp);
				double sm = f.evaluate(xm);
				// make the crude Newton-Raphson step next
				xTest[i] -= (CRUDE_GUESS_STEP / 2) * dxi * (sp - sm) / (sp + sm - s0 - s0);
				// As we move towards a minimum, we should decrease
				// step size used in calculating the derivative.
				dx[i] /= 2;
			}
		}
	}

	/**
	 * Set delta_X[i] to be some fraction of xTest[i]. Use 1/d when xTest[i] is 0.
	 * 
	 * @param d
	 */
	private void setDX(double d) {
		for (int i = 0; i < m; i++) {
			double x = xTest[i];
			dx[i] = (x == 0 ? 1 : Math.abs(x)) / d; 
			// BH correcting (Math.abs(x) + 1) / d, which was causing very slow
			// minimization for damped sine in Badminton.trz, because for small x,
			// some of these values were over 1000 times x/d.
		}
	}

	/**
	 *
	 * @param f        - the function of m parameters whose minimum is sought
	 * @param x0       - the array containing the guess to the solutions; revised if
	 *                 possible to be better
	 * @param maxIter  - the maximum iteration number
	 * @param tol      - the tolerance level
	 * @param lmLambda - LevenbergMarquardt parameter; 0 for straight Hessian
	 *                 minimization
	 * @param lmFactor - LevenbergMarquardt expansion/contraction factor; e.g., 10;
	 *                 ignored if lmLambda == 0
	 * @param doGuess  - carry out an inital crude guess; generally only for
	 *                 lmLambda == 0
	 *
	 * @return true if successful
	 */
	public boolean minimize(MultiVarFunction f, double[] x0, int maxIter, double tol, double lmLambda, double lmFactor,
			boolean doGuess) {
		this.f = f;
		xBest = x0;
		m = xBest.length;
		// set up arrays and make a crude guess if desired
		initialize(doGuess);
		double rmsd = rmsdBest;
		if (lmLambda > 0) {
			System.arraycopy(x0, 0, xPrev, 0, m);
		}
		double threshold = tol * 1e6;
		int i = 0;
		for (; i < maxIter && err > threshold && relerr > threshold; i++) {
			// use the LUPDecomposition's solve method, generating xTest
			// return assignment is just for clarity
			xTest = updateTestValues(lmLambda, tol);
			if (lmLambda > 0) {
				// LevenbergMarquardt variation
				double rmsdTest = f.evaluate(xTest);
				if (rmsdTest < rmsd) {
					// remember better guess and decrease Lambda
					lmLambda /= lmFactor;
					rmsd = rmsdTest;
					System.arraycopy(xTest, 0, xPrev, 0, m);
				} else {
					// keep previous guess and increase Lambda
					System.arraycopy(xPrev, 0, xTest, 0, m);
					lmLambda *= lmFactor;
				}
			}
		}
		return (lmLambda > 0 && i == maxIter ? false : check_rmsd());
	}

	/**
	 * Iteration update of aH, aD, and xTest as well as err and relerr
	 * 
	 * @param lmLambda
	 * @param tol
	 * @return revised xTest
	 */
	private double[] updateTestValues(double lmLambda, double tol) {
		// generate aH and aD
		getHessian();
		// apply lambda if LevenbergMarquardt
		if (lmLambda != 0)
			for (int i = 0; i < m; i++) {
				aH[i][i] = aH[i][i] + lmLambda;
			}
		// solve for dx
		LUPDecomposition.solveHessian(aH, aD, dx);
		// generate new values to test
		for (int i = 0; i < m; i++) {
			xm[i] = dx[i] + xTest[i];
		}
		// calculate the errors and set new test values
		err = relerr = 0;
		for (int i = 0; i < m; i++) {
			err += (xTest[i] - xm[i]) * (xTest[i] - xm[i]);
			relerr += xTest[i] * xTest[i];
			xTest[i] = xm[i]; // copy to go back
			// dx[i]=0.5*dx[i]; //could decrease the variation at each iteration
		}
		err = Math.sqrt(err); // the error
		relerr = err / (relerr + tol);
		return xTest;
	}

	/**
	 * 
	 * Finds the Hessian of a function of several variables, generating the hessian
	 * and diagonal matricies aH and aD
	 * 
	 */
	private void getHessian() {
		// The Hessian H is calculated by the finite difference method
		// Compute the Hessian:
		for (int i = 0; i < m; i++) {
			double dxi = dx[i];
			for (int j = i; j < m; j++) {
				if (i == j) {
					for (int k = 0; k < m; k++) { // reset the x's
						xp[k] = xTest[k];
						xm[k] = xTest[k];
					}
					xp[i] = xTest[i] + dxi; // change the ith one
					xm[i] = xTest[i] - dxi;
					aH[i][i] = (f.evaluate(xp) + f.evaluate(xm) - 2 * f.evaluate(xTest)) / (dxi * dxi);
				} else {
					for (int k = 0; k < m; k++) { // reset the x's
						xpp[k] = xTest[k];
						xpm[k] = xTest[k];
						xmp[k] = xTest[k];
						xmm[k] = xTest[k];
					}
					xpp[i] = xTest[i] + dxi; // change the ith, jth ones
					xpp[j] = xTest[j] + dx[j];
					xpm[i] = xTest[i] + dxi;
					xpm[j] = xTest[j] - dx[j];
					xmp[i] = xTest[i] - dxi;
					xmp[j] = xTest[j] + dx[j];
					xmm[i] = xTest[i] - dxi;
					xmm[j] = xTest[j] - dx[j];
					aH[j][i] = aH[i][j] = ((f.evaluate(xpp) - f.evaluate(xpm)) / (2 * dx[j])
							- (f.evaluate(xmp) - f.evaluate(xmm)) / (2 * dx[j])) / (2 * dxi);
				}
			}
		}
		// note the D function is the negative of the partial derivative
		for (int i = 0; i < m; i++) {
			for (int k = 0; k < m; k++) { // reset the x's
				xp[k] = xTest[k];
				xm[k] = xTest[k];
			}
			xp[i] = xTest[i] + dx[i]; // change the ith one
			xm[i] = xTest[i] - dx[i];
			aD[i] = -(f.evaluate(xp) - f.evaluate(xm)) / (2 * dx[i]);
		}
	}

	/**
	 * Check for a better rmsd and if so, copy the better values to the starting
	 * values.
	 * 
	 * @return true if better
	 */
	boolean check_rmsd() {
		// checks whether xtmp or xx is better, and keep the better one
		double rmsd;
		if (Double.isNaN(ArrayLib.sum(xTest)) || (rmsd = f.evaluate(xTest)) > rmsdBest)
			return false;
		System.arraycopy(xTest, 0, xBest, 0, m);
		rmsdBest = rmsd;
		return true;
	}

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
