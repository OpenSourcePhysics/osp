/*
 * Open Source Physics software is free software as described near the bottom of this code file.
 *
 * For additional information and documentation on Open Source Physics please see:
 * <http://www.opensourcephysics.org/>
 */

/*

  @Author J E Hasbun 2007.

  Applies the Hessian method to find the parameters that minimize a

  function of those parameters also but uses LUPDecomposition's solve

  method instead of the inverse to get the new guesses

  @Copyright (c) 2026

  This software is to support the Open Source Physics library

  http://www.opensourcephysics.org under the terms of the GNU General Public

  License (GPL) as published by the Free Software Foundation.

*/
package org.opensourcephysics.numerics;

/**
 * Class description
 *
 */
public class HessianMinimize {
	int Iterations;
	double[][] H;
	double[] xp;
	double[] xm;
	double[] xpp;
	double[] xpm;
	double[] xmp;
	double[] xmm;
	private double rmsd0;

	/*
	 * Inputs
	 * 
	 * Veq - the function of m parameters whose minimum is sought
	 * 
	 * x - the array containing the guess to the solutions
	 * 
	 * max - the maximum iteration number
	 * 
	 * tol - the tolerance level
	 * 
	 */
	public boolean minimize(MultiVarFunction Veq, double[] x0, int max, double tol) {
		int m = x0.length;
		double[] xxn = new double[m];
		double[] D = new double[m];
		double[] dx = new double[m];
		double[] xTest = new double[m];
		System.arraycopy(x0, 0, xTest, 0, m);
		rmsd0 = Veq.evaluate(x0);
		crudeGuess(Veq, xTest); // obtain a crude guess
		// if xTest is better, it will be copied to x0, and rmsd0 will be updated
		if (!check_rmsd(Veq, x0, xTest, m))
			System.arraycopy(x0, 0, xTest, 0, m);			
		for (int i = 0; i < m; i++) {
			dx[i] = (Math.abs(xTest[i]) + 1.0) / 1e5; // step sizes for the finite differences
		}
		double err, relerr;
		err = 9999.;
		relerr = 9999.;
		// Use the Hessian method for an equation of several variables
		// start with a good guess.
		Iterations = 0;
		while ((err > tol * 1.e-6) && (relerr > tol * 1.e-6) && (Iterations < max)) {
			Iterations++;
			LUPDecomposition lu = new LUPDecomposition(getHessian(Veq, xTest, D, dx));
			// use the LUPDecomposition's solve method
			xxn = lu.solve(D); // the corrections
			for (int i = 0; i < m; i++) {
				xxn[i] = xxn[i] + xTest[i]; // new guesses
			}
			err = (xTest[0] - xxn[0]) * (xTest[0] - xxn[0]);
			relerr = xTest[0] * xTest[0];
			xTest[0] = xxn[0];
			for (int i = 1; i < m; i++) {
				err = err + (xTest[i] - xxn[i]) * (xTest[i] - xxn[i]);
				relerr = relerr + xTest[i] * xTest[i];
				xTest[i] = xxn[i]; // copy to go back
				// dx[i]=0.5*dx[i]; //could decrease the variation at each iteration
			}
			err = Math.sqrt(err); // the error
			relerr = err / (relerr + tol);
		}
		return check_rmsd(Veq, x0, xTest, m);
	}
	
	/**
	 * Check for a better rmsd and if so, copy the better values to the starting
	 * values.
	 * 
	 * @param Veq
	 * @param x0
	 * @param xTest
	 * @param mx
	 * @return true if better
	 */
	boolean check_rmsd(MultiVarFunction Veq, double[] x0, double[] xTest, int mx) {
		// checks whether xtmp or xx is better, and keep the better one
		double rmsd;
		if (Double.isNaN(ArrayLib.sum(xTest)) || (rmsd = Veq.evaluate(xTest)) > rmsd0)
			return false;
		System.arraycopy(xTest, 0, x0, 0, mx);
		rmsd0 = rmsd;
		return true;
	}

	private void allocateArrays(int m) {
		H = new double[m][m];
		xp = new double[m];
		xm = new double[m];
		xpp = new double[m];
		xpm = new double[m];
		xmp = new double[m];
		xmm = new double[m];
	}

