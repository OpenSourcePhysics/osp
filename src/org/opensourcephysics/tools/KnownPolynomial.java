/*
 * Open Source Physics software is free software as described near the bottom of this code file.
 *
 * For additional information and documentation on Open Source Physics please see:
 * <http://www.opensourcephysics.org/>
 */

package org.opensourcephysics.tools;

import java.util.Arrays;
import java.util.BitSet;

import org.opensourcephysics.numerics.MultiVarFunction;
import org.opensourcephysics.numerics.PolynomialLeastSquareFit;

/**
 * A polynomial that implements KnownFunction. Limited to degree 5 or less.
 * 
 * Note that coefficients 
 */
public class KnownPolynomial extends PolynomialLeastSquareFit implements KnownFunction {

	private final static String[] params = { "A", "B", "C", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
			"D", "E", "F" }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

	DVal[] dvals;
	
	private int nParams;

	
	KnownPolynomial(double[] xdata, double[] ydata, int degree) {
		super(xdata, ydata, degree);
	}

	public KnownPolynomial(double[] coeffs) {
		super(coeffs);
		nParams = coeffs.length;
		dvals = new DVal[nParams];
		for (int i = nParams; --i >= 0;) {
			String name = (i < 6 ? params[i] : "" + (char)(((int) 'A') + i));
			dvals[i] = new DVal(name, coeffs[nParams - 1 - i], null);
		}
	}

	/**
	 * Gets the parameter count.
	 * 
	 * @return the number of parameters
	 */
	@Override
	public int getParameterCount() {
		return coefficients.length;
	}

	/**
	 * Gets a parameter name.
	 *
	 * @param i the parameter index
	 * @return the name of the parameter
	 */
	@Override
	public String getParameterName(int i) {
		return dvals[i].name;
	}

	/**
	 * Gets a parameter description. May be null.
	 *
	 * @param i the parameter index
	 * @return the description of the parameter (may be null)
	 */
	@Override
	public String getParameterDescription(int i) {
		String s = dvals[i].description;
		if (s == null && i < 2 && coefficients.length == 2)
			s = (i == 0 ? ToolsRes.getString("Function.Parameter.Slope.Description")
					: ToolsRes.getString("Function.Parameter.Intercept.Description")); //$NON-NLS-1$
		return s;
	}

	/**
	 * Gets a parameter value.
	 *
	 * @param i the parameter index
	 * @return the value of the parameter
	 */
	@Override
	public double getParameterValue(int i) {
		return coefficients[coefficients.length - i - 1];
	}

	/**
	 * Sets a parameter value. 
	 * 
	 *
	 * @param i     the parameter index, reversed here because of c3x^3 + c2x^2 + c1x
	 * @param value the value
	 */
	@Override
	public void setParameterValue(int i, double value) {
		if (Double.isNaN(value))
			return;
		coefficients[coefficients.length - i - 1] = dvals[i].value = value;
	}

	/**
	 * Sets the parameters.
	 *
	 * @param names        the parameter names (may be null)
	 * @param values       the parameter values (may be null)
	 * @param descriptions the parameter descriptions (may be null)
	 */
	@Override
	public void setParameters(String[] names, double[] values, String[] descriptions) {
		for (int i = 0; i < coefficients.length; i++) {
			if (names != null && names.length > i && names[i] != null && "".equals(names[i].trim())) { //$NON-NLS-1$
				dvals[i].name = names[i];
			}
			if (values != null && values.length > i) { // $NON-NLS-1$
				dvals[i].value = values[i];
			}
			if (descriptions != null && descriptions.length > i)
				dvals[i].description = descriptions[i];
			else
				dvals[i].description = null;

		}
	}

	@Override
	public void setParameters(DVal[] dvals) {
		nParams = dvals.length;
		for (int i = 0; i < nParams; i++) {
			if (dvals[i] == null || dvals[i].name == null)
				continue;
			this.dvals[i] = new DVal(dvals[i]);
			coefficients[nParams - 1 - i] = dvals[i].value;
		}
	}

