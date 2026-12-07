/*
 * Open Source Physics software is free software as described near the bottom of this code file.
 *
 * For additional information and documentation on Open Source Physics please see:
 * <http://www.opensourcephysics.org/>
 */

package org.opensourcephysics.tools;

import java.util.BitSet;

import org.opensourcephysics.controls.XML;
import org.opensourcephysics.controls.XMLControl;
import org.opensourcephysics.controls.XMLLoader;
import org.opensourcephysics.numerics.Function;
import org.opensourcephysics.numerics.MultiVarFunction;
import org.opensourcephysics.numerics.ParsedMultiVarFunction;
import org.opensourcephysics.numerics.ParserException;
import org.opensourcephysics.numerics.SuryonoParser;
import org.opensourcephysics.tools.FunctionEditor.FObject;

/**
 * A known function for which the expression and parameters are user-editable.
 * UserFunction and KnownPolynomial
 *
 * @author Douglas Brown
 */
public class UserFunction extends Function.DVal implements FObject, KnownFunction, MultiVarFunction, Cloneable {
	// static constants

	protected final static String[] dummyVars = { "'", "@", //$NON-NLS-1$ //$NON-NLS-2$
			"`", "~", "#" }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
	// instance fields
	protected Function.DVal[] dvals = new Function.DVal[20];
	protected int nParams;
	//protected String[] functionNames = new String[0];
	protected String[] vars = { "x" }; //$NON-NLS-1$
	protected UserFunction[] references = new UserFunction[0];
	protected boolean nameEditable = true;

	private double[] temp, temp1 = new double[1];

	protected MultiVarFunction myFunction;
	protected KnownPolynomial polynomial;

	public BitSet myFunctions;
	
	private String dummyInputString = SuryonoParser.NULL; //$NON-NLS-1$
	private String clearExpr;
	private String clearInput;
	private String paddedExpr;
	private String paddedInput;
	/**
	 * the "0" expression
	 */
	private boolean isNull;
	private boolean polynomialDisabled;
	
	
	/**
	 * Constructor.
	 *
	 * @param name the function name
	 */
	public UserFunction(String name) {
		this(name, Double.NaN, null);
		setName(name);
		try {
			myFunction = new ParsedMultiVarFunction(SuryonoParser.NULL, new String[0], false, null); //$NON-NLS-1$
		} catch (ParserException ex) {
			/** empty block */
		}
	}

	public UserFunction(String name, double value, String descr) {
		super(name, value, descr);
	}
	
	public UserFunction(Function.DVal d) {
		super(d);
	}

	/**
	 * A function with non-editable name and initial "0" expression for all particle models.
	 * 
	 * @param name
	 * @param funcVars
	 * @param description
	 */
	public UserFunction(String name, String[] funcVars, String description) {
		this(name, Double.NaN, description);
		setNameEditable(false);
		setExpression(SuryonoParser.NULL, funcVars);
		setDescription(description);		
	}
	
	/**
	 * Constructor that copies a KnownPolynomial.
	 *
	 * @param poly the KnownPolynomial
	 */
	public UserFunction(KnownPolynomial poly, String var) {
		this(poly.getName());
		if (var == null) {
			// from FitBuilder
			var = "x";
			polynomial = poly;
			setDescription(poly.getDescription());
		} else {
			// from DatasetCurveFitter via KnownPolynomial.newUserFunction(var)
			// BH!? leaving this.polynomial out? not creating the description?
		}
		// set up parameters, reversing order
		// PolyClone reverses the values of coefficients to their standard order
		setParameters(poly.dvals);
		setExpression(poly.getExpression(var), new String[] { var });
	}

	/**
	 * Gets the name.
	 *
	 * @return the name
	 */
	@Override
	public String getName() {
		return name;
	}

	/**
	 * Sets the name.
	 *
	 * @param name the name
	 */
	@Override
	public void setName(String name) {
		if (!isNameEditable()) {
			return;
		}
		this.name = name;
	}

