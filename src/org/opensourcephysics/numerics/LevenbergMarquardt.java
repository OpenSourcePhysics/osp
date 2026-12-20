/*
 * Open Source Physics software is free software as described near the bottom of this code file.
 *
 * For additional information and documentation on Open Source Physics please see:
 * <http://www.opensourcephysics.org/>
 * Author J E Hasbun 2007.
 */

package org.opensourcephysics.numerics;

/**
 * LevenbergMarquardt performs a minimization of a nonlinear multivariable
 * function using the Levenberg-Marquardt algorithm.
 *
 * @author J E Hasbun
 * @version 1.0
 */
public class LevenbergMarquardt extends HessianMinimize {

	/**
	 *
	 * @param f - the function of m parameters whose minimum is sought
	 * @param x0   - the array containing the guess to the solutions and the result from minimization, if successful
	 * @param max - the maximum iteration number
	 * @param tol - the tolerance level
	 *
	 * @return true if successful
	 */
	@Override
	public boolean minimize(MultiVarFunction f, double[] x0, int max, double tol) {
		int m = x0.length;
		aH = new double[m][m];
		/**
		 *  x is the working set
		 */
		double[] x = new double[m];
		/**
		 *  xPrev remembers current better guess, not necessarily x0
		 */
		double[] xPrev = new double[m];
		/**
		 * iterative guesses
		 */
		double[] xxn = new double[m];
		/**
		 * guessed values
		 */
		double[] aD = new double[m];
		/**
		 * offset steps
		 */
		double[] dx = new double[m];
		rmsd0 = f.evaluate(x0); // remember initial deviation
		double rmsd = rmsd0; // remembers current deviation
		System.arraycopy(x0, 0, x, 0, m); 
		System.arraycopy(x0, 0, xPrev, 0, m); 
		for (int i = 0; i < m; i++) {
			// step sizes for the finite differences
			dx[i] = (Math.abs(x[i]) + 1.0) / 1e5; 
		}
		double Lambda = 0.001;
		double err = 9999.;
		double relerr = 9999.;
		// Use the Levenberg-Marquardt alogorithm along with the modified Hessian
		// for an equation of several variables start with a reasonable guess.
		iterations = 0;
		while ((err > tol * 1.e-6) && (relerr > tol * 1.e-6) && (iterations < max) && (Lambda > 1e-6)) {
			iterations++;
			// The Levenberg-Marquardt trick, adds Lambda to the Hessian diagonals
			// We find the modified H and D for f. Here Lambda is a parameter to be
			// changed.
			// Ref: K. Madsen, H. B. Nielsen, O. Tngleff, Methods for Non-Linear
			aH = getHessian(f, x, aD, dx);
			for (int i = 0; i < m; i++) {
				aH[i][i] = aH[i][i] + Lambda;
			}
			LUPDecomposition.solveHessian(aH, aD, xxn);
			for (int i = 0; i < m; i++) {
				xxn[i] = xxn[i] + x[i]; // new guesses
			}
			err = (x[0] - xxn[0]) * (x[0] - xxn[0]);
			relerr = x[0] * x[0];
			x[0] = xxn[0];
			for (int i = 1; i < m; i++) {
				err = err + (x[i] - xxn[i]) * (x[i] - xxn[i]);
				relerr = relerr + x[i] * x[i];
				x[i] = xxn[i]; // copy to go back
				// dx[i]=0.5*dx[i]; //could decrease the variation at each iteration
			}
			// The Levenberg-Marquardt change of Lambda process
			double rmsdTest = f.evaluate(x);
			if (rmsdTest < rmsd) {
				// remember better guess and decrease Lambda
				Lambda = Lambda / 10.;
				rmsd = rmsdTest;
				System.arraycopy(x, 0, xPrev, 0, m);
			} else {
				// keep previous guess and increase Lambda
				System.arraycopy(xPrev, 0, x, 0, m);
				Lambda = 10. * Lambda;
			}
			err = Math.sqrt(err); // the error
			relerr = err / (relerr + tol);
		}
		if (err > tol * 1.e-6 && relerr > tol * 1.e-6) {
			// failed to find fit after max iterations
			return false;
		}
		// check if x is better and update x0 if so
		return check_rmsd(f, x0, x, m); 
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