	/**
	 * Gets the expression. [c0, c1, c2] t gives c2*t^2 + c1*t + c0
	 * 
	 *
	 * @param indepVarName the name of the independent variable
	 * @return the equation expression
	 */
	@Override
	public String getExpression(String indepVarName) {
		StringBuffer eqn = new StringBuffer();
		int end = coefficients.length - 1;
		for (int i = 0; i <= end; i++) {
			eqn.append(getParameterName(i));
			if (end > i) {
				eqn.append("*"); //$NON-NLS-1$
				eqn.append(indepVarName);
				if (end > i + 1) {
					eqn.append("^"); //$NON-NLS-1$
					eqn.append(end - i);
				}
				eqn.append(" + "); //$NON-NLS-1$
			}
		}
		return eqn.toString();
	}

	/**
	 * Gets the name of the function.
	 *
	 * @return the name
	 */
	@Override
	public String getName() {
		if (name != null)
			return name;
		return "Poly" + (getParameterCount() - 1); //$NON-NLS-1$
	}

	/**
	 * Sets the name of the function.
	 *
	 * @param aName the name
	 */
	@Override
	public void setName(String aName) {
		if (aName != null && !"".equals(aName.trim())) { //$NON-NLS-1$
			name = aName;
		}
	}

	/**
	 * Gets the description of the function.
	 *
	 * @return the description
	 */
	@Override
	public String getDescription() {
		if (description != null && !"".equals(description.trim())) //$NON-NLS-1$
			return description;
		return ToolsRes.getString("KnownPolynomial.Description") + " " + (getParameterCount() - 1); //$NON-NLS-1$ //$NON-NLS-2$
	}

	/**
	 * Sets the description of the function.
	 *
	 * @param aDescription the description
	 */
	@Override
	public void setDescription(String aDescription) {
		description = aDescription;
	}

	/**
	 * Gets a clone of this function.
	 *
	 * @return the clone
	 */
	@Override
	public KnownPolynomial clone() {
		KnownPolynomial clone = new KnownPolynomial(coefficients);

		// set name and description
		clone.setName(getName());
		clone.setDescription(getDescription());

		// set parameters
		int n = coefficients.length;
		DVal[] newVals = new DVal[n];
		for (int i = n; --i >= 0;) {
			newVals[i] = new DVal(dvals[i]);
		}
		clone.dvals = newVals;
		clone.coefficients = coefficients.clone();
		return clone;
	}

	/**
	 * Determines if another KnownFunction is the same as this one.
	 *
	 * @param f the KnownFunction to test
	 * @return true if equal
	 */
	@Override
	public boolean equals(Object f) {
		if (!(f instanceof KnownPolynomial))
			return false;
		KnownPolynomial poly = (KnownPolynomial) f;
		int n = getParameterCount();
		if (n != poly.getParameterCount())
			return false;
		for (int i = 0; i < n; i++) {
			if (!getParameterName(i).equals(poly.getParameterName(i)))
				return false;
		}
		// ignore descriptions and parameter values
		return true;
	}

	@Override
	public int hashCode() {
		int h = 0;
		int n = getParameterCount();
		for (int i = 0; i < n; i++) {
			h |= getParameterName(i).hashCode();
		}
		return h;
	}
	@Override
	public String toString() {
		return "KnownPolynomial: " + getExpression("<x>"); 
	}

	/** 
	 * Convert KnownPolynomial to UserFunction
	 * 
	 * From DatasetCurveFitter
	 * 
	 * Does NOT set uf.polynomial to this and does NOT set uf.description.
	 * BH!? is that what is desired? 
	 * 
	 */
	@Override
	public UserFunction newUserFunction(String var) {
	  return new UserFunction(this, var);
	}

	private static BitSet bsNone = new BitSet();
	
	@Override
	public BitSet getFunctions() {
		// TODO Auto-generated method stub
		return bsNone;
	}

	@Override
	public void setDVal(int i, double value) {
		coefficients[nParams - 1 - i] = dvals[i].value = value;
	}

	@Override
	public void fitData(double[] x, double[] y) {
		super.fitData(x, y);
		for (int i = 0; i < nParams; i++) {
			dvals[i].value = coefficients[nParams - 1 - i];
		}
//		System.err.println("KP " + Arrays.toString(dvals));
	}

	@Override
	public DVal[] getDVals() {
		return dvals;
	}

	@Override
	public MultiVarFunction getMyFunction() {
		return this;
	}

	@Override
	public KnownPolynomial getPolynomial() {
		return this;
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