	/**
	 * Returns true if the name is user-editable.
	 *
	 * @return true if editable
	 */
	public boolean isNameEditable() {
		return nameEditable;
	}

	/**
	 * Sets the name editable property -- only for clone and createObject.
	 *
	 * @param editable true if editable
	 */
	public void setNameEditable(boolean editable) {
		nameEditable = editable;
	}

	/**
	 * Gets the current independent variable.
	 *
	 * @return the variable name
	 */
	public String getIndependentVariable() {
		return vars[0];
	}

	/**
	 * Gets the current independent variables.
	 *
	 * @return the variable names
	 */
	public String[] getIndependentVariables() {
		return vars;
	}

	/**
	 * Gets the expression, removing all dummy variables
	 *
	 * @return the expression
	 */
	public String getInputString() {
		return clearInput;
	}


	/**
	 * Gets the expression using the current variables, without dummy variables
	 *
	 * @return the expression
	 */
	public String getExpression() {
		return (clearExpr == null ? generateExpressionForVars() : clearExpr);
	}
	
	/**
	 * Gets the expression and sets the independent variable.
	 *
	 * @param indepVarName the name of the independent variable
	 * @return the expression
	 */
	@Override
	public String getExpression(String indepVarName) {
		return getExpression(new String[] { indepVarName });
	}

	/**
	 * Gets the expression and sets the independent variables.
	 *
	 * @param varNames the name of the independent variables
	 * @return the expression
	 */
	public String getExpression(String[] varNames) {
		vars = varNames;
		return generateExpressionForVars();
	}

	/**
	 * Gets the full expression using the current variables, replacing all
	 * references with their full expressions in parentheses
	 *
	 * @param varNames the name of the independent variables
	 * @return the expression
	 */
	public String getFullExpression(String[] varNames) {
		getExpression(varNames);
		String s = paddedExpr;
		for (int i = 0, n = references.length; i < n; i++) {
			UserFunction f = references[i];
			s = replaceAllWords(s, f.getName(), "(" + f.getFullExpression(varNames) + ")"); //$NON-NLS-1$//$NON-NLS-2$
		}
		return s.replaceAll(" ", "");
	}

	public boolean setExpression(String exp, String[] vars) {
		return setExpression(exp, vars, null);
	}

	/**
	 * Sets the expression.
	 *
	 * @param exp  a parsable expression of the parameters and variables
	 * @param vars the names of the independent variables
	 * @return true if successfully parsed
	 */
	public boolean setExpression(String exp, String[] vars, BitSet myFunctions) {

		this.myFunctions = myFunctions;
		paddedInput = exp;
		clearInput = exp = exp.replaceAll(" ", "");
		isNull = (exp.equals(SuryonoParser.NULL));

		String[] names = setVariables(vars);

		// add padding around all names -- disallowing <number or .>E as in "5E0"
		boolean hasDummy = false;
		if (!isNull) {				
			exp = padNames(exp);
			// replace dependents
			for (int i = 0; i < vars.length; i++) {
				hasDummy = (hasDummy || exp.indexOf(dummyVars[i]) >= 0);
				exp = exp.replaceAll(" " + vars[i] + " ", " " + dummyVars[i] + " ");
			}
		}
		dummyInputString = exp; // for cloning only
		// try to parse expression
		try {
			ParsedMultiVarFunction f = new ParsedMultiVarFunction(exp, names, false, myFunctions);
			myFunction = f;
			this.myFunctions = f.getFunctions();			
			// successful, so save expression unless it contains "="
			if (isNull || exp.indexOf("=") < 0) { //$NON-NLS-1$
				if (hasDummy) {
					generateExpressionForVars();
				} else {
					// being equal is the test for isValid()
					clearExpr = clearInput;
				}
				return true;
			}
		} catch (ParserException ex) {
			try {
				// Note that any constants or unidentified variables will cause this condition.
				System.err.println("UF " + exp + " " + myFunctions);
				ParsedMultiVarFunction f = new ParsedMultiVarFunction(SuryonoParser.NULL, names, false, null); //$NON-NLS-1$
				myFunction = f;
				myFunctions = f.getFunctions();
				System.err.println("UF " + exp + " " + myFunctions);
			} catch (ParserException ex2) {
				/** empty block */
			}
			clearExpr = SuryonoParser.NULL; //$NON-NLS-1$
		}
		return false;
	}