	void crudeGuess(MultiVarFunction Veq, double[] x) {
		/*
		 * 
		 * @Author J E Hasbun 2007.
		 * 
		 * This is a crude method to obtain better starting guesses for the
		 * 
		 * multiple funtion variable minimization problem. It uses a Naive
		 * 
		 * Newton Raphson step for each of the variables.
		 * 
		 * Ref: Computational Physics by P. L. Devries (J. Wiley, 1993)
		 * 
		 * @Copyright (c) 2026
		 * 
		 * This software is to support the Open Source Physics library
		 * 
		 * http://www.opensourcephysics.org under the terms of the GNU General Public
		 * 
		 * License (GPL) as published by the Free Software Foundation.
		 * 
		 */
		double sp, s0, sm;
		int m = x.length; // array size
		int Nc = 5; // cycles to make
		double f = 0.35; // moderates the step size to next crude guess
		int n = 0; // cycle counter
		double[] xp = new double[m];
		double[] xm = new double[m];
		double[] dx = new double[m];
		for (int i = 0; i < m; i++) {
			dx[i] = (Math.abs(x[i]) + 1.0) / 1.e3; // step sizes for the finite derivatives
		}
		// Cycle through each parameter Nc times
		while (n < Nc) {
			n++;
			for (int i = 0; i < m; i++) {
				// The SUM will be evaluated with the parameters
				// xp, a, and xm:
				for (int k = 0; k < m; k++) {
					if (k == i) {
						xp[i] = x[i] + dx[i];
						xm[i] = x[i] - dx[i];
					} else {
						xp[k] = x[k];
						xm[k] = x[k];
					}
				}
				sp = Veq.evaluate(xp); // Evaluate the sum.
				s0 = Veq.evaluate(x);
				sm = Veq.evaluate(xm);
				// make the crude Newton-Raphson step next
				x[i] = x[i] - f * 0.5 * dx[i] * (sp - sm) / (sp - 2.0 * s0 + sm);
				// As we move towards a minimum, we should decrease
				// step size used in calculating the derivative.
				dx[i] = 0.5 * dx[i];
			}
		}
	}

	public int getIterations() {
		return Iterations;
	}

	public double[][] getHessian(MultiVarFunction Veq, double[] x, double[] D, double[] dx) {
		/*
		 * 
		 * @Author J E Hasbun 2007.
		 * 
		 * Finds the Hessian of a function of several variables
		 * 
		 * The method is similar to the Newton method but for the derivative of a
		 * 
		 * general function. The idea is that to "minimize" a multivariable function
		 * 
		 * Veq({X}), we need the guess {Xnew}={Xold}+inverse{H}*{D}, so here we find
		 * 
		 * H and D for Veq. Ref: Computational Physics by P. L. Devries (J. Wiley, 1993)
		 * 
		 * Input:
		 * 
		 * Veq - the function of m parameters whose minimum is sought
		 * 
		 * x - the parameters
		 * 
		 * dx - the size of the variations used in the derivatives
		 * 
		 * 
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
		 */
		// The Hessian H is calculated by the finite difference method
		int m = x.length;
		if ((xp == null) || (xp.length != m)) {
			allocateArrays(m);
		}
		// Compute the Hessian:
		for (int i = 0; i < m; i++) {
			for (int j = i; j < m; j++) {
				if (i == j) {
					for (int k = 0; k < m; k++) { // reset the x's
						xp[k] = x[k];
						xm[k] = x[k];
					}
					xp[i] = x[i] + dx[i]; // change the ith one
					xm[i] = x[i] - dx[i];
					H[i][i] = (Veq.evaluate(xp) - 2.0 * Veq.evaluate(x) + Veq.evaluate(xm)) / (dx[i] * dx[i]);
				} else {
					for (int k = 0; k < m; k++) { // reset the x's
						xpp[k] = x[k];
						xpm[k] = x[k];
						xmp[k] = x[k];
						xmm[k] = x[k];
					}
					xpp[i] = x[i] + dx[i]; // change the ith, jth ones
					xpp[j] = x[j] + dx[j];
					xpm[i] = x[i] + dx[i];
					xpm[j] = x[j] - dx[j];
					xmp[i] = x[i] - dx[i];
					xmp[j] = x[j] + dx[j];
					xmm[i] = x[i] - dx[i];
					xmm[j] = x[j] - dx[j];
					H[i][j] = ((Veq.evaluate(xpp) - Veq.evaluate(xpm)) / (2.0 * dx[j])
							- (Veq.evaluate(xmp) - Veq.evaluate(xmm)) / (2.0 * dx[j])) / (2.0 * dx[i]);
					H[j][i] = H[i][j];
				}
			}
		}
		// note the D function is the negative of the partial derivative
		for (int i = 0; i < m; i++) {
			for (int k = 0; k < m; k++) { // reset the x's
				xp[k] = x[k];
				xm[k] = x[k];
			}
			xp[i] = x[i] + dx[i]; // change the ith one
			xm[i] = x[i] - dx[i];
			D[i] = -(Veq.evaluate(xp) - Veq.evaluate(xm)) / (2.0 * dx[i]);
		}
		return H;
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
