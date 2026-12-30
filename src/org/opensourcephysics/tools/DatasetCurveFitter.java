/*
 * Open Source Physics software is free software as described near the bottom of this code file.
 *
 * For additional information and documentation on Open Source Physics please see:
 * <http://www.opensourcephysics.org/>
 */

package org.opensourcephysics.tools;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.EventObject;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import javax.swing.AbstractCellEditor;
import javax.swing.AbstractSpinnerModel;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.ListCellRenderer;
import javax.swing.LookAndFeel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.MouseInputAdapter;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;

import org.opensourcephysics.display.CellBorder;
import org.opensourcephysics.display.ColorIcon;
import org.opensourcephysics.display.Dataset;
import org.opensourcephysics.display.FunctionDrawer;
import org.opensourcephysics.display.GUIUtils;
import org.opensourcephysics.display.MessageDrawable;
import org.opensourcephysics.display.OSPRuntime;
import org.opensourcephysics.display.TeXParser;
import org.opensourcephysics.display.UncertainFunctionDrawer;
import org.opensourcephysics.media.core.NumberField;
import org.opensourcephysics.numerics.Function.DVal;
import org.opensourcephysics.numerics.HessianMinimize;
import org.opensourcephysics.numerics.LUPDecomposition;
import org.opensourcephysics.numerics.MultiVarFunction;

/**
 * A panel that displays and controls functional curve fits to a Dataset.
 * 
 * 
 * This modification introduces the concept of a fitting "state" and FitState
 * class objects. The key element of those is the DVal[] params array, which is
 * actually a direct second reference to UserFunction.dvals array itself. Simply
 * changing a value in this array causes the UserFunction.evaluate(x) method to
 * use that new value instead of the original.
 * 
 * The FitState class has a number of useful methods that are all used at one
 * point or another, including:
 * 
 * double evaluate(double x)
 * 
 * double[] getUnfixedParameters()
 * 
 * KnownPolynomial getPolynomial()
 * 
 * void fixValue(int i, double paramVal)
 * 
 * void restore()
 * 
 * void save()
 * 
 * void setUnfixedParameterValues(double[] a)
 * 
 * void updateUserFunction(FitState state)
 * 
 * void updateValues()
 * 
 * Thus, all we are doing here is modifying the state of the UserFunction used
 * for fitting. This simplifies the objective considerably. To "fix" a
 * parameter, we simply set that parameter to a fixed value and mark that
 * parameter with a BitSet FitState.bsFixed. The free dimension FitState.dim is
 * then just
 * 
 * dim = FitState.paramCount - FitState.bsFixed.cardinality()
 * 
 * When we modify just the unfixed values, say the first and the third, with [b,
 * c], all we are doing is copying that array into the DVal[i].value field,
 * skipping the BitSet value array indices that are fixed.
 * 
 * Using DVal objects to hold variable and parameter information in
 * UserFunction, we can avoid the need to do multiple parsing of String
 * expressions just to create new partially fixed fucntions.
 * 
 * One UserFunction or KnownPolynomial can do the full job. No changes except
 * for DVal.value. No need to recreate any objects at all.
 * 
 * @author Douglas Brown (ver 1.0)
 * @author Bob Hanson (ver 2.0)
 * @version 2.0
 */
@SuppressWarnings("serial")
public class DatasetCurveFitter extends JPanel {

	private static boolean testing = false;

	public static final String PROPERTY_DATASETCURVEFITTER_CHANGED = "changed";
	public static final String PROPERTY_DATASETCURVEFITTER_DRAWER = "drawer";
	public static final String PROPERTY_DATASETCURVEFITTER_FIT = "fit";

	// static fields
	public static boolean isFixedDecimalFormat = false;

	/** defaultFits are available in every instance */
	static final String FIT_EXP = "Exponential";
	static final String FIT_LOG = "Log";
	static final String FIT_SIN = "Sinusoid";
	static final String FIT_DAMPED = "DampedSine";
	static final String FIT_GAUSS = "Gaussian";
	static final String FIT_POWER = "Power";
	static final String FIT_TEST = "TestFunction";
	static ArrayList<KnownFunction> defaultFits = new ArrayList<KnownFunction>();
	private final static Border labelBorder = BorderFactory.createEmptyBorder(0, 2, 0, 2);