	private String[] setVariables(String[] vars) {
		this.vars = vars;
		String[] names = new String[vars.length + nParams + references.length];
		int pt = 0;
		for (int i = 0; i < vars.length; i++) {
			names[pt++] = dummyVars[i];
		}
		for (int i = 0; i < nParams; i++) {
			names[pt++] = dvals[i].name;
		}
		for (int i = 0; i < references.length; i++) {
			names[pt++] = references[i].name;
		}
		return names;
	}

	@Override
	public BitSet getFunctions() {
		return ((ParsedMultiVarFunction) myFunction).getFunctions();
	}
	
//	private String[] setVariables(String[] vars) {
//		this.vars = vars;
//		String[] names = new String[vars.length + paramNames.length + references.length];
//		for (int i = 0; i < vars.length; i++) {
//			names[i] = dummyVars[i];
//		}
//		for (int i = 0; i < paramNames.length; i++) {
//			names[i + vars.length] = paramNames[i];
//		}
//		for (int i = 0; i < references.length; i++) {
//			names[i + vars.length + paramNames.length] = references[i].getName();
//		}
//		return names;
//	}
//
	private String generateExpressionForVars() {
		String exp = dummyInputString;
		// clarify expression
		// maybe just from a clone?
		// user can use ` for y if they desire, I guess
		for (int i = 0; i < vars.length; i++) {
			exp = exp.replaceAll(dummyVars[i], vars[i]);
		}
		
		paddedExpr = exp;
		// being equal is the test for isValid()
		return clearInput = clearExpr = exp.replaceAll(" ", "");
	}

	/**
	 * Gets the parameter count.
	 * 
	 * @return the number of parameters
	 */
	@Override
	public int getParameterCount() {
		return nParams;
	}

