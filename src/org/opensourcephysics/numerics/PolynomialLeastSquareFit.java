/*
 * Open Source Physics software is free software as described near the bottom of this code file.
 *
 * For additional information and documentation on Open Source Physics please see:
 * <http://www.opensourcephysics.org/>
 */

package org.opensourcephysics.numerics;

import java.util.Arrays;

import org.opensourcephysics.display.Dataset;

/**
 * Polynomial least square fit without any error estimation.
 *
 * See Object Oriented Implementation of Numerical Methods by Didier H. Besset for fitting with error estimation.
 *
 * @author Wolfgang Christian.
 */
public class PolynomialLeastSquareFit extends Polynomial {
  double[][] systemMatrix;
  double[] systemConstants;

  /**
   * Constructs a PolynomialLeastSquareFit with the given order.
   * @param xd double[]
   * @param yd double[]
   * @param degree int the degree of the polynomial
   */
  public PolynomialLeastSquareFit(double[] xd, double[] yd, int degree) {
    super(new double[degree + 1]);
    int ncoef = degree + 1;
    systemMatrix = new double[ncoef][ncoef];
    systemConstants = new double[ncoef];
    // added by Doug Brown 12/1/05
    fitData(xd, yd);
  }

  /**
   * Constructs a PolynomialLeastSquareFit with the given coefficients.
   * Added by D Brown 12/20/2005.
   * @param coeffs the coefficients
   */
  public PolynomialLeastSquareFit(double[] coeffs) {
    super(coeffs);
    int n = coeffs.length;
    systemMatrix = new double[n][n];
    systemConstants = new double[n];
  }

  /**
   * Sets the data and updates the fit coefficients. Added by D Brown 12/1/05.
   *
   * @param xd double[]
   * @param yd double[]
   */
  public void fitData(double[] xd, double[] yd) {
    if (xd.length != yd.length) {
      throw new IllegalArgumentException("Arrays must be of equal length."); //$NON-NLS-1$
    }
    // return if data array too short
    if (xd.length < degree() + 1) {
      return;
    }
    // return if too few unique data points (xy pairs)
    if (Dataset.getUniquePointCount(xd, yd) < degree() + 1) {
      return;
    }

    // compute means and max absolute deviations: u = (x - xMean) / hx
    double xMean = 0, yMean = 0;
    for (int i = 0, n = xd.length; i < n; i++) {
      xMean += xd[i];
      yMean += yd[i];
    }
    xMean /= xd.length;
    yMean /= xd.length;

    double hx = 0, hy = 0;
    for (int i = 0, n = xd.length; i < n; i++) {
      hx = Math.max(hx, Math.abs(xd[i] - xMean));
      hy = Math.max(hy, Math.abs(yd[i] - yMean));
    }
    if (hx == 0) {
      return;
    }
    if (hy == 0) {
      Arrays.fill(coefficients, 0);
      coefficients[0] = yMean;
      return;
    }

    // build and solve normalized system, then convert back to original scale
    buildSystem(xd, yd, xMean, yMean, hx, hy);
    if (computeCoefficients()) {
      coefficients = unnormalizeCoefficients(coefficients, xMean, yMean, hx, hy);
    } else {
      // fallback to unnormalized system
      buildSystem(xd, yd, 0.0, 0.0, 1.0, 1.0);
      computeCoefficients();
    }
  }

  /**
   * Clears and populates systemMatrix and systemConstants using shifted and scaled coordinates:
   * u = (x - xMean) / hx, v = (y - yMean) / hy.
   */
  private void buildSystem(double[] xd, double[] yd, double xMean, double yMean, double hx, double hy) {
    Arrays.fill(systemConstants, 0.0);
    for (double[] row : systemMatrix) {
      Arrays.fill(row, 0.0);
    }

    for (int i = 0, n = xd.length; i < n; i++) {
      double u = (xd[i] - xMean) / hx;
      double v = (yd[i] - yMean) / hy;
      double xp1 = 1.0;
      for (int j = 0; j < systemConstants.length; j++) {
        systemConstants[j] += xp1 * v;
        double xp2 = xp1;
        for (int k = 0; k <= j; k++) {
          systemMatrix[j][k] += xp2;
          xp2 *= u;
        }
        xp1 *= u;
      }
    }
  }

  /**
   * Computes the polynomial coefficients.
   */
  protected boolean computeCoefficients() {
    for (int i = 0; i < systemConstants.length; i++) {
      for (int j = i + 1; j < systemConstants.length; j++) {
        systemMatrix[i][j] = systemMatrix[j][i];
      }
    }
    LUPDecomposition lupSystem = new LUPDecomposition(systemMatrix);
    double[][] components = lupSystem.inverseMatrixComponents();
    if (components == null) {
      return false;
    }
    LUPDecomposition.symmetrizeComponents(components);
    coefficients = lupSystem.solve(systemConstants);
    return true;
  }

  /**
   * Converts normalized polynomial coefficients back to the original (x, y) scale.
   *
   * @param normCoeffs Solved coefficients in ascending power order:
   *                   v = normCoeffs[0] + normCoeffs[1]*u + normCoeffs[2]*u^2 + ...
   * @param xMean      Mean of original x values
   * @param yMean      Mean of original y values
   * @param hx         max(|x - xMean|)
   * @param hy         max(|y - yMean|)
   * @return Unnormalized coefficients in ascending power order:
   *         y = coeffs[0] + coeffs[1]*x + coeffs[2]*x^2 + ...
   */
  public static double[] unnormalizeCoefficients(
      double[] normCoeffs, double xMean, double yMean, double hx, double hy) {
    int n = normCoeffs.length;
    double[] unnormCoeffs = new double[n];

    // holds polynomial coefficients of (x - xMean)^k in ascending powers of x
    double[] termPoly = new double[n];
    termPoly[0] = 1.0;

    double hxPow = 1.0; // tracks hx^k

    for (int k = 0; k < n; k++) {
      double scale = (normCoeffs[k] * hy) / hxPow;

      // accumulate contribution of c_k * hy * ((x - xMean) / hx)^k
      for (int m = 0; m <= k; m++) {
        unnormCoeffs[m] += scale * termPoly[m];
      }

      // multiply termPoly by (x - xMean) to prepare (x - xMean)^(k + 1)
      if (k + 1 < n) {
        for (int m = k + 1; m >= 1; m--) {
          termPoly[m] = termPoly[m - 1] - xMean * termPoly[m];
        }
        termPoly[0] *= -xMean;
        hxPow *= hx;
      }
    }

    unnormCoeffs[0] += yMean;
    return unnormCoeffs;
  }
}

/*
 * Open Source Physics software is free software; you can redistribute
 * it and/or modify it under the terms of the GNU General Public License (GPL) as
 * published by the Free Software Foundation; either version 2 of the License,
 * or(at your option) any later version.

 * Code that uses any portion of the code in the org.opensourcephysics package
 * or any subpackage (subdirectory) of this package must must also be be released
 * under the GNU GPL license.
 *
 * This software is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston MA 02111-1307 USA
 * or view the license online at http://www.gnu.org/copyleft/gpl.html
 *
 * Copyright (c) 2026  The Open Source Physics project
 *                     http://www.opensourcephysics.org
 */