	static {
		defaultFits.add(new KnownPolynomial(new double[2]));
		defaultFits.add(new KnownPolynomial(new double[3]));
		defaultFits.add(new KnownPolynomial(new double[4]));

		UserFunction f = new UserFunction(FIT_GAUSS); // $NON-NLS-1$
		f.setParameters(new String[] { "A", "B", "C" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
				new double[] { 1, 0, 1 },
				new String[] { ToolsRes.getString("Function.Parameter.PeakHeight.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.PeakPosition.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.GaussianRMSWidth.Description") }); //$NON-NLS-1$
		f.setExpression("A * exp(-(x-B)^2 / (2*C^2))", new String[] { "x" }); //$NON-NLS-1$ //$NON-NLS-2$
		f.setDescription(ToolsRes.getString("Function.Gaussian.Description")); //$NON-NLS-1$
		defaultFits.add(f);

		f = new UserFunction(FIT_EXP); // $NON-NLS-1$
		f.setParameters(new String[] { "A", "B", "C" }, //$NON-NLS-1$ //$NON-NLS-2$
				new double[] { 1, -1, 0 },
				new String[] { ToolsRes.getString("Function.Parameter.Magnitude.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.ExponentialMultiplier.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.Offset.Description") }); //$NON-NLS-1$
		f.setExpression("A * exp(B*x) + C", new String[] { "x" }); //$NON-NLS-1$ //$NON-NLS-2$
		f.setDescription(ToolsRes.getString("Function.Exponential.Description")); //$NON-NLS-1$
		defaultFits.add(f);

		f = new UserFunction(FIT_SIN); // $NON-NLS-1$
		f.setParameters(new String[] { "A", "B", "C", "D" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
				new double[] { 1, 1, 0, 0 },
				new String[] { ToolsRes.getString("Function.Parameter.Amplitude.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.Omega.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.Phase.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.Offset.Description") }); //$NON-NLS-1$
		f.setExpression("A * sin(B*x+C) + D", new String[] { "x" }); //$NON-NLS-1$ //$NON-NLS-2$
		f.setDescription(ToolsRes.getString("Function.Sinusoid.Description")); //$NON-NLS-1$
		defaultFits.add(f);

		f = new UserFunction(FIT_DAMPED); // $NON-NLS-1$
		f.setParameters(new String[] { "A", "B", "C", "D", "E" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
				new double[] { 1, 1, 0, 0, 0 },
				new String[] { ToolsRes.getString("Function.Parameter.Amplitude.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.Omega.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.Phase.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.Offset.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.ExponentialMultiplier.Description") }); //$NON-NLS-1$
		f.setExpression("A * exp(E*x) * sin(B*x + C) + D", new String[] { "x" }); //$NON-NLS-1$ //$NON-NLS-2$
		f.setDescription(ToolsRes.getString("Function.DampedSine.Description")); //$NON-NLS-1$
		defaultFits.add(f);

		f = new UserFunction(FIT_POWER); // $NON-NLS-1$
		f.setParameters(new String[] { "A", "B" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
				new double[] { 1, 1 }, new String[] { ToolsRes.getString("Function.Parameter.Coeff.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.Power.Description") }); //$NON-NLS-1$
		f.setExpression("A * x ^ B", new String[] { "x" }); //$NON-NLS-1$ //$NON-NLS-2$
		f.setDescription(ToolsRes.getString("Function.Power.Description")); //$NON-NLS-1$
		defaultFits.add(f);

		f = new UserFunction(FIT_LOG); // $NON-NLS-1$
		f.setParameters(new String[] { "A", "B" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
				new double[] { 1, 0 }, new String[] { ToolsRes.getString("Function.Parameter.Scale.Description"), //$NON-NLS-1$
						ToolsRes.getString("Function.Parameter.Offset.Description") }); //$NON-NLS-1$
		f.setExpression("A * ln(x) + B", new String[] { "x" }); //$NON-NLS-1$ //$NON-NLS-2$
		f.setDescription(ToolsRes.getString("Function.Log.Description")); //$NON-NLS-1$
		defaultFits.add(f);

	}

	private static KnownPolynomial logLine;
	private static KnownPolynomial powLine;
	private static KnownPolynomial sinLine;

	/** localFits contains local copies of all fits */
	private final static ArrayList<KnownFunction> localFits = new ArrayList<KnownFunction>();

	// instance fields

	private DataToolTab tab;
	protected FitBuilder fitBuilder;
	private Fitter fitter;
	private Dataset dataset; // the data to be fit
	private Map<String, KnownFunction> fitMap = new TreeMap<String, KnownFunction>();

	protected KnownFunction selectedFit;
	private BitSet bsUserFixed;

	private boolean refreshing;

	/**
	 * Exactly what does this mean?
	 */
	private boolean isActive;

	protected boolean autofit;

	private int fontLevel;

	// GUI (see below, after Fitter class definition)

	private UncertainFunctionDrawer drawer;

	private PropertyChangeListener fitListener;

	Color color = Color.MAGENTA;

	private JButton colorButton, closeButton;
	private JCheckBox autofitCheckBox;
	private JLabel fitLabel, eqnLabel, rmsLabel;
	private JToolBar fitBar, eqnBar, rmsBar;
	private JComboBox<String> fitDropDown;
	private JTextField eqnField;
	private DCFNumberField rmsField;
	private ParamTable paramTable;
	private JButton fitBuilderButton;
	protected JSplitPane splitPane;
	private JDialog colorDialog;

	/**
	 * A single constructor; a DatasetCurveFitter for the specified Dataset.
	 *
	 * @param data    the dataset
	 * @param builder the FitBuilder used for constructing custom fits
	 */
	public DatasetCurveFitter(Dataset data, FitBuilder builder) {
		dataset = data;
		fitBuilder = builder;
		createGUI();
		fitBuilder.removePropertyChangeListener(fitListener);
		fitBuilder.addPropertyChangeListener(fitListener);
	}

	/**
	 * A class to handle all fitting. A single "selectedFit" UserFuction or
	 * KnownPolynomial is the starting point.
	 * 
	 * @author Bob Hanson
	 *
	 */
	private static class Fitter {

		private static class FitPoint implements Comparable<FitPoint> {

			public int index;
			public final double x, y;

			public FitPoint(double x, double y) {
				this.x = x;
				this.y = y;
			}

			@Override
			public int hashCode() {
				long bits = java.lang.Double.doubleToLongBits(x);
				return (((int) bits) ^ ((int) (bits >> 32)));
			}

			@Override
			public boolean equals(Object o) {
				return ((o instanceof FitPoint) && ((FitPoint) o).x == x);
			}

			@Override
			public int compareTo(FitPoint o) {
				return (x < o.x ? -1 : x > o.x ? 1 : 0);
			}
		}

		final private static HessianMinimize hessian = new HessianMinimize();

		/**
		 * The expansion/contraction factor for the Levenberg-Marquardt variation
		 */
		private static final double LM_FACTOR = 10;

		/**
		 * only used within Hessianminimize
		 */
		final private MinimizeUserFunction minFunc;

		final private DatasetCurveFitter gui;
		final private UserFunction fit;

		private double correlation = Double.NaN;
		private double[] uncertainties = new double[2];
		private boolean fitEvaluatedToNaN = false;
		/**
		 * an estimate of the SD in the y deviations from the fit
		 */
		private double sigma_y_squared = 1;

		/**
		 * the working state
		 */
		private FitState state;

		/**
		 * the curve
		 */
		private double[] fx, fy;

		/**
		 * The only constructor, private to DatasetCurveFitter.java
		 * 
		 * 
		 * @param datasetCurveFitter
		 * @param f
		 */
		private Fitter(DatasetCurveFitter datasetCurveFitter, KnownFunction f) {
			gui = datasetCurveFitter;
			minFunc = new MinimizeUserFunction(this);
			fit = (f instanceof KnownPolynomial ? UserFunction.wrapPolynomial((KnownPolynomial) f) : (UserFunction) f);
			state = new FitState(fit, gui.getUserFixedParams());
		}

		/**
		 * The central concept -- a snapshot of the state of the UserFunction.
		 * 
		 * @author hanso
		 *
		 */
		private static class FitState {
			final UserFunction uf;
			/**
			 * direct reference to uf.dvals
			 */
			final DVal[] params;
			/**
			 * working copy of the dvals parameter values
			 */
			final double[] values;
			/**
			 * indicates which parameters are fixed; generally empty
			 */
			final BitSet bsFixed;
			/**
			 * the total number of parameters, (presumed) unmutable
			 */
			final int paramCount;
			/**
			 * the unfixed parameter count
			 */
			int dim;
			/**
			 * a saved copy of bsFixed and values[], which can be restored; used during
			 * uncertainty calculation fitting
			 */
			private FitState saved;

			FitState(UserFunction uf, BitSet fixed) {
				bsFixed = (fixed == null ? new BitSet() : (BitSet) fixed.clone());
				this.uf = uf;
				params = uf.getDVals();
				paramCount = params.length;
				setDim();
				values = new double[paramCount];
				for (int i = paramCount; --i >= 0;) {
					values[i] = params[i].value;
				}
			}

			/**
			 * Used only by save().
			 * 
			 * @param state
			 * @param fixedParams
			 */
			private FitState(FitState state, BitSet fixedParams) {
				this(state.uf, fixedParams);
			}

			public void save() {
				if (saved == null) {
					saved = new FitState(this, bsFixed);
				}
				saved.bsFixed.clear();
				saved.bsFixed.or(bsFixed);
				for (int i = paramCount; --i >= 0;) {
					saved.values[i] = values[i];
				}
			}

			public void restore() {
				bsFixed.clear();
				bsFixed.or(saved.bsFixed);
				setDim();
				for (int i = paramCount; --i >= 0;) {
					setValue(i, saved.values[i]);
				}
			}

			/**
			 * fix or unfix a parameter
			 * 
			 * @param i
			 * @param paramVal Double.NaN to unfix
			 */
			public void fixValue(int i, double paramVal) {
				if (Double.isNaN(paramVal)) {
					bsFixed.clear(i);
				} else {
					setValue(i, paramVal);
					bsFixed.set(i);
				}
				setDim();
			}

			/**
			 * set the number of unfixed parameters remaining; 0 here means fully fixeed.
			 */
			private void setDim() {
				dim = paramCount - bsFixed.cardinality();
			}

			/**
			 * Set a value, both in values[] and params[i].value.
			 * 
			 * @param i
			 * @param paramVal
			 */
			private void setValue(int i, double paramVal) {
				params[i].value = values[i] = paramVal;
			}

			public boolean hasFixedParameters() {
				return dim < paramCount;
			}

			/**
			 * Set a set of unfixed values, both in values[] and params.
			 * 
			 * @param a
			 */
			public void setUnfixedParameterValues(double[] a) {
				for (int i = 0, pt = 0; pt < dim && i < paramCount; i++) {
					if (!bsFixed.get(i)) {
						setValue(i, a[pt++]);
					}
				}
				if (uf.polynomial != null)
					uf.polynomial.setParameters(params);
			}

			/**
			 * Set a set of unfixed values, both in values[] and params. Used by
			 * hessianMinimize.
			 * 
			 * return an array of dimension dim
			 */
			public double[] getUnfixedParameters() {
				double[] a = new double[dim];
				for (int i = 0, pt = 0; pt < dim && i < paramCount; i++) {
					if (!bsFixed.get(i)) {
						a[pt++] = values[i];
					}
				}
				return a;
			}

			/**
			 * Convenience "safe" evaluation based on values in values[]. Included updating
			 * of the coordinates[] array in a Polynomial.
			 * 
			 * @param x
			 * @return
			 */
			public double evaluate(double x) {
				ensureSyncedValues();
				return uf.evaluate(x);
			}

			/**
			 * Set values from params. For example, after a polynomial fit.
			 */
			public void updateValues() {
				for (int i = paramCount; --i >= 0;)
					values[i] = params[i].value;
			}

			/**
			 * Set params from values.
			 */
			private void ensureSyncedValues() {
				for (int i = paramCount; --i >= 0;)
					params[i].value = values[i];
				uf.updatePolynomial(false);
			}

			/**
			 * Convenience method to ge the KnownPolynomial if it exists.
			 * 
			 * @return the polynomial or null
			 */
			public KnownPolynomial getPolynomial() {
				return uf.getPolynomial();
			}

			/**
			 * required for HashMap
			 * 
			 */
			@Override
			public boolean equals(Object o) {
				if (!(o instanceof FitState))
					return false;
				FitState fs = (FitState) o;
				for (int i = paramCount; --i >= 0;) {
					if (fs.values[i] != values[i])
						return false;
				}
				return true;
			}

			/**
			 * required for HashMap
			 * 
			 */
			@Override
			public int hashCode() {
				return Arrays.hashCode(values);
			}

			/**
			 * for debugging
			 */
			@Override
			public String toString() {
				return "[FS " + uf + "\n" + Arrays.toString(uf.dvals) + "\n" + (uf.dvals == params) + bsFixed + "\n"
						+ Arrays.toString(values) + "]";
			}

		}

		/**
		 * GUI-driven fit of the current state's function to the current data.
		 * 
		 * Called by checkFit() only
		 *
		 * @param selectedFit     the function to fit
		 * @param isAutofitAction -- from clicking [x] autofit
		 * @return the rms deviation
		 */
		private double fitFromGUI(double[] x, double[] y, boolean isAutofitAction) {
			this.fx = x;
			this.fy = y;
			if (isAutofitAction && gui.getUserFixedParams().isEmpty()) {
				initializeState();
			}

			// see if all parameters are fixed--no fitting possible!
			boolean nothingToTest = (state.dim == 0);
			double devSq = -1;
			if (nothingToTest) {
				setUncertainties(null);
				gui.updateFitNothingToTest();
			} else if (gui.autofit) {
				// get deviation before fitting
				double prevDevSq = getDevSquared(false);
				// autofit if checkbox is selected
				if (!Double.isNaN(prevDevSq)) {
					devSq = fitData(prevDevSq);
					// fit is not a test function
					setUncertainties(getUncertainties());
					gui.refreshGUIFromFit();
				}
			}
			if (devSq < 0)
				devSq = getDevSquared(true);
			setLinearCorrelation(null);
			double rmsDev = (state.paramCount > x.length && gui.autofit ? Double.NaN : Math.sqrt(devSq / x.length));
			if (Double.isNaN(rmsDev))
				setUncertainties(null);
			return rmsDev;
		}

		/**
		 * Carry out a linear regression. Fields x, y, and correlation will be set. The
		 * correlation will be set to Double.NaN if too short or the correlation fails.
		 * uncertainty will be nulled if the correlation fails, but not if ther are too
		 * few points.
		 * 
		 * BH!? Not clear that is the intended logic here. See below??
		 * 
		 * @param dataset The dataset to run this on, or null to use the current data
		 * 
		 */
		public void setLinearCorrelation(Dataset dataset) {
			if (dataset != null) {
				fx = dataset.getValidXPoints();
				fy = dataset.getValidYPoints();
			}
			// return if less than 3 data points
			if (fx.length < 3) {
				// maybe cannot get here because of earlier canFit check
				correlation = Double.NaN;
				// intentinally not setting uncertainties null?
			} else {
				correlation = linearlyRegress(fx, fy);
				if (Double.isNaN(correlation))
					uncertainties = null;
			}
		}

		/**
		 * Set the initial parameters for a fit.
		 * 
		 */
		private void initializeState() {
			double[] scratchParams = getScratchParams();
			if (scratchParams != null) {
				for (int i = 0; i < scratchParams.length; i++) {
					if (!state.bsFixed.get(i))
						state.setValue(i, scratchParams[i]);
				}
			}
		}

		/**
		 * The core GUI-free fitting method. Called by doTheFit() and
		 * getUncertainties().
		 * 
		 * @param prevDevSq optional; -1 if unknown
		 * @param allowPoly
		 * @return
		 */
		private double fitData(double prevDevSq) {
			double devSq;
			// if any parameters are fixed
			KnownPolynomial poly = (state.hasFixedParameters() ? null : state.getPolynomial());
			if (poly != null) {
				// this will set the state dvalues but not the state values
				poly.fitData(fx, fy);
				state.updateValues();
				devSq = getDevSquared(false);
			} else {
				devSq = hessianMinimize(fx, fy, minFunc, prevDevSq);
			}
			return devSq;
		}

		/**
		 * Use HessianMinimize to autofit user function. Operates on the state field.
		 * 
		 * @param x
		 * @param y
		 * @param devSq0  initial square of the deviation, calculated after setting a
		 *                fixed test parameter
		 * @param minFunc
		 * @param devSq0
		 * @return square of deviation
		 */
		private double hessianMinimize(double[] x, double[] y, MultiVarFunction minFunc, double devSq0) {
			double devSq = -1;
			if (devSq0 == -1)
				devSq0 = getDevSquared(false);
			double[] params0 = state.getUnfixedParameters();
			int m = params0.length;
			// can't autofit if no parameters or data length < parameter count
			if (m == 0 || m > x.length || m > y.length) {
				return devSq0;
			}
			double[] testParams = new double[m];
			System.arraycopy(params0, 0, testParams, 0, m);
			double tol = 1.0E-6;
			int iterations = 20;
			double lambda = 0.001;
			hessian.minimize(minFunc, testParams, iterations, tol, 0, 0, true);
			// testParams will be better or unchanged
			state.setUnfixedParameterValues(testParams);
			// get deviation after minimizing
			devSq = getDevSquared(false);
			if (devSq > devSq0) {
				// restore parameters
				System.arraycopy(params0, 0, testParams, 0, m);
			} else {
				devSq0 = devSq;
			}
			boolean better = true;
			// BH modified to always at least try Levenberg-Marquardt
			while (better) {
				better = hessian.minimize(minFunc, testParams, iterations, tol, lambda, LM_FACTOR, false);
				if (better) {
					state.setUnfixedParameterValues(testParams);
					devSq = getDevSquared(false);
				}
				if (!better || devSq / devSq0 > 0.99) {
					// don't let this go on forever 1% is close enough
					state.setUnfixedParameterValues(params0);
					devSq = devSq0;
					break;
				}
				System.arraycopy(testParams, 0, params0, 0, m);
				devSq0 = devSq;
			}
			return devSq;
		}

		/**
		 * Get parameter estimates from scratch based on the fit function and data. May
		 * return null.
		 * 
		 * @return array of parameter values, or null if unable to estimate
		 */
		@SuppressWarnings("null")
		private double[] getScratchParams() {
			if (state.getPolynomial() != null)
				return null;
			double[] params = state.values;
			int dataLen = fx.length;

			// make arrays of sorted data and find min/max
			double ymax = -Double.MAX_VALUE;
			double ymin = Double.MAX_VALUE;
			double xmax = -Double.MAX_VALUE;
			double xmin = Double.MAX_VALUE;
			Set<FitPoint> set = new TreeSet<FitPoint>();
			for (int i = 0; i < dataLen; i++) {
				set.add(new FitPoint(fx[i], fy[i]));
			}
			int nSorted = set.size();
			FitPoint[] points = set.toArray(new FitPoint[nSorted]);
			for (int i = 0; i < nSorted; i++)
				points[i].index = i;
			// now sorted size is <= dataLen
			FitPoint pt0 = points[0];
			FitPoint pt1 = points[nSorted - 1];
			xmin = pt0.x;
			xmax = pt1.x;
			for (FitPoint pt : points) {
				double y = pt.y;
				if (y > ymax)
					ymax = y;
				if (y < ymin)
					ymin = y;
			}
			double a, b, c, d, e;
			FitPoint ptPrev;
			UserFunction f = state.uf;
			String name = f.getName();
			double[] lnx, lny;
			switch (name) {
			case FIT_SIN:
				// A * sin(B*x + C) + D
			case FIT_DAMPED:
				// A * exp(E*x) * sin(B*x + C) + D (without spaces)
				// set vertical offset D and amplitude A from data range
				// assuming we have several cycles...
				a = (ymax - ymin) / 2; // amplitude A half of range
				d = (ymin + ymax) / 2; // offset D midway between max and min

				int crossingCount = 0;
				double firstCrossingX = Double.MAX_VALUE, lastCrossingX = Double.MAX_VALUE;
				// count zero crossings and measure first crossing
				boolean posSlope = true;
				FitPoint ptFirstX = null, ptLastX = null;
				ptPrev = null;
				for (int i = 0; i < nSorted; i++) {
					FitPoint pt = points[i];
					double y = pt.y;
					if (i > 0) {
						boolean crossedZero = (ptPrev.y > d ? (y <= d) : (y > d));
						if (crossedZero) {
							crossingCount++;
							if (ptFirstX == null)
								ptFirstX = ptPrev;
							ptLastX = ptPrev;
							// save crossing position
							double slope = (y - ptPrev.y) / (pt.x - ptPrev.x);
							if (slope == 0) {
								lastCrossingX = (pt.x + ptPrev.x) / 2;
							} else {
								lastCrossingX = pt.x - (y - d) / slope;
							}
							if (crossingCount == 1) {
								firstCrossingX = lastCrossingX;
								posSlope = (y > d);
							}
						}
					}
					ptPrev = pt;
				}
				boolean success = (firstCrossingX != Double.MAX_VALUE);
				switch (crossingCount) {
				case 0:
				case 1:
					b = Math.PI * Math.max(1, crossingCount) / (xmax - xmin);
					break;
				case 2:
					// check for half-wave initial slope > 1
					// 1) get the point between the two zero-points
					FitPoint ptMax = points[(ptLastX.index + ptFirstX.index) / 2];
//					boolean isMax = (ptMax.y > d);
					int dIndex = Math.min(ptMax.index - ptFirstX.index, ptFirstX.index);
					double[] sx = new double[dIndex * 2];
					double[] sy = new double[dIndex * 2];
					
					for (int j = dIndex * 2; --j >= 0; ) {
						FitPoint p = points[ptFirstX.index - dIndex + j];
						sx[j] = p.x;
						sy[j] = p.y;						
					}
					if (sinLine == null)
						sinLine = new KnownPolynomial(new double[2]);
					sinLine.fitData(sx, sy);
					double slope = sinLine.getParameterValue(0);
					slope = Math.abs(slope / a * (xmax - xmin) / Math.PI);
					if (slope > 2) {
						a *= 2;
						b = Math.PI / (xmax - xmin);
						d = 0;
						break;
					}
					//$FALL-THROUGH$
				default:
					b = Math.PI * (crossingCount - 1) / (lastCrossingX - firstCrossingX);
					break;
				}
				double phaseToFirstCrossing = (success ? b * firstCrossingX : 0);
				c = (posSlope ? 0 : Math.PI) - phaseToFirstCrossing;
				e = 0;
				// A * exp(E*x) * sin(B*x + C) + D (without spaces)
				params[0] = a;
				params[1] = b;
				params[2] = c;
				params[3] = d;
				if (params.length > 4)
					params[4] = e;
				return params;
			case FIT_EXP:
				// y = A * exp(B*x) + C
				// find three x-points equally spaced across range to find vertical offset C
				double range = xmax - xmin;
				double midX = xmin + range / 2;
				FitPoint ptMid = null;
				for (FitPoint pt : points) {
					if (ptMid == null && pt.x >= midX)
						ptMid = pt;
				}
				// set offset
				c = (ptMid.y * ptMid.y - pt0.y * pt1.y) / (2 * ptMid.y - pt0.y - pt1.y);
				// be sure offset doesn't exceed ymin so y - offset > 0 for logs
				c = Math.min(ymin - (0.001 * range), c);
				b = Math.log((pt1.y - c) / (pt0.y - c)) / (pt1.x - pt0.x);
				params[0] = (ptMid.y - c) / Math.exp(b * ptMid.x);
				params[1] = b;
				params[2] = c;
				return params;
			case FIT_GAUSS:
				// A * exp(-(x-B)^2 / (2*C^2))

				// this method described on page 7 in Régressions Et Équations Intégrales
				// posted online by Jean Jacquelin
				// https://www.scribd.com/doc/14674814/Regressions-et-equations-integrales
				double[] S = new double[nSorted];
				double[] T = new double[nSorted];
				double sumSSq = 0, sumTSq = 0, sumST = 0, sumSy = 0, sumTy = 0;
				double sumy = points[0].y;
				S[0] = T[0] = 0;
				for (int i = 1; i < nSorted; i++) {
					S[i] = S[i - 1] + 0.5 * (points[i].y + points[i - 1].y) * (points[i].x - points[i - 1].x);
					T[i] = T[i - 1] + 0.5 * (points[i].x * points[i].y + points[i - 1].x * points[i - 1].y)
							* (points[i].x - points[i - 1].x);
						sumSSq += S[i] * S[i];
						sumST += S[i] * T[i];
						sumTSq += T[i] * T[i];
					sumSy += S[i] * (points[i].y - points[0].y);
					sumTy += T[i] * (points[i].y - points[0].y);
					sumy += points[i].y;
				}
				double[][] matrix = new double[][] { { sumSSq, sumST }, { sumST, sumTSq } };
				double[] constants = new double[] { sumSy, sumTy };
				double[] results = LUPDecomposition.invertAndSolve(matrix, constants);
				if (results == null)
					return null;
				b = -results[0] / results[1];
				c = -2 / results[1];
				double sumExp = 0;
				for (int i = 1; i < nSorted; i++) {
					sumExp += Math.exp(-((points[i].x - b) * (points[i].x - b)) / c);
				}
				a = sumy / sumExp;
				params[0] = a;
				params[1] = b;
				params[2] = Math.sqrt(c / 2);
				return params;
			case FIT_LOG:
				// A * ln(x) + B
				if (xmin <= 0)
					return null;
				// make array of ln(x), fit linear fit to ln(x) & y data, use fit A and B
				lnx = new double[nSorted];
				lny = new double[nSorted];
				for (int i = 0; i < nSorted; i++) {
					lnx[i] = Math.log(points[i].x);
					lny[i] = points[i].y;
				}
				if (logLine == null)
					logLine = new KnownPolynomial(new double[2]);
				logLine.fitData(lnx, lny);
				params[0] = logLine.getParameterValue(0);
				params[1] = logLine.getParameterValue(1);
				return params;
			case FIT_POWER:
				// A * x ^ B
				if (xmin <= 0 || ymin <= 0)
					return null;
				lnx = new double[nSorted];
				lny = new double[nSorted];
				for (int i = 0; i < nSorted; i++) {
					lnx[i] = Math.log(points[i].x);
					lny[i] = Math.log(points[i].y);
				}
				if (powLine == null)
					powLine = new KnownPolynomial(new double[2]);
				powLine.fitData(lnx, lny);
				params[0] = Math.exp(powLine.getParameterValue(1));
				params[1] = powLine.getParameterValue(0);
				return params;
			}
			return null;
		}

		/**
		 * Determines the Pearson correlation and linear fit parameter SEs.
		 * 
		 *
		 * @param xd          double[]
		 * @param yd          double[]
		 * @param isLinearFit true if linear fit (sets uncertainties to slope and
		 *                    intercept SE)
		 * @return correlation cov_x_y * cov_x_y / (pop_sd_x * pop_sd_y)
		 */
		private static double linearlyRegress(double[] xd, double[] yd) {
			int n = xd.length;
			double mean_x = xd[0];
			double mean_y = yd[0];
			for (int i = 1; i < n; i++) {
				mean_x += xd[i];
				mean_y += yd[i];
			}
			mean_x /= n;
			mean_y /= n;

			double sum_sq_x = 0;
			double sum_sq_y = 0;
			double sum_coproduct = 0;
			for (int i = 0; i < n; i++) {
				double delta_x = xd[i] - mean_x;
				double delta_y = yd[i] - mean_y;
				sum_sq_x += delta_x * delta_x;
				sum_sq_y += delta_y * delta_y;
				sum_coproduct += delta_x * delta_y;
			}
			if (sum_sq_x == 0 || sum_sq_y == 0) {
				return Double.NaN;
			}

			double pop_sd_x = sum_sq_x / n;
			double pop_sd_y = sum_sq_y / n;
			double cov_x_y = sum_coproduct / n;
			return cov_x_y * cov_x_y / (pop_sd_x * pop_sd_y);
		}

		///////////// uncertainty ////////////

		/**
		 * Gets the estimated uncertainty (standard error or other) of a best fit
		 * parameter. Returns Double.NaN if uncertainty is unknown or is not best fit.
		 * 
		 * @param paramIndex the parameter index
		 * @return the estimated uncertainty in the parameter
		 */
		public double getUncertainty(int paramIndex) {
			if (uncertainties != null && paramIndex < uncertainties.length && gui.autofit) {
				return uncertainties[paramIndex];
			}
			return Double.NaN;
		}

		/**
		 * Gets uncertainties in the parameters of a function. The fitted function's
		 * parameters must have best fit values.
		 * 
		 * @param original the original fit function with all parameters
		 * @param fitted   the function to determine uncertainties
		 * @param fx        the x data
		 * @param fy        the y data
		 * 
		 * @return double[][] {{param uncertainties}, {fit params 1}, {fit params 2},
		 *         ...}
		 */
		private double[][] getUncertainties() {

			int fitCount = state.dim;
			if (fitCount == 0 || fx.length - fitCount <= 0)
				return null;
			ArrayList<double[]> results = new ArrayList<double[]>();

			// set sigma so that chi squared is x.length - paramCount
			int paramCount = state.dim;
			double minChiSquared = fx.length - paramCount;
			sigma_y_squared = getChiSquared() / minChiSquared;

			int allParamCount = state.paramCount;
			int[] fittedParamIndex = new int[allParamCount];
			for (int i = 0; i < allParamCount; i++) {
				fittedParamIndex[i] = (state.bsFixed.get(i) ? -1 : i);
			}

			// for each parameter in fitted function,
			// measure curvature of chi squared to get sigma

			double[] sigmas = new double[allParamCount];
			for (int i = 0; i < allParamCount; i++) {
				if (fittedParamIndex[i] < 0) {
					sigmas[i] = Double.NaN;
					continue;
				}
				double val = state.values[i];
				// starting step size for the finite differences
				double delta = (Math.abs(val) + 1.0) / 1e5;
				// sum of both shifted-parameter chi squared values
				double chiSq = 0;
				double twiceDeltaChiSq = 0;
				for (int tries = 0; (twiceDeltaChiSq < 0.001 || twiceDeltaChiSq > 2) && tries < 10; tries++) {
					// adjust delta if needed
					if (twiceDeltaChiSq < 0.001 && twiceDeltaChiSq != 0)
						delta *= 10;
					else if (twiceDeltaChiSq > 2)
						delta /= 10;
					chiSq = runUncertaintyCheck(i, val, delta, null);
					twiceDeltaChiSq = chiSq - 2 * minChiSquared;
				}
				if (twiceDeltaChiSq > 0) {
					// success: positive curvature so can determine sigma
					// use eqn 8.13 in Data Reduction and Error Analysis For the Physical Sciences
					sigmas[i] = delta * Math.sqrt(2 / twiceDeltaChiSq);
					runUncertaintyCheck(i, val, sigmas[i], results);
				} else {
					sigmas[i] = Double.NaN;
				}
			}
			results.add(0, sigmas);
			if (true || testing) {
				for (int i = 0; i < results.size(); i++)
					System.err.println(Arrays.toString(results.get(i)));

			}
			return results.toArray(new double[results.size()][]);
		}

		/**
		 * Carry out the uncertainty inner-loop check for getUncertainties().
		 * 
		 * @param i       the fixed parameter index
		 * @param val     the fixed value (center of two trials)
		 * @param delta   range to test
		 * @param results null if preliminary; return array if final
		 * @return chi squared
		 */
		private double runUncertaintyCheck(int i, double val, double delta, ArrayList<double[]> results) {
			// offset fixed parameter by +/- sigma and save test parameters for drawer
			System.err.println("Unck " + i + " " + val + " " + delta);
			double chiSq = 0;
			for (int j = 0; j < 2; j++) {
				double paramVal = j == 0 ? val - delta : val + delta;
				// ........... save the state
				state.save();
				// ........... fix the specified parameter
				state.fixValue(i, paramVal);
				// ........... fit the function to minimize its chi squared
				fitData(-1);
				// ........... add chi squared of test function
				chiSq += getChiSquared();
				// ........... restore the state
				state.restore();
				if (results != null) {
					// save array of test fit parameters for the original
					// state except for the fixed paramter
					double[] testParams = new double[state.paramCount];
					for (int k = state.paramCount; --k >= 0;) {
						testParams[k] = (k == i ? paramVal : state.values[k]);
					}
					results.add(testParams);
				}
			}
			return chiSq;
		}

		/**
		 * Sets the uncertainties and uncertainParameters.
		 * 
		 * @param sigmas double[][] see getUncertainties(), may be null
		 */
		private void setUncertainties(double[][] sigmas) {
			uncertainties = sigmas == null ? null : sigmas[0];
			gui.notifyUncertainties(sigmas);
		}

		/**
		 * Gets the total deviation squared between function and data
		 * 
		 * @param doNotify true to notify the GUI of this; skipped during uncertainty
		 *                 calculation
		 * 
		 * @return sum of squares of deviations
		 */
		private double getDevSquared(boolean doNotify) {
			fitEvaluatedToNaN = false;
			double total = 0;
			for (int i = 0; i < fx.length; i++) {
				double next = state.evaluate(fx[i]);
				if (fit.evaluatedToNaN()) {
					fitEvaluatedToNaN = true;
					break;
				}
				double dev = (next - fy[i]);
				total += dev * dev;
			}
			if (doNotify) {
				gui.notifyFitStatus(fitEvaluatedToNaN);
			}
			return fitEvaluatedToNaN ? Double.NaN : total;
		}

		/**
		 * Gets chi squared between function and data based on existing calibration
		 * 
		 * @param f a Function
		 * @param fx the x data
		 * @param fy the y data
		 * @return chi squared
		 */
		private double getChiSquared() {
			return getDevSquared(false) / sigma_y_squared;
		}

		/**
		 * A function whose return value is the total deviation squared between a user
		 * function and a set of data points.
		 * 
		 * This function is minimized by the HessianMinimize class.
		 */
		private static class MinimizeUserFunction implements MultiVarFunction {
			private double value;
			private Fitter f;
			
			MinimizeUserFunction(Fitter fitter) {
				this.f = fitter;
			}

			@Override
			public double evaluate(double[] params) {
				// set the unfixed parameter values of the user function
				f.state.setUnfixedParameterValues(params);
				double sum = 0;
				for (int i = 0; i < f.fx.length; i++) {
					// evaluate the user function and find deviation
					double dev = f.fy[i] - f.state.uf.evaluate(f.fx[i]);
					// sum the squares of the deviations
					sum += dev * dev;
				}
				return value = sum;
			}

			@Override
			public boolean evaluatedToNaN() {
				return Double.isNaN(value);
			}

		}

	}
//__________________________ GUI _____________________________

	public JSplitPane getSplitPane() {
		return splitPane;
	}

	/**
	 * Sets the autofit flag.
	 *
	 * @param auto true to autofit
	 */
	public void setAutofit(boolean auto) {
		autofit = auto;
		if (auto != autofitCheckBox.isSelected())
			autofitCheckBox.doClick(0);
	}

	boolean isAutoFit() {
		return autofit;
	}

	public void setAutoFit(boolean autofit) {
		this.autofit = autofit;
		autofitCheckBox.setSelected(autofit);
		if (!autofit)
			drawer.setUncertainties(null);
	}

	/**
	 * Gets the function drawer.
	 *
	 * @return the drawer
	 */
	public UncertainFunctionDrawer getDrawer() {
		return drawer;
	}

	/**
	 * Gets the data.
	 *
	 * @return the dataset
	 */
	public Dataset getData() {
		return dataset;
	}

	/**
	 * Sets the dataset.from DataToolTab
	 *
	 * @param data  the dataset - if null, then just initializing
	 * @param dofit
	 */
	public void setData(Dataset data, boolean dofit) {
		dataset = data;
		if (!isActive)
			return;
		if (dofit) {
			doCheckFit(false);
		}
		if (dataset != null) {
			fitBuilder.setDefaultVariables(new String[] { TeXParser.removeSubscripting(dataset.getXColumnName()) });
			if (!isActive) {
				// if active, regression done in fit method
				fitter.setLinearCorrelation(dataset);
				refreshStatusBar();
			}
		}
	}

	/**
	 * Sets the color.
	 *
	 * @param newColor the color
	 */
	public void setColor(Color newColor) {
		color = newColor;
		if (drawer != null) {
			drawer.setColor(newColor);
			updateColorButton();
			firePropertyChange(PROPERTY_DATASETCURVEFITTER_CHANGED, null, null); // $NON-NLS-1$
		}
	}

	private void updateColorButton() {
		LookAndFeel currentLF = UIManager.getLookAndFeel();
		boolean nimbus = currentLF.getClass().getName().indexOf("Nimbus") > -1; //$NON-NLS-1$
		if (nimbus) {
			colorButton.setIcon(new ColorIcon(color, 12, DataTool.buttonHeight - 8));
		} else {
			colorButton.setBackground(color);
		}
	}

	/**
	 * Select a named fit from the drop-down menu
	 * 
	 * @param name the name of the fit function
	 */
	protected void selectFit(String name) {
		if (refreshing)
			return;

		if (name == null)
			name = getPolyFitNameOfDegree(1);
		selectedFit = fitMap.get(name);
		if (selectedFit != null) {
			FunctionDrawer prev = drawer;
			drawer = new UncertainFunctionDrawer(selectedFit);
			drawer.setColor(color);
			paramTable.tableChanged(null);
			// construct equation string
			String depVar = (dataset == null) ? "y" : //$NON-NLS-1$
					TeXParser.removeSubscripting(dataset.getColumnName(1));
			String indepVar = (dataset == null) ? "x" : //$NON-NLS-1$
					TeXParser.removeSubscripting(dataset.getColumnName(0));
			if (selectedFit instanceof UserFunction) {
				eqnField.setText(depVar + " = " + //$NON-NLS-1$
						((UserFunction) selectedFit).getFullExpression(new String[] { indepVar }));
			} else {
				eqnField.setText(depVar + " = " + selectedFit.getExpression(indepVar).replace(" ", "")); //$NON-NLS-1$
			}
			firePropertyChange(PROPERTY_DATASETCURVEFITTER_DRAWER, prev, drawer); // $NON-NLS-1$
			if (isActive)
				doCheckFit(false);
			if (fitBuilder.isVisible()) {
				fitBuilder.setSelectedPanel(selectedFit.getName());
			}
			paramTable.getColumnModel().getColumn(1).setMaxWidth(getMinCheckboxColumnWidth() + 10);

			revalidate();
		}
		setActiveAndFit();
	}

	private int getMinCheckboxColumnWidth() {
		String s = ToolsRes.getString("DatasetCurveFitter.Table.Heading.FixedParam");
		Font font = paramTable.getTableHeader().getFont();
		FontMetrics fm = paramTable.getTableHeader().getFontMetrics(font);
		return fm.stringWidth(s);
	}

	/**
	 * Adds a fit function.
	 *
	 * @param f               the fit function to add
	 * @param addToFitBuilder ignored--all fits are added to the fit builder
	 */
	public void addFitFunction(KnownFunction f, boolean addToFitBuilder) {
		// check for duplicates
		KnownFunction existing = fitMap.get(f.getName());
		if (existing != null) {
			if (existing.getExpression("x").equals(f.getExpression("x"))) { //$NON-NLS-1$ //$NON-NLS-2$
				return; // duplicate name and expression, so ignore
			}
			// different expression, so change name to something unique
			f.setName(fitBuilder.getUniqueName(f.getName()));
		}

		String selectedFitName = (selectedFit == null ? getPolyFitNameOfDegree(1) : selectedFit.getName());
		fitBuilder.addFitFunction(f);
		fitDropDown.setSelectedItem(selectedFitName);
	}

	/**
	 * Refreshes the parent tab's status bar
	 */
	public void refreshStatusBar() {
		if (tab != null && tab.statsCheckbox.isSelected())
			tab.refreshStatusBar(tab.getCorrelationString());
	}

	@Override
	public Dimension getMinimumSize() {
		Dimension dim = fitBar.getPreferredSize();
		dim.height += eqnBar.getPreferredSize().height;
		dim.height += rmsBar.getPreferredSize().height + 1;
		return dim;
	}

	/**
	 * Creates the GUI.
	 */
	protected void createGUI() {
		setLayout(new BorderLayout());
		splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
		splitPane.setResizeWeight(0.7);
		splitPane.setDividerSize(6);
		// create autofit checkbox
		autofitCheckBox = new JCheckBox("", autofit = true); //$NON-NLS-1$
		autofitCheckBox.setOpaque(false);
		autofitCheckBox.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				doAutofitAction();
			}

		});

		// create labels
		fitLabel = new JLabel(ToolsRes.getString("DatasetCurveFitter.Label.FitName")); //$NON-NLS-1$
		fitLabel.setBorder(labelBorder);
		eqnLabel = new JLabel(ToolsRes.getString("DatasetCurveFitter.Label.Equation")); //$NON-NLS-1$
		eqnLabel.setBorder(labelBorder);
		rmsLabel = new JLabel();
		rmsLabel.setBorder(labelBorder);
		fitDropDown = new JComboBox<String>() {

			// override getPreferredSize method so has same height as buttons
			@Override
			public Dimension getPreferredSize() {
				return fixSize(super.getPreferredSize());
			}

			// override addItem method so items are in alphabetical order
			// except line & parabola are first
			@Override
			public void addItem(String obj) {
				if (obj == null)
					return;
				DatasetCurveFitter curveFitter = DatasetCurveFitter.this;
				String line = curveFitter.getPolyFitNameOfDegree(1);
				String parabola = curveFitter.getPolyFitNameOfDegree(2);
				String name = FitBuilder.localize((String) obj);
				int count = getItemCount();
				// add in alphabetical order, ignoring case
				boolean added = false;
				for (int i = 0; i < count; i++) {
					String next = FitBuilder.localize((String) getItemAt(i));
					if (next != null && name.compareToIgnoreCase(next) < 0) {
						// item comes after name, so insert name here
						insertItemAt(obj, i);
						added = true;
						break;
					}
				}
				if (!added) {
					// add at end
					super.addItem(obj);
				}
				if (obj.equals(line)) {
					removeItem(obj);
					insertItemAt(obj, 0);
				} else if (obj.equals(parabola)) {
					removeItem(obj);
					insertItemAt(obj, 0);
				}
			}
		};

		for (KnownFunction f : defaultFits) {
			localFits.add(f.clone());
		}

		// refresh fitMap and initialize fitDropDown with local fits
		refreshFitMap();
		for (String next : fitMap.keySet()) {
			fitDropDown.addItem(next);
		}
		fitDropDown.setSelectedItem(getPolyFitNameOfDegree(1));

		fitDropDown.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				doFitSelectAction();
			}

		});
		// BH 2020.02.13 can't extend a Basic renderer -- that's a UI component.
		class FitDropDownRenderer extends JLabel implements ListCellRenderer<String> {