	@Override
	public KnownPolynomial getPolynomial() {
		return (polynomialDisabled ? null : polynomial);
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
	 * Gets a parameter value.
	 *
	 * @param i the parameter index
	 * @return the value of the parameter
	 */
	@Override
	public double getParameterValue(int i) {
		return dvals[i].value;
	}

	/**
	 * Sets a parameter value.
	 *
	 * @param i     the parameter index
	 * @param value the value
	 */
	@Override
	public void setParameterValue(int i, double value) {
		dvals[i].value = value;
	}


	/**
	 * Sets the parameters.
	 *
	 * @param names        the parameter names
	 * @param values       the parameter values
	 * @param descriptions the parameter descriptions
	 */
	@Override
	public void setParameters(String[] names, double[] values, String[] descriptions) {
		nParams = names.length;
		dvals = new Function.DVal[nParams];
		for (int i = 0; i < nParams; i++) {
			dvals[i] = new Function.DVal(names[i], values[i], (descriptions == null ? null : descriptions[i]));
		}
		temp = new double[2 * values.length];
	}

	/**
	 * Sets the parameters of reference functions to those of this function.
	 */
	public void updateReferenceParameters() {
		for (int i = 0, n = references.length; i < n; i++) {
			UserFunction next = references[i];
			next.setParameters(dvals);
			next.updateReferenceParameters();
		}
	}

	/**
	 * Sets the reference functions.
	 *
	 * @param functions the functions referenced by this one
	 */
	public void setReferences(UserFunction[] functions) {
		references = new UserFunction[functions.length];
		for (int i = references.length; --i >= 0;)
			references[i] = new UserFunction(functions[i]);
	}

	/**
	 * Gets the description of this function. May return null.
	 *
	 * @return the description
	 */
	@Override
	public String getDescription() {
		return description;
	}

	/**
	 * Sets the description of this function.
	 *
	 * @param desc the description
	 */
	@Override
	public void setDescription(String desc) {
		description = desc;
	}

	/**
	 * Gets a parameter description. May be null.
	 *
	 * @param i the parameter index
	 * @return the description of the parameter (may be null)
	 */
	@Override
	public String getParameterDescription(int i) {
		return dvals[i].description;
	}

//	/**
//	 * Returns function names. Added by D. Brown 10 Dec 2015
//	 *
//	 * @return array of parser function names
//	 */
//	public String[] getFunctionNames() {
//		return functionNames;
//	}

	/**
	 * Evaluates the function for a single variable x.
	 * 
	 * evaluates [x,---params---,---references---]
	 *
	 * @param x
	 * @return f(x)
	 */
	@Override
	public double evaluate(double x) {
		if (myFunction == null) {
			return Double.NaN;
		}
		temp1[0] = x;
		setTemp(temp1);
		return myFunction.evaluate(temp);
	}

	/**
	 * Evaluates the function for a variables array xy.
	 * 
	 * evaluates [---xy---,---params---,---references---]
	 * 
	 *
	 * @param xy
	 * @return f(x,y)
	 */
	@Override
	public double evaluate(double[] xy) {
		if (myFunction == null) {
			return Double.NaN;
		}
		setTemp(xy);
		return myFunction.evaluate(temp);
	}

	/**
	 * 
	 * @param xy
	 * @return
	 */
	public double evaluateMyVal(double[] xy) {
		// only called from DynamicParticle.getXYForces?
		if (myFunction == null) {
			return Double.NaN;
		}
		if (isNull)
			return 0;
		if (Double.isNaN(value)) {
			setTemp(xy);
			value = myFunction.evaluate(temp);
		}
		return value;
	}

	private void setTemp(double[] xy) {
		ensureBufferLength(xy.length);
		int pt = 0;
		for (int i = 0; i < xy.length; i++) {
			temp[pt++] = xy[i];
		}
		for (int i = 0; i < nParams; i++) {
			temp[pt++] = dvals[i].value;
		}
		for (int n = references.length, i = 0; i < n;) {
			temp[pt++] = references[i++].evaluateMyVal(xy);
		}
	}

	public void clear() {
		value  = Double.NaN;
		for (int i = references.length; --i >= 0;) {
			 references[i].clear();
		}

	}

	private void ensureBufferLength(int xLen) {
		int n = xLen + nParams + references.length;
		if (temp == null || temp.length < n)
			temp = new double[n];
	}

	/**
	 * Determines if last evaluation resulted in NaN.
	 *
	 * @return true if result was converted from NaN to zero
	 */
	@Override
	public boolean evaluatedToNaN() {
		return (!isNull && myFunction != null && myFunction.evaluatedToNaN());
	}

	/**
	 * Returns a clone of this UserFunction.
	 *
	 * @return the clone
	 */
	@Override
	public UserFunction clone() {
		UserFunction clone = new UserFunction(name);
		return cloneTo(clone);
	}

	public UserFunction cloneTo(UserFunction clone) {
		clone.setDescription(description);
		clone.setNameEditable(nameEditable);
		clone.setParameters(dvals);
		UserFunction[] refs = new UserFunction[references.length];
		for (int i = 0; i < refs.length; i++) {
			refs[i] = references[i].clone();
		}
		clone.setReferences(refs);
		clone.myFunctions = (BitSet) myFunctions.clone();
		clone.setExpression(dummyInputString, vars);
		clone.polynomial = (polynomial == null ? null : polynomial.clone());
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
		if (!(f instanceof UserFunction))
			return false;
		UserFunction uf = (UserFunction) f;
		if (!getName().equals(uf.getName()))
			return false;
		if (getInputString() != null && !getInputString().equals(uf.getInputString()))
			return false;
		int n = getParameterCount();
		if (n != uf.getParameterCount())
			return false;
		for (int i = 0; i < n; i++) {
			if (!getParameterName(i).equals(uf.getParameterName(i)))
				return false;
		}
		// Q: references?

		// ignore descriptions and parameter values
		return true;
	}

	@Override
	public int hashCode() {
		int h = 0;
		h |= name.hashCode();
		int n = getParameterCount();
		for (int i = 0; i < n; i++) {
			h |= getParameterName(i).hashCode();
		}
		return h;
	}
	/**
	 * Updates the associated polynomial, if any, with this functions current
	 * properties.
	 * 
	 * @return true if updated
	 */
	public boolean updatePolynomial(boolean isAll) {
		if (polynomial == null)
			return false;
		if (isAll) {
		// update name and description
			// see if function name is different than default polynomial name
			polynomial.setName(this.getName());
		polynomial.setDescription(this.getDescription());
		}
		// update parameters
		polynomial.setParameters(dvals);
		return true;
	}

	/**
	 * Replaces a parameter name with a new one in the function expression.
	 *
	 * @param oldName the existing parameter name
	 * @param newName the new parameter name
	 * @return the modified expression, or null if failed
	 */
	protected String replaceParameterNameInExpression(String oldName, String newName) {
		String exp = replaceAllWords(paddedInput, oldName, newName);
		return (exp != null && setExpression(exp, getIndependentVariables()) ? exp : null);
	}

	public static String padNames(String exp) {
		// but not 5.0E3 or 5.0E-3
//		return exp.replaceAll("([A-Za-z_θω]\\w*)", " $1 ").replaceAll("([0123456789\\.]) ([eE])", "$1$2");
		return exp.replaceAll("([A-Za-z_θω]\\w*)", " $1 ")
				.replaceAll("([0123456789\\.]) ([eE])", "$1$2")
				.replaceAll("([eE]) ([-+])", "$1$2");
	}

	/**
	 * Safe replaceAll for expressions.
	 * 
	 * Pad full words (starting with a letter or _ and continuing with letter,
	 * number, or _) with spaces, replace full words, remove all spaces.
	 * 
	 * @param paddedExp
	 * @param key
	 * @param rep
	 * @return
	 */
	private static String replaceAllWords(String paddedExp, String key, String rep) {
		// replace full words
		return paddedExp.replaceAll(" " + key + " ", " " + rep + " ");
	}

	public static boolean containsWord(String paddedExp, String key) {
		return (paddedExp.indexOf(" " + key + " ") >= 0);
	}

	/**
	 * Returns the XML.ObjectLoader for this class.
	 *
	 * @return the object loader
	 */
	public static XML.ObjectLoader getLoader() {
		return new Loader();
	}

	/**
	 * A class to save and load UserFunction data in an XMLControl.
	 */
	protected static class Loader extends XMLLoader {
		@Override
		public void saveObject(XMLControl control, Object obj) {
			UserFunction f = (UserFunction) obj;
			control.setValue("name", f.getName()); //$NON-NLS-1$
			control.setValue("description", f.getDescription()); //$NON-NLS-1$
			control.setValue("name_editable", f.isNameEditable()); //$NON-NLS-1$
			control.setValue("parameter_names", f.getParamNames()); //$NON-NLS-1$
			control.setValue("parameter_values", f.getParamValues()); //$NON-NLS-1$
			control.setValue("parameter_descriptions", f.getParamDescriptions()); //$NON-NLS-1$
			control.setValue("variables", f.getIndependentVariables()); //$NON-NLS-1$
			control.setValue("expression", f.getInputString()); //$NON-NLS-1$
			if (f.polynomial != null) {
				control.setValue("polynomial", f.polynomial.getCoefficients()); //$NON-NLS-1$
			}
		}

		@Override
		public Object createObject(XMLControl control) {
			String name = control.getString("name"); //$NON-NLS-1$
			return new UserFunction(name);
		}

		@Override
		public Object loadObject(XMLControl control, Object obj) {
			UserFunction f = (UserFunction) obj;
			f.setName(control.getString("name")); //$NON-NLS-1$
			f.setDescription(control.getString("description")); //$NON-NLS-1$
			if (control.getPropertyNamesRaw().contains("name_editable")) { //$NON-NLS-1$
				f.setNameEditable(control.getBoolean("name_editable")); //$NON-NLS-1$
			}
			String[] names = (String[]) control.getObject("parameter_names"); //$NON-NLS-1$
			if (names != null) {
				double[] values = (double[]) control.getObject("parameter_values"); //$NON-NLS-1$
				String[] desc = (String[]) control.getObject("parameter_descriptions"); //$NON-NLS-1$
				f.setParameters(names, values, desc);
			}
			String[] vars = (String[]) control.getObject("variables"); //$NON-NLS-1$
			if (vars == null) { // for legacy code
				String var = control.getString("variable"); //$NON-NLS-1$
				vars = new String[] { var };
			}
			f.setExpression(control.getString("expression"), vars); //$NON-NLS-1$
			double[] coeff = (double[]) control.getObject("polynomial"); //$NON-NLS-1$
			if (coeff != null) {
				f.polynomial = new KnownPolynomial(coeff);
			}
			return obj;
		}

	}

	public Object getParamDescriptions() {
		String[] names = new String[nParams];
		boolean ok = false;
		for (int i = 0; i < nParams; i++) {
			if (dvals[i] != null) {
				names[i] = dvals[i].description;
				ok = true;
			}
		}
		return (ok ? names : null);
	}

	public Object getParamValues() {
		double[] values = new double[nParams];
		boolean ok = false;
		for (int i = 0; i < nParams; i++) {
			double d = dvals[i].value;
			if (!Double.isNaN(d)) {
				ok = true;
			}
			values[i] = d;
		}
		return (ok ? values : null);
	}

	public String[] getParamNames() {
		String[] names = new String[nParams];
		boolean ok = false;
		for (int i = 0; i < nParams; i++) {
			if (dvals[i] != null) {
				names[i] = dvals[i].name;
				ok = true;
			}
		}
		return (ok ? names : null);
	}

	public boolean isValid() {
		// BH Q: should isValid be any expression that has no dummy variables?
		return clearExpr == clearInput;
	}

	@Override
	public UserFunction newUserFunction(String var) {
		return clone();
	}

	@Override
	public void setDVal(int ptParam, double paramVal) {
		dvals[ptParam].value = paramVal;
	}

	@Override
	public void setParameters(Function.DVal[] dvals) {
		nParams = 0;
		for (int i = 0; i < dvals.length; i++) {
			if (dvals[i] == null || dvals[i].name == null)
				continue;
			this.dvals[i] = new DVal(dvals[i]);
			nParams++;
		}
	}

	@Override
	public String toString() {
		return "[UserFunction " + name + " = " + myFunction.toString() + "]";
	}

	@Override
	public Function.DVal[] getDVals() {
		return dvals;
	}

	public void setFunction(KnownFunction f) {
		myFunction = f.getMyFunction();
	}

	@Override
	public MultiVarFunction getMyFunction() {
		return myFunction;
	}

	
	static public void main(String[] args) {
		UserFunction uf;
		double d;
		uf = new UserFunction("test1");
		uf.setParameters(new String[] {"A",  "B"}, new double[] {1,3}, null);
		uf.setExpression("A+B*x", new String[]{ "x" });
		d = uf.evaluateMyVal(new double[] {20} );
		System.out.println(d);
		uf = new UserFunction("test2");
		uf.setParameters(new String[] {"A", "B"}, new double[] {1,3}, null);
		uf.setExpression("A*x+B*y", new String[]{ "x" , "y"});
		d = uf.evaluateMyVal(new double[] {4, 7});
		System.out.println(d);		
		
	}

	public static UserFunction wrapPolynomial(KnownPolynomial poly) {
		UserFunction uf = new UserFunction(poly.getName());
		uf.polynomial = poly;
		uf.dvals = poly.dvals;
		uf.myFunction = poly;
		uf.nParams = uf.dvals.length;
		uf.clearExpr = poly.toString();
		return uf;
	}

	public void setPolynomialEnabled(boolean isEnabled) {
		polynomialDisabled = !isEnabled;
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