			public FitDropDownRenderer() {

				super();
				setOpaque(true);
				setBorder(new EmptyBorder(1, 1, 1, 1));
			}

			@Override
			public Dimension getPreferredSize() {
				Dimension size;

				if ((this.getText() == null) || (this.getText().equals(""))) {
					setText(" ");
					size = super.getPreferredSize();
					setText("");
				} else {
					size = super.getPreferredSize();
				}

				return size;
			}

			@Override
			public Component getListCellRendererComponent(@SuppressWarnings("rawtypes") JList list, String value,
					int index, boolean isSelected, boolean cellHasFocus) {
				if (isSelected) {
					setBackground(list.getSelectionBackground());
					setForeground(list.getSelectionForeground());
					int length = fitDropDown.getItemCount();
					if (index >= 0 && index < length) {
						KnownFunction func = getFitFunction((String) fitDropDown.getItemAt(index));
						list.setToolTipText(func == null ? null : func.getDescription());
					}
				} else {
					setBackground(list.getBackground());
					setForeground(list.getForeground());
				}
				setFont(list.getFont());
				setText((value == null) ? "" : FitBuilder.localize(value.toString())); //$NON-NLS-1$
				return this;
			}
		}

		fitDropDown.setRenderer(new FitDropDownRenderer());

		// create equation field
		eqnField = new JTextField() {
			@Override
			public Dimension getPreferredSize() {
				return fixSize(super.getPreferredSize());
			}

		};
		eqnField.setEditable(false);
		eqnField.setEnabled(true);
		eqnField.setBackground(Color.white);
		eqnField.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				doEqnClick(e);
			}
		});
		// create dataBuilder button
		colorButton = DataTool.createButton("    ", false); //$NON-NLS-1$
		colorButton.setToolTipText(ToolsRes.getString("DatasetCurveFitter.Button.Color.Tooltip")); //$NON-NLS-1$
		colorButton.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				doCloseAction();
			}

		});
		colorButton.setBorder(new EmptyBorder(7, 1, 5, 3));
		// create rms field
		rmsField = new DCFNumberField(6) {
			@Override
			public Dimension getPreferredSize() {
				return fixSize(super.getPreferredSize());
			}

		};
		rmsField.setEditable(false);
		rmsField.setEnabled(true);
		rmsField.setBackground(Color.white);
		// create table
		paramTable = new ParamTable(this, new ParamTableModel(this));
		paramTable.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				// clear selection if pressed on the name column
				if (paramTable.getSelectedColumn() == 0) {
					paramTable.clearSelection();
				}
			}

		});
		JScrollPane scroller = new JScrollPane(paramTable) {
			@Override
			public Dimension getMinimumSize() {
				Dimension dim = paramTable.spinCellEditor.spinner.getPreferredSize();
				dim.width += paramTable.cellRenderer.fieldFont.getSize() * 7;
				return dim;
			}
		};
		scroller.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if (OSPRuntime.isPopupTrigger(e))
					paramTable.showPopup(e);
			}
		});
		splitPane.setRightComponent(scroller);
		add(getSplitPane(), BorderLayout.CENTER);
		// create fit builder button
		fitBuilderButton = DataTool.createButton(ToolsRes.getString("DatasetCurveFitter.Button.Define.Text")); //$NON-NLS-1$
		fitBuilderButton.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				doFitBuilderAction();
			}

		});
		// create fit listener
		fitListener = new PropertyChangeListener() {
			@Override
			public void propertyChange(PropertyChangeEvent e) {
				processPropertyChange(e);
			}
		};

		// add local fits to fitBuilder
		Collection<KnownFunction> fits = new ArrayList<KnownFunction>(localFits);
		for (KnownFunction f : fits) {
			if (!fitBuilder.addFitFunction(f)) {
				// fit declined--a modified version of it must have been loaded
				// so remove it from localFits
				localFits.remove(f);
			}
		}
		// add fitBuilder functions to localFits list
		for (String next : fitBuilder.getPanelNames()) {
			FitFunctionPanel panel = (FitFunctionPanel) fitBuilder.getPanel(next);
			KnownFunction f = getFitFunction(panel);
			if (localFits.contains(f))
				continue;
			localFits.add(f);
		}

		// assemble components
		JPanel fitPanel = new JPanel(new BorderLayout());
		splitPane.setLeftComponent(fitPanel);
		fitBar = new JToolBar();
		fitBar.setFloatable(false);
		fitBar.setBorder(BorderFactory.createEtchedBorder());
		fitBar.add(fitLabel);
		fitBar.add(fitDropDown);
		fitBar.addSeparator();
		fitBar.add(fitBuilderButton);
		fitPanel.add(fitBar, BorderLayout.NORTH);
		JPanel eqnPanel = new JPanel(new BorderLayout());
		fitPanel.add(eqnPanel, BorderLayout.CENTER);
		eqnBar = new JToolBar();
		eqnBar.setFloatable(false);
		eqnBar.setBorder(BorderFactory.createEtchedBorder());
		eqnBar.add(eqnLabel);
		eqnBar.add(eqnField);
		eqnBar.add(colorButton);
		// override JToolBar border for JavaScript to paint this
		eqnPanel.add(eqnBar, BorderLayout.NORTH);
		JPanel rmsPanel = new JPanel(new BorderLayout());
		eqnPanel.add(rmsPanel, BorderLayout.CENTER);
		rmsBar = new JToolBar();
		rmsBar.setLayout(new BoxLayout(rmsBar, BoxLayout.X_AXIS) {
			@Override
			public void layoutContainer(Container target) {
				super.layoutContainer(target);
			}
		});
		rmsBar.setFloatable(false);
		rmsBar.setBorder(BorderFactory.createEtchedBorder());
		rmsBar.add(autofitCheckBox);
		rmsBar.addSeparator();
		rmsBar.add(rmsLabel);
		rmsBar.add(rmsField);
		rmsPanel.add(rmsBar, BorderLayout.NORTH);
		refreshGUI();
//    refreshFitDropDown();
	}

	protected void doCloseAction() {
		JDialog dialog = getColorDialog();
		closeButton.setText(ToolsRes.getString("Button.OK")); //$NON-NLS-1$
		dialog.setTitle(ToolsRes.getString("DatasetCurveFitter.Dialog.Color.Title")); //$NON-NLS-1$
		dialog.setVisible(true);
	}

	protected void doEqnClick(MouseEvent e) {
		// create clone or open user function if double-clicked
		if (e.getClickCount() == 2) {
			String name = fitDropDown.getSelectedItem().toString();
			if (fitBuilder.getPanelNames().contains(name)) {
				fitBuilder.setSelectedPanel(name);
			} else {
				UserFunction uf = createClone(selectedFit, name);
				UserFunctionEditor editor = new UserFunctionEditor();
				editor.setMainFunctions(new UserFunction[] { uf });
				FitFunctionPanel panel = new FitFunctionPanel(editor);
				fitBuilder.addPanel(uf.getName(), panel);
				fitDropDown.setSelectedItem(uf.getName());
			}
			fitBuilder.setVisible(true);
		}
	}

	protected void doFitSelectAction() {
		DatasetCurveFitter f;
		if (refreshing || (f = fitBuilder.getSelectedCurveFitter()) == null || f != DatasetCurveFitter.this)
			return;
		String selection = (String) fitDropDown.getSelectedItem();
		if (selection != null && selectedFit != null && !selection.equals(selectedFit.getName())) {
			firePropertyChange(PROPERTY_DATASETCURVEFITTER_CHANGED, null, null); // $NON-NLS-1$
		}
		selectFit(selection);
		fitDropDown.setToolTipText(selectedFit == null ? null : selectedFit.getDescription());
	}

	protected void doFitBuilderAction() {
		String fitName = selectedFit.getName();
		fitBuilder.refreshDropdown(fitName);
		if (fitName != null && fitBuilder.getPanelNames().contains(fitName)) {
			fitBuilder.setSelectedPanel(fitName);
		} else if (fitBuilder.getSelectedName() != null) {
			fitDropDown.setSelectedItem(fitBuilder.getSelectedName());
		}
		fitBuilder.refreshGUI();
		fitBuilder.setVisible(true);
	}

	protected void doAutofitAction() {
		autofit = autofitCheckBox.isSelected();
		paramTable.spinCellEditor.stopCellEditing();
		paramTable.clearSelection();
		if (autofit) {
			doCheckFit(true);
		} else
			doCheckFit(false);
		firePropertyChange(PROPERTY_DATASETCURVEFITTER_CHANGED, null, null); // $NON-NLS-1$
		// BH check
		paramTable.repaint();
		tab.repaint();
		if (!autofit)
			drawer.setUncertainties(null);
	}

	protected Dimension fixSize(Dimension dim) {
		dim.height = DataTool.buttonHeight - 2;
		return dim;
	}

	protected void processPropertyChange(PropertyChangeEvent e) {
		if (refreshing)
			return;
		boolean isSelectedCurveFitter = (fitBuilder.getSelectedCurveFitter() == this);
		FitFunctionPanel panel;
		KnownFunction f;
		String name;
		String prop = e.getPropertyName();
		switch (prop) {
		case FunctionTool.PROPERTY_FUNCTIONTOOL_FUNCTION:
			name = (String) e.getNewValue(); // fit or parameter name
			// determine old and new fit names
			panel = (FitFunctionPanel) fitBuilder.getSelectedPanel();
			String fitName = panel.getName();
			String oldFitName = fitName; // assume name unchanged
			if (name.equals(fitName) && e.getOldValue() != null && e.getOldValue() instanceof String) {
				oldFitName = (String) e.getOldValue();
			}
			f = getFitFunction(panel);
			replaceFit(oldFitName, fitName, f);
			if (!fitName.equals(oldFitName)) {
				fitDropDown.addItem(fitName);
			}
			if (isSelectedCurveFitter && tab != null && tab.dataTool != null && !tab.dataTool.isLoading) {
				fitDropDown.setSelectedItem(fitName);
			}
			break;
		case FunctionTool.PROPERTY_FUNCTIONTOOL_PANEL:
			if (e.getNewValue() != null) { // panel selected or added
				f = getFitFunction((FitFunctionPanel) e.getNewValue());
				name = f.getName();
				if (!fitMap.keySet().contains(name)) {
					// new fit panel added
					localFits.add(f);
					fitMap.put(name, f);
					fitDropDown.addItem(name);
				} else {
					// existing panel selected
				}
				if (fitBuilder.isVisible() && isSelectedCurveFitter && tab != null && tab.dataTool != null
						&& !tab.dataTool.isLoading) {
					fitDropDown.setSelectedItem(name);
				}
			}
			if (e.getOldValue() != null) {
				f = getFitFunction((FitFunctionPanel) e.getOldValue());
				if (!fitBuilder.getPanelNames().contains(f.getName())) {
					// fit panel deleted
					localFits.remove(f);
				}
			}
			break;
		default:
			return;
		}
		firePropertyChange(PROPERTY_DATASETCURVEFITTER_CHANGED, null, null); // $NON-NLS-1$
		refreshGUI();
	}

	/**
	 * Refreshes the GUI.
	 */
	protected void refreshGUI() {
		autofitCheckBox.setText(ToolsRes.getString("Checkbox.Autofit.Label")); //$NON-NLS-1$
		rmsLabel.setText(ToolsRes.getString("DatasetCurveFitter.Label.RMSDeviation")); //$NON-NLS-1$
		fitBuilderButton.setText(ToolsRes.getString("DatasetCurveFitter.Button.Define.Text")); //$NON-NLS-1$
		fitBuilderButton.setToolTipText(ToolsRes.getString("DatasetCurveFitter.Button.Define.Tooltip")); //$NON-NLS-1$
		fitLabel.setText(ToolsRes.getString("DatasetCurveFitter.Label.FitName")); //$NON-NLS-1$
		eqnLabel.setText(ToolsRes.getString("DatasetCurveFitter.Label.Equation")); //$NON-NLS-1$
		updateColorButton();
		refreshFitDropDown();
	}

	/**
	 * Refreshes the decimal separators.
	 */
	protected void refreshDecimalSeparators() {
		paramTable.refresh();
		repaint();
	}

	/**
	 * Refreshes the fitDropDown.
	 */
	protected void refreshFitDropDown() {
		Runnable runner = new Runnable() {
			@Override
			public synchronized void run() {
				doSelectFit();
			}
		};
		// invoke later so UI responds
		SwingUtilities.invokeLater(runner);
	}

	protected void doSelectFit() {

		refreshFitMap();
		String line = getPolyFitNameOfDegree(1);
		String parabola = getPolyFitNameOfDegree(2);
		fitBuilder.defaultFitName = line;
		String toSelect = fitBuilder.defaultFitName;

		refreshing = true;
		fitDropDown.removeAllItems();
		for (String name : fitMap.keySet()) {
			if (selectedFit != null && name.equals(selectedFit.getName())) {
				toSelect = name;
			}
			if (!name.equals(line) && !name.equals(parabola)) {
				if (toSelect == name) {
					String localized = ToolsRes.getString("Function." + name + ".Name");
					if (!localized.startsWith("!"))
						toSelect = name = localized;
				}
				fitDropDown.addItem(name);
			}
		}
		fitDropDown.addItem(parabola); // placed at top
		fitDropDown.addItem(line); // placed at top, pushes parabola to second
		fitDropDown.setSelectedItem(toSelect);
		refreshing = false;
	}

	/**
	 * Refreshes the fit map with localized names.
	 * 
	 * @return a list of
	 */
	protected void refreshFitMap() {
		fitMap.clear();
		for (KnownFunction f : localFits) {
			fitMap.put(f.getName(), f);
		}
	}

	/**
	 * Gets the name of a fit function for specified polynomial degree
	 * 
	 * @return the name of the function
	 */
	public String getPolyFitNameOfDegree(int degree) {
		for (Entry<String, KnownFunction> e : fitMap.entrySet()) {
			KnownPolynomial poly = e.getValue().getPolynomial();
			if (poly != null && poly.getParameterCount() == degree + 1)
				return e.getKey();
		}
		return null;
	}

	protected void setDataToolTab(DataToolTab tab) {
		this.tab = tab;
	}

	/**
	 * Sets the font level.
	 *
	 * @param level the level
	 */
	protected void setFontLevel(int level) {
		fontLevel = level;
		FontSizer.setFonts(this, fontLevel);
		fitBuilder.setFontLevel(level);
		splitPane.setDividerLocation(splitPane.getMaximumDividerLocation());
	}

	/**
	 * Sets the value of a parameter.
	 *
	 * @param row   the row number
	 * @param value the value
	 */
	protected void setParameterValue(int row, double value) {
		if (row < selectedFit.getParameterCount()) {
			selectedFit.setParameterValue(row, value);
		}
	}

	/**
	 * Returns two strings describing a parameter and its uncertainty. One for
	 * display, other with more sig figs for tooltip
	 *
	 * @param value the parameter value
	 * @param sigma the uncertainty (may be null)
	 * @return the format values {decimal places, format} or null if uncert unknown
	 *         or zero
	 */
	public String[] formatUncertainParameter(double value, double sigma, int extraPlaces, NumberFormat format) {
		if (Double.isNaN(sigma) || sigma <= 0) {
			return null;
		}

		int exp = value == 0 ? 0 : (int) Math.floor(Math.log10(Math.abs(value)));
		int expSig = sigma == 0 ? 0 : (int) Math.floor(Math.log10(Math.abs(sigma)));
		if (expSig > exp)
			exp = expSig;
		int shift = exp - expSig;
		double multiplier = Math.pow(10, -exp);
		int places = Math.max(0, shift) + extraPlaces;

		String val = String.format("%." + places + "f", value * multiplier);
		String sig = String.format("%." + places + "f", sigma * multiplier);
		String formatted = val + " \u00B1 " + sig;
		String separator = String.valueOf(OSPRuntime.getCurrentDecimalSeparator());
		formatted = formatted.replace(".", separator);
		if (exp != 0)
			formatted = "(" + formatted + ") " + String.format("E%d", exp);

		val = format.format(value);
		sig = format.format(sigma);
		String tooltip = val + " \u00B1 " + sig;

		return new String[] { formatted, tooltip };
	}

	/**
	 * Gets a fit function by name.
	 * 
	 * @param name the name
	 * @return the fit function, or null if none found
	 */
	public KnownFunction getFitFunction(String name) {
		for (int i = localFits.size(); --i >= 0;) {
			if (localFits.get(i).getName().equals(name))
				return localFits.get(i);
		}
		return null;
	}

	/**
	 * Gets the selected fit parameters.
	 *
	 * @return a map of parameter names to values
	 */
	public Map<String, Double> getSelectedFitParameters() {
		return null;
	}

	protected UserFunction createClone(KnownFunction f, String name) {
		String var = (dataset == null) ? "x" : //$NON-NLS-1$
				TeXParser.removeSubscripting(dataset.getColumnName(0));
		UserFunction uf = f.newUserFunction(var);
		// add digit to end of name
		int n = 1;
		try {
			int len = name.length() - 1;
			String number = name.substring(len);
			n = Integer.parseInt(number) + 1;
			name = name.substring(0, len);
		} catch (Exception ex) {
		}
		// make a set of existing fit names
		Set<String> names = getFitList();
		// increment digit at end of name if necessary
		try {
			while (names.contains(name + n)) {
				n++;
			}
		} catch (Exception ex) {
		}
		uf.setName(name + n);
		return uf;
	}

	private Set<String> getFitList() {
		Set<String> names = new HashSet<String>();
		for (int i = 0; i < fitDropDown.getItemCount(); i++) {
			names.add(fitDropDown.getItemAt(i).toString());
		}
		return names;
	}

	/**
	 * Gets a color dialog for the plotted curve fit drawer
	 */
	protected JDialog getColorDialog() {
		if (colorDialog == null) {
			// create color dialog
			JFrame frame = GUIUtils.getFrameForComponent(this);
			JColorChooser cc = new JColorChooser();
			cc.getSelectionModel().addChangeListener(new ChangeListener() {
				@Override
				public void stateChanged(ChangeEvent e) {
					setColor(cc.getColor());
					frame.repaint();
				}

			});
			colorDialog = new JDialog(frame, false);
			closeButton = new JButton();
			closeButton.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					colorDialog.setVisible(false);
				}

			});
			JPanel contentPane = new JPanel(new BorderLayout());
			JPanel buttonPanel = new JPanel();
			buttonPanel.add(closeButton);
			JPanel chooser = cc.getChooserPanels()[0];
			chooser.setBorder(BorderFactory.createEmptyBorder(2, 2, 12, 2));
			contentPane.add(chooser, BorderLayout.CENTER);
			contentPane.add(buttonPanel, BorderLayout.SOUTH);
			colorDialog.setContentPane(contentPane);
			colorDialog.pack();
			Dimension dim = Toolkit.getDefaultToolkit().getScreenSize();
			int x = (dim.width - colorDialog.getWidth()) / 2;
			Point p = this.getLocationOnScreen();
			int y = Math.max(0, p.y - colorDialog.getHeight());
			colorDialog.setLocation(x, y);
		}
		return colorDialog;
	}

	private KnownFunction getFitFunction(FitFunctionPanel panel) {
		UserFunction f = panel.getFitFunction();
		if (f.polynomial != null) {
			f.updatePolynomial(true);
			return f.polynomial.clone();
		}
		return f.clone();
	}

	/**
	 * Replaces an existing fit function with a new one.
	 * 
	 * @param oldName the (localized) name of the existing fit function
	 * @param newName the (localized) new name of the function
	 * @param newFit  the new fit function
	 */
	protected void replaceFit(String oldName, String newName, KnownFunction newFit) {
		KnownFunction oldFit = fitMap.get(oldName);
		if (oldFit != null) {
			if (localFits.contains(oldFit)) {
				localFits.remove(oldFit);
				localFits.add(newFit);
			}
			refreshFitDropDown();
		}
		refreshFitMap();
	}

	/**
	 * A JTextField that accepts only numbers.
	 */
	public static class DCFNumberField extends NumberField {
		// instance fields
//		protected DecimalFormat format = (DecimalFormat) NumberFormat.getInstance();
		protected int preferredWidth;

		/**
		 * Constructor NumberField
		 * 
		 * @param columns
		 */
		public DCFNumberField(int columns) {
			super(columns);
			applyPattern("0");
			setForeground(Color.black);
		}

		@Override
		public double getValue() {
			return super.getValue();
		}

		@Override
		public void setValue(double value) {
			super.setValue(value);
		}

		@Override
		public void setText(String s) {
			super.setText(s);
		}

		@Override
		public void applyPattern(String pattern) {
			super.applyPattern(pattern);
		}

		public void applyDefaultPattern(boolean sciNotation) {
			if (sciNotation)
				applyPattern("0.000E0"); //$NON-NLS-1$
			else
				applyPattern("0.###"); //$NON-NLS-1$
		}

		protected void refreshPreferredWidth() {
			// determine preferred width of field
			Rectangle2D rect = getFont().getStringBounds(getText(), OSPRuntime.frc);
			preferredWidth = (int) rect.getWidth() + 8;
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension dim = super.getPreferredSize();
			dim.width = Math.max(dim.width, preferredWidth);
			return dim;
		}

	}

	/**
	 * Sets the default fit functions. Instances of DatasetCurveFitter instantiated
	 * AFTER this call will make these fits available to the user.
	 * 
	 * @param functions the fit functions
	 */
	public static void setDefaultFitFunctions(ArrayList<KnownFunction> functions) {
		if (functions != null) {
			defaultFits = functions;
		}
	}

	public void getFits(Map<String, KnownFunction> fits, ArrayList<String> fitnames) {
		for (int i = 0; i < fitDropDown.getItemCount(); i++) {
			String name = fitDropDown.getItemAt(i).toString();
			if (!fitnames.contains(name)) {
				fitnames.add(name);
				fits.put(name, fitMap.get(name));
			}
		}
	}

	public void setSelectedItem(String fitName) {
		fitDropDown.setSelectedItem(fitName);
	}

	public void setText(String text) {
		eqnField.setText(text);
	}

	boolean hasFit(String name) {
		return fitMap.containsKey(name);
	}

	void notifyTabRemoved() {
		fitBuilder.removePropertyChangeListener(fitListener);
	}

	public String[] getFitNames() {
		int n = fitDropDown.getItemCount();
		String[] names = new String[n];
		for (int i = 0; i < n; i++) {
			names[i] = fitDropDown.getItemAt(i).toString();
		}
		return names;
	}

	public double[] getParamValues() {
		return paramTable.getParamValues();
	}

	/**
	 * Set up the GUI for fitting before running fit() from checkFit().
	 * 
	 * @return false if there is no dataset.
	 */
	private boolean preFitSetGUI() {
		if (dataset == null) {
			String eqn;
			if (selectedFit instanceof UserFunction) {
				eqn = ((UserFunction) selectedFit).getFullExpression(new String[] { "x" }); //$NON-NLS-1$
			} else {
				eqn = selectedFit.getExpression("x").replace(" ", ""); //$NON-NLS-1$ //$NON-NLS-2$
			}
			eqnField.setText("y = " + eqn);
			setAutoFit(false);
			autofitCheckBox.setEnabled(false);
			paramTable.init();
			rmsField.setText(ToolsRes.getString("DatasetCurveFitter.RMSField.NoData")); //$NON-NLS-1$
			rmsField.setForeground(Color.RED);
			return false;
		}
		autofitCheckBox.setEnabled(true);
		paramTable.setEnabled(true);
		return true;
	}

	/**
	 * Update the GUI after running fit()
	 * 
	 * @param rms
	 * @param isAutoFitAction
	 */
	private void postFitupdateGUI(double rms, boolean isAutoFitAction) {
		rmsField.setForeground(eqnField.getForeground());
		boolean nan = Double.isNaN(rms);
		if (nan) {
			rmsField.setValue(Double.NaN); // $NON-NLS-1$
			rmsField.setToolTipText(ToolsRes.getString("DatasetCurveFitter.InsufficientData.ToolTip"));
			SwingUtilities.invokeLater(() -> {
				paramTable.repaint();
			});
		} else {
			rmsField.applyPattern("0.000E0"); //$NON-NLS-1$
			rmsField.setValue(rms);
			rmsField.setToolTipText(null);
		}
		refreshStatusBar();
		firePropertyChange(PROPERTY_DATASETCURVEFITTER_FIT, null, null);
		if (tab != null && tab.areaVisible && tab.measureFit)
			tab.plot.refreshArea();
	}

	private void refreshGUIFromFit() {
		if (tab != null)
			tab.refreshPlot();
		drawer.functionChanged = true;
		paramTable.repaint();
	}

	private void updateFitNothingToTest() {
		tab.refreshPlot();
		drawer.functionChanged = true;
		paramTable.repaint();
	}

	/**
	 * no references?
	 * 
	 * @param b
	 */
	@Deprecated
	public void setActiveNoFit(boolean b) {
		isActive = b;
	}

	/**
	 * no references?
	 * 
	 * @return
	 */
	@Deprecated
	public boolean isActive() {
		return isActive;
	}

	/**
	 * If not already activated, set the active flag true and carry out a fit.
	 * 
	 * Set autoFit to true and carry out a fit.
	 * 
	 * Only called from selectFit.
	 *
	 * @param active true
	 */
	public void setActiveAndFit() {
		if (isActive)
			return;
		isActive = true;
		setAutoFit(true);
		doCheckFit(false);
	}

	/**
	 * Run the fit from DataToolTab timer.
	 */
	public void runFitFromTimer() {
		doCheckFit(false);
	}

	/**
	 * Set up the GUI, ensuring that a fit is warranted. If so, run the fit and
	 * update the GUI.
	 * 
	 * @param isAutoFitAction
	 */
	private void doCheckFit(boolean isAutoFitAction) {
		if (drawer == null) {
			selectFit((String) fitDropDown.getSelectedItem());
		}
		double rms = Double.NaN;
		if (selectedFit != null) {
			if (!preFitSetGUI())
				return;
			double[] x = dataset.getValidXPoints();
			double[] y = dataset.getValidYPoints();
			if (x.length > 0 && y.length > 0) {
				fitter = new Fitter(this, selectedFit);
				rms = fitter.fitFromGUI(x, y, isAutoFitAction || isAutoFit());
			}
		}
		postFitupdateGUI(rms, isAutoFitAction);
	}

	public double getCorrelation() {
		return (fitter == null ? Double.NaN : fitter.correlation);
	}

	/**
	 * Determines if a dataset contains enough data to fit a specified function
	 *
	 * @param selectedFit the selected fitting function
	 * @param dataset     the dataset
	 * @return true if dataset contains enough data
	 */
	private boolean canFit() {
		int unfixedParams = selectedFit.getParameterCount() - getUserFixedParams().cardinality();
		double[] x = dataset.getValidXPoints();
		double[] y = dataset.getValidYPoints();
		return !(unfixedParams > x.length || unfixedParams > Dataset.getUniquePointCount(x, y));
	}

	/**
	 * A table to display and edit parameters.
	 */
	static class ParamTable extends JTable {

		/**
		 * A cell renderer for the parameter table.
		 */
		static class ParamCellRenderer extends JLabel implements TableCellRenderer {

			private Color lightBlue = new Color(204, 204, 255);
			private Color lightGray = javax.swing.UIManager.getColor("Panel.background"); //$NON-NLS-1$
			private Font fieldFont = new JTextField().getFont();
			private Font labelFont = getFont();
			private DatasetCurveFitter gui;
			private boolean notApplicable;
			private SpinCellEditor spinCellEditor;


			/**
			 * Constructor ParamCellRenderer
			 * @param spinCellEditor 
			 */
			public ParamCellRenderer(DatasetCurveFitter curveFitter, SpinCellEditor spinCellEditor) {
				super();
				this.gui = curveFitter;
				this.spinCellEditor = spinCellEditor;
				
				setOpaque(true); // make background visible
				setBorder(BorderFactory.createEmptyBorder(2, 1, 2, 2));
			}

			private boolean isApplicable() {
				return !(gui.autofit && notApplicable);
			}

			public void setNotApplicable(boolean b) {
				notApplicable = b;
			}

			// Returns a label for the specified cell.
			@Override
			public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus,
					int row, int col) {
				setHorizontalAlignment(SwingConstants.LEFT);
				setBorder(new CellBorder(new Color(240, 240, 240)));
				String tooltip = ""; //$NON-NLS-1$
				if (value instanceof String) { // parameter name string
					setFont(labelFont);
					setBackground(isSelected ? Color.LIGHT_GRAY : lightGray);
					setForeground(Color.black);
					setText(value.toString());
					if (col == 0) { // parameter name: tooltip is description
						tooltip = gui.selectedFit.getParameterDescription(row);
					}
				} else if (value instanceof Double) { // Double value
					setFont(fieldFont);
					setBackground(!isApplicable() ? Color.YELLOW : isSelected ? lightBlue : Color.white);
					setForeground(isSelected ? Color.red : table.isEnabled() ? Color.black : Color.gray);
					DecimalFormat format = spinCellEditor.field.getFormat();
					format.setDecimalFormatSymbols(OSPRuntime.getDecimalFormatSymbols());
					double uncertainty = gui.getUncertainty(row);
					String[] uncert = gui.formatUncertainParameter((double) value, uncertainty, 0, format);
					if (Double.isNaN((Double) value)) {
						tooltip = ToolsRes.getString("DatasetCurveFitter.InsufficientData.ToolTip"); //$NON-NLS-1$ //$NON-NLS-2$
					} else if (!gui.autofit) {
						tooltip = ToolsRes.getString("DatasetCurveFitter.SE.Name") + " "
								+ ToolsRes.getString("DatasetCurveFitter.SE.Autofit"); //$NON-NLS-1$ //$NON-NLS-2$
					} else {
						if (uncert != null) {
							String desc = gui.selectedFit.getParameterDescription(row);
							String val = gui.selectedFit.getParameterName(row) + " = " + uncert[1];
							tooltip = desc == null ? val : desc + " " + val;
						} else
							tooltip = ToolsRes.getString("DatasetCurveFitter.SE.Name") + " "
									+ ToolsRes.getString("DatasetCurveFitter.SE.Unknown"); //$NON-NLS-1$ //$NON-NLS-2$
					}
					String s = isApplicable() ? uncert != null ? uncert[0] : format.format(value) : "     ---------------";
					if (s.endsWith("E0"))
						s = s.substring(0, s.length() - 2);
					setText(s);
				}
				setToolTipText(tooltip);
				return this;
			}

		}

		/**
		 * A cell editor that uses a JSpinner with a number crawler model.
		 */
		static class SpinCellEditor extends AbstractCellEditor implements TableCellEditor {

			private JPanel panel = new JPanel(new BorderLayout());
			private UncertainFunctionDrawer functionDrawer;
			
			private SpinnerNumberCrawlerModel crawlerModel = new SpinnerNumberCrawlerModel(1);
			private JSpinner spinner;
			private DCFNumberField field;
			private int rowNumber;
			private JLabel stepSizeLabel = new JLabel("10%"); //$NON-NLS-1$
			private DatasetCurveFitter gui;
			private AbstractTableModel paramModel;

			// Constructor.
			SpinCellEditor(DatasetCurveFitter curveFitter, AbstractTableModel paramModel) {
				this.gui = curveFitter;
				this.paramModel = paramModel;
				functionDrawer = curveFitter.drawer;
				panel.setOpaque(false);
				spinner = new JSpinner(crawlerModel);
				spinner.setToolTipText(ToolsRes.getString("Table.Spinner.ToolTip")); //$NON-NLS-1$
				spinner.addChangeListener(new ChangeListener() {
					@Override
					public void stateChanged(ChangeEvent e) {
						doStateChanged();
					}

				});
				field = new DCFNumberField(10);
				field.applyDefaultPattern(!isFixedDecimalFormat); // $NON-NLS-1$
				field.setBorder(BorderFactory.createEmptyBorder(1, 1, 0, 0));
				spinner.setBorder(BorderFactory.createEmptyBorder(0, 1, 1, 0));
				spinner.setEditor(field);
				stepSizeLabel.addMouseListener(new MouseInputAdapter() {
					@Override
					public void mousePressed(MouseEvent e) {
						doMousePressed(e);
					}

				});
				field.addKeyListener(new KeyAdapter() {
					@Override
					public void keyPressed(KeyEvent e) {
						doKeyPressed(e);
					}

				});
				panel.add(spinner, BorderLayout.CENTER);
				panel.add(stepSizeLabel, BorderLayout.EAST);
			}

			public void refresh() {
				field.setValue(field.getValue());
			}

			protected void doMousePressed(MouseEvent e) {
				JPopupMenu popup = new JPopupMenu();
				ActionListener listener = new ActionListener() {
					@Override
					public void actionPerformed(ActionEvent e) {
						// set the percent delta
						doItemAction(e);
					}

				};
				for (int i = 0; i < 3; i++) {
					String val = (i == 0) ? "10" : (i == 1) ? "1.0" : "0.1"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
					JMenuItem item = new JMenuItem(val + "%"); //$NON-NLS-1$
					item.setActionCommand(val);
					item.addActionListener(listener);
					popup.add(item);
				}
				// show the popup
				popup.show(stepSizeLabel, 0, stepSizeLabel.getHeight());
			}

			protected void doItemAction(ActionEvent e) {
				double percent = Double.parseDouble(e.getActionCommand());
				crawlerModel.setPercentDelta(percent);
				crawlerModel.refreshDelta();
				stepSizeLabel.setText(e.getActionCommand() + "%"); //$NON-NLS-1$
			}

			protected void doKeyPressed(KeyEvent e) {
				JComponent comp = (JComponent) e.getSource();
				if (e.getKeyCode() == KeyEvent.VK_ENTER) {
					spinner.setValue(Double.valueOf(field.getValue()));
					comp.setBackground(Color.white);
					crawlerModel.refreshDelta();
				} else {
					comp.setBackground(Color.yellow);
				}
			}

			protected void doStateChanged() {
				BitSet fixed = gui.getUserFixedParams();
				if (!fixed.get(rowNumber))
					gui.setAutoFit(false);
				double val = ((Double) spinner.getValue()).doubleValue();
				field.setValue(val);
				gui.selectedFit.setParameterValue(rowNumber, val);
				if (gui.selectedFit instanceof UserFunction) {
					// get dependent parameter values from fit builder
					UserFunction f = (UserFunction) gui.selectedFit;
					String name = f.getName();
					FitFunctionPanel panel = (FitFunctionPanel) gui.fitBuilder.getPanel(name);
					if (panel != null) {
						name = f.getParameterName(rowNumber);
						Parameter seed = new Parameter(name, field.getText());
						Iterator<?> it = panel.getParamEditor().evaluateDependents(seed).iterator();
						while (it.hasNext()) {
							Parameter p = (Parameter) it.next();
							// find row number, set value in fit
							for (int i = 0; i < f.getParameterCount(); i++) {
								if (f.getParameterName(i).equals(p.getName())) {
									f.setParameterValue(i, p.getValue());
									paramModel.fireTableCellUpdated(i, 1);
									break;
								}
							}
						}
						panel.getFitFunctionEditor().parametersValid = false;
						f.updateReferenceParameters();
					}
				}
				functionDrawer.functionChanged = true;
				gui.doCheckFit(false);
				gui.firePropertyChange(PROPERTY_DATASETCURVEFITTER_CHANGED, null, null); // $NON-NLS-1$
			}

			// Gets the component to be displayed while editing.
			@Override
			public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row,
					int column) {
				spinner.setValue(value);
				crawlerModel.refreshDelta();
				return panel;
			}

			// Determines when editing starts.
			@Override
			public boolean isCellEditable(EventObject e) {
				return (e instanceof MouseEvent || e instanceof ActionEvent);
			}

			// Called when editing is completed.
			@Override
			public Object getCellEditorValue() {
				if (field.getBackground() == Color.yellow) {
					gui.selectedFit.setParameterValue(rowNumber, field.getValue());
					functionDrawer.functionChanged = true;
					// no such listener?
					gui.firePropertyChange(PROPERTY_DATASETCURVEFITTER_FIT, null, null); // $NON-NLS-1$
					field.setBackground(Color.white);
					gui.firePropertyChange(PROPERTY_DATASETCURVEFITTER_CHANGED, null, null); // $NON-NLS-1$
				}
				return null;
			}

		}

		/**
		 * A number spinner model with a settable delta.
		 */
		static class SpinnerNumberCrawlerModel extends AbstractSpinnerModel {
			double val = 0;
			double delta;
			double percentDelta = 10;

			/**
			 * Constructor SpinnerNumberCrawlerModel
			 * 
			 * @param initialDelta
			 */
			public SpinnerNumberCrawlerModel(double initialDelta) {
				delta = initialDelta;
			}

			@Override
			public Object getValue() {
				return Double.valueOf(val);
			}

			@Override
			public Object getNextValue() {
				return Double.valueOf(val + delta);
			}

			@Override
			public Object getPreviousValue() {
				return Double.valueOf(val - delta);
			}

			@Override
			public void setValue(Object value) {
				if (value != null) {
					val = ((Double) value).doubleValue();
					fireStateChanged();
				}
			}

			public void setPercentDelta(double percent) {
				percentDelta = percent;
			}

			public double getPercentDelta() {
				return percentDelta;
			}

			// refresh delta based on current value and percent
			public void refreshDelta() {
				if (val != 0) {
					delta = Math.abs(val * percentDelta / 100);
				}
			}

		}

		private ParamCellRenderer cellRenderer;
		private SpinCellEditor spinCellEditor;
		private ParamTableModel paramModel;

		/**
		 * Constructor ParamTable
		 * 
		 * @param model
		 */
		public ParamTable(DatasetCurveFitter curveFitter, ParamTableModel model) {
			super(model);
			spinCellEditor = new SpinCellEditor(curveFitter, model);
			cellRenderer = new ParamCellRenderer(curveFitter, spinCellEditor);
			paramModel = model;

			setGridColor(Color.blue);
			JTableHeader header = getTableHeader();
			header.setForeground(Color.blue);
			MouseAdapter listener = new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					if (OSPRuntime.isPopupTrigger(e))
						showPopup(e);
				}
			};
			this.addMouseListener(listener);
			header.addMouseListener(listener);
		}

		public void init() {
			spinCellEditor.stopCellEditing();
			setEnabled(false);
		}

		public double[] getParamValues() {
			double[] params = new double[paramModel.getRowCount()];
			for (int i = 0; i < params.length; i++) {
				params[i] = ((Double) paramModel.getValueAt(i, 2)).doubleValue();
			}
			return params;
		}

		public void refresh() {
			spinCellEditor.refresh();
		}

		public void showPopup(MouseEvent e) {
			JPopupMenu popup = new JPopupMenu();
			JMenuItem item = new JMenuItem(ToolsRes.getString("DatasetCurveFitter.Menuitem.CopyParameters")); //$NON-NLS-1$
			item.addActionListener((ev) -> {
				doCopyParams();
			});
			popup.add(item);
			popup.addSeparator();
			JCheckBoxMenuItem scientificNotationItem = new JCheckBoxMenuItem("Scientific notation"); //$NON-NLS-1$
			scientificNotationItem.setSelected(!isFixedDecimalFormat);
			spinCellEditor.field.applyDefaultPattern(!isFixedDecimalFormat); // $NON-NLS-1$
			scientificNotationItem.addActionListener((ev) -> {
				isFixedDecimalFormat = !scientificNotationItem.isSelected();
				spinCellEditor.field.applyDefaultPattern(!isFixedDecimalFormat); // $NON-NLS-1$
				repaint();
			});
			popup.add(scientificNotationItem);
			FontSizer.setFonts(popup);
			popup.show(e.getComponent(), e.getX(), e.getY() - popup.getPreferredSize().height);
		}
		
		private void doCopyParams() {
			selectAll();
			getActionMap().get("copy").actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, null));
		}

		@Override
		public TableCellRenderer getCellRenderer(int row, int column) {
			if (column == 1) {
				return getDefaultRenderer(getColumnClass(column));
			}
			return cellRenderer;
		}

		@Override
		public TableCellEditor getCellEditor(int row, int column) {
			if (column == 1) {
				return getDefaultEditor(getColumnClass(column));
			}
			if (Double.isNaN((Double) getValueAt(row, 2)))
				return null;
			spinCellEditor.rowNumber = row;

			Timer timer = new Timer(10, (e) -> {
				spinCellEditor.field.selectAll();
			});
			timer.setRepeats(false);
			timer.start();
			return spinCellEditor;
		}

		@Override
		public void setFont(Font font) {
			super.setFont(font);
			if (cellRenderer != null) {
				Font aFont = cellRenderer.labelFont;
				aFont = aFont.deriveFont(font.getSize2D());
				cellRenderer.labelFont = aFont;
				spinCellEditor.stepSizeLabel.setFont(aFont);
				aFont = cellRenderer.fieldFont;
				aFont = aFont.deriveFont(font.getSize2D());
				cellRenderer.fieldFont = aFont;
				spinCellEditor.field.setFont(aFont);
			}
			getTableHeader().setFont(font);
			setRowHeight(font.getSize() + 4);
			TableModel model = getModel();
			if (model instanceof DefaultTableModel) {
				DefaultTableModel tm = (DefaultTableModel) model;
				tm.fireTableDataChanged();
			}
		}

	}

	/**
	 * A class to provide model data for the parameters table. Table columns: name,
	 * fixed checkbox, value with uncert
	 */
	static class ParamTableModel extends AbstractTableModel {
		private DatasetCurveFitter gui;

		public ParamTableModel(DatasetCurveFitter datasetCurveFitter) {
			this.gui = datasetCurveFitter;
		}

		@Override
		public String getColumnName(int col) {
			return (col == 0) ? ToolsRes.getString("Table.Heading.Parameter") : //$NON-NLS-1$
					(col == 1) ? ToolsRes.getString("DatasetCurveFitter.Table.Heading.FixedParam") : //$NON-NLS-1$
							ToolsRes.getString("Table.Heading.Value"); //$NON-NLS-1$
		}

		@Override
		public int getRowCount() {
			return (gui.selectedFit == null) ? 0 : gui.selectedFit.getParameterCount();
		}

		@Override
		public int getColumnCount() {
			return 3;
		}

		@Override
		public Object getValueAt(int row, int col) {
			return gui.getValueAt(row, col);
		}

		@Override
		public void setValueAt(Object value, int row, int col) {
			if (col == 1) {
				gui.setUserFixedParam(row, ((Boolean) value).booleanValue());
			}
		}

		@Override
		public boolean isCellEditable(int row, int col) {
			return col > 0;
		}

		@Override
		public Class<?> getColumnClass(int c) {
			switch (c) {
			case 0:
				return String.class;
			case 1:
				return Boolean.class;
			}
			return Double.class;
		}

	}

	public KnownFunction getSelectedFit() {
		return selectedFit;
	}

	public Object getValueAt(int row, int col) {
		if (col == 0)
			return selectedFit.getParameterName(row);
		BitSet bsFixed = getUserFixedParams();
		if (col == 1)
			return bsFixed.get(row);
		// if insufficient points to do fit return NaN
		return Double.valueOf(dataset == null //
				|| !bsFixed.get(row) && (fitter != null && fitter.fitEvaluatedToNaN //
						|| (autofit && !canFit())) ? Double.NaN //
								: selectedFit.getParameterValue(row));
	}

	public BitSet getUserFixedParams() {
		return (bsUserFixed == null ? (bsUserFixed = new BitSet()) : bsUserFixed);
	}

	public void notifyUncertainties(double[][] sigmas) {
		drawer.setUncertainties(sigmas);
	}

	private void notifyFitStatus(boolean fitEvaluatedToNaN) {
		if (tab != null) {
			tab.plot.setMessage(fitEvaluatedToNaN ? ToolsRes.getString("DatasetCurveFitter.Warning.FunctionError") : "",
					MessageDrawable.TOP_RIGHT);
		}
	}

	private void setUserFixedParam(int row, boolean isFixed) {
		BitSet fixed = getUserFixedParams();
		if (fixed != null) {
			fixed.set(row, isFixed);
		}
	}

	public double getUncertainty(int i) {
		return (fitter == null ? Double.NaN : fitter.getUncertainty(i));
	}

//	badminton parabola test
// 			[0.16725748427134604, 0.2782312128950158, 0.09692695947039341]
//			[-5.876532862087763, 8.605495649410809, 1.3075619429443057]
//			[-5.542017893545071, 8.605495649410809, 1.3075619429443057]
//			[-5.709275377816417, 8.327264436515794, 1.3075619429443057]
//			[-5.709275377816417, 8.883726862305824, 1.3075619429443057]
//			[-5.709275377816417, 8.605495649410809, 1.2106349834739123]
//			[-5.709275377816417, 8.605495649410809, 1.4044889024146991]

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
