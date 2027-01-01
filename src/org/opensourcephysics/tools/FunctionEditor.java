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
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.JFrame;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionAdapter;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.EventObject;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.AbstractCellEditor;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableCellRenderer;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyleContext;
import javax.swing.text.StyledDocument;
import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoableEdit;

import org.opensourcephysics.controls.XMLControl;
import org.opensourcephysics.controls.XMLControlElement;
import org.opensourcephysics.controls.XMLProperty;
import org.opensourcephysics.display.GUIUtils;
import org.opensourcephysics.display.OSPRuntime;
import org.opensourcephysics.display.TeXParser;
import org.opensourcephysics.numerics.SuryonoParser;
import org.opensourcephysics.numerics.Util;

/**
 * A JPanel that manages a table of objects with editable names and expressions.
 *
 * Main component of FunctionTool.
 * 
 * subclassed as DataFunctionEditor, ParamEditor (incl. InitialValueEditor), and
 * UserFunctionEditor
 * 
 * 
 * <code>
  FunctionEditor
     DataFunctionEditor
     ParamEditor
        InitialValueEditor
     UserFunctionEditor
 </code>
 * 
 * 
 * 
 * @author Douglas Brown
 */
public abstract class FunctionEditor extends JPanel implements PropertyChangeListener {

	public static final String PROPERTY_FUNCTIONEDITOR_EDIT = "edit";
	public static final String PROPERTY_FUNCTIONEDITOR_CLIPBOARD = "clipboard";
	public static final String PROPERTY_FUNCTIONEDITOR_PARAM_DESCRIPTION = "param_description";
	public static final String PROPERTY_FUNCTIONEDITOR_DESCRIPTION = "description";
	public static final String PROPERTY_FUNCTIONEDITOR_FOCUS = "focus";
	public static final String PROPERTY_FUNCTIONEDITOR_ANGLESINRADIANS = "angles_in_radians";

	/**
	 * implemented by DataFunction, UserFunction, and Parameter 
	 * 
	 * @author hansonr
	 *
	 */
	public interface FObject {
	}

	// static constants
	public final static String THETA = TeXParser.parseTeX("$\\theta$"); //$NON-NLS-1$
	public final static String OMEGA = TeXParser.parseTeX("$\\omega$"); //$NON-NLS-1$
	public final static String DEGREES = "\u00B0"; //$NON-NLS-1$
	public final static int ADD_EDIT = 0;
	public final static int REMOVE_EDIT = 1;
	public final static int NAME_EDIT = 2;
	public final static int EXPRESSION_EDIT = 3;
	final static Color LIGHT_BLUE = new Color(204, 204, 255);
	final static Color MEDIUM_RED = new Color(255, 160, 180);
	final static Color LIGHT_RED = new Color(255, 180, 200);
	final static Color LIGHT_GRAY = javax.swing.UIManager.getColor("Panel.background"); //$NON-NLS-1$
	final static Color DARK_RED = new Color(220, 0, 0);
	
	public static final boolean allowPopopFieldTooltip = !OSPRuntime.isJS;
	
	// static fields
	static DecimalFormat decimalFormat;
	static DecimalFormat sciFormat0000;

	static {
		decimalFormat = new DecimalFormat();
		decimalFormat.setMaximumFractionDigits(4);
		decimalFormat.setMinimumFractionDigits(0);
		decimalFormat.setMaximumIntegerDigits(3);
		decimalFormat.setMinimumIntegerDigits(1);
		sciFormat0000 = Util.newDecimalFormat("0.0000E0"); //$NON-NLS-1$
	}

	protected static boolean undoEditsEnabled = true;
	protected static String[] editTypes = { "add row", //$NON-NLS-1$
			"delete row", "edit name", "edit expression" }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

	// instance fields
	protected ParamEditor paramEditor;
	protected FunctionPanel functionPanel;

	// data model

	protected ArrayList<FObject> objects = new ArrayList<>();
	protected String[] names = new String[0];
	protected HashSet<String> forbiddenNames = new HashSet<String>();
	protected boolean removablesAtTop = false;
	protected BitSet circularErrors = new BitSet();
	protected BitSet errors = new BitSet();
	protected List<FObject> evaluate = new ArrayList<FObject>();
	protected HashSet<String> referencesChecked = new HashSet<String>();

	protected boolean anglesInDegrees;
	protected boolean confirmChanges = true;

	final static int[] tempRange = new int[2];

	/**
	 * set to "t" in InitialValueEditor for getVariablesString
	 */
	protected String skipAllName;

	// GUI

	protected FTable table;
	final protected TableModel tableModel;
	final protected CellEditor tableCellEditor;
	final protected CellRenderer tableCellRenderer;

	private JButton newButton;
	private JButton cutButton;
	private JButton copyButton;
	private JButton pasteButton;
	private JPanel buttonPanel;
	private JLabel dragLabel;
	private TitledBorder titledBorder;
	private AbstractButton[] customButtons;

	private int selectedRow;
	private int selectedCol;

	/**
	 * No-arg constructor
	 */
	public FunctionEditor() {
		super(new BorderLayout());
		tableModel = new TableModel(this);
		tableCellEditor = new CellEditor(this);
		tableCellRenderer = new CellRenderer(this);

		// createGUI();
		// refreshGUI();
//		OSPLog.debug("???Temp FunctionEditor.checkGUI");
//		checkGUI();
	}

	public void checkGUI() {
		if (!haveGUI) {
			createGUI();
			refreshGUI();
			if (functionPanel != null)
				functionPanel.checkGUI();
			if (paramEditor != null)
				paramEditor.checkGUI();
		}
	}

	/**
	 * Gets the table.
	 *
	 * @return the table
	 */
	public FTable getTable() {
		checkGUI();
		return table;
	}

	/**
	 * Override getPreferredSize().
	 *
	 * @return the table size plus button and instruction heights
	 */
	@Override
	public Dimension getPreferredSize() {
		checkGUI();
		Dimension dim = table.getPreferredSize();
		dim.height += table.getTableHeader().getHeight();
		if (buttonPanel != null && buttonPanel.getParent() == this)
			dim.height += buttonPanel.getPreferredSize().height;
		dim.height += 1.25 * table.getRowHeight() + 14;
		return dim;
	}

	/**
	 * Replaces the current objects with new ones.
	 *
	 * @param newObjects a list of objects
	 */
	public void setObjects(List<FObject> newObjects) {
		objects.clear();
		objects.addAll(newObjects);
		evaluateAll();
	}

	protected void updateTable() {
		// save row and column selected
		selectedRow = table.getSelectedRow();
		selectedCol = table.getSelectedColumn();
		tableModel.fireTableStructureChanged();
		// select same cell
		if (selectedRow < table.getRowCount()) {
			table.rowToSelect = selectedRow;
			table.columnToSelect = selectedCol;
		}
		table.requestFocusInWindow();
		refreshGUI();
	}

	/**
	 * Gets a shallow clone of the objects list.
	 *
	 * @return a list of objects
	 */
	public List<FObject> getObjects() {
		return new ArrayList<FObject>(objects);
	}

	/**
	 * Gets an array containing the names of the objects.
	 *
	 * @return an array of names
	 */
	public String[] getNames() {
		return names;
	}

	/**
	 * Returns the name of the object.
	 *
	 * @param obj the object
	 * @return the name
	 */
	abstract public String getName(FObject obj);

	/**
	 * Returns the expression of the object.
	 *
	 * @param obj the object
	 * @return the expression
	 */
	abstract public String getExpression(FObject obj);

	/**
	 * Returns the description of the object.
	 *
	 * @param obj the object
	 * @return the description
	 */
	abstract public String getDescription(FObject obj);

	/**
	 * Sets the description of the object. Subclasses should override and call this
	 * AFTER changing the object description.
	 *
	 * @param obj  the object
	 * @param desc the description
	 */
	public void setDescription(FObject obj, String desc) {
		if (obj instanceof Parameter) {
			firePropertyChange(PROPERTY_FUNCTIONEDITOR_PARAM_DESCRIPTION, null, null); // $NON-NLS-1$
		}
		firePropertyChange(PROPERTY_FUNCTIONEDITOR_DESCRIPTION, null, null); // $NON-NLS-1$
	}

	/**
	 * Returns a tooltip for the object.
	 *
	 * @param obj the object
	 * @return the tooltip
	 */
	abstract public String getTooltip(FObject obj);

	/**
	 * Gets an existing object with specified name. May return null.
	 *
	 * @param name the name
	 * @return the object
	 */
	public FObject getObject(String name) {
		if ((name == null) || name.equals("")) { //$NON-NLS-1$
			return null;
		}
		for (int i = objects.size(); --i >= 0;) {
			if (name.equals(getName(objects.get(i))))
				return objects.get(i);
		}
		return null;
	}

	/**
	 * Sets the expression of an existing named object, if any.
	 *
	 * @param name       the name
	 * @param expression the expression
	 * @param postEdit   true to post an undoable edit
	 */
	public void setExpression(String name, String expression, boolean postEdit) {
		if ((name == null) || name.equals("")) { //$NON-NLS-1$
			return;
		}
		for (int row = 0; row < objects.size(); row++) {
			FObject obj = objects.get(row);
			String prev;
			if (!name.equals(getName(obj)) || (prev = getExpression(obj)).equals(expression)) {
				continue;
			}
			obj = createObject(name, expression, obj);
			objects.remove(row);
			objects.add(row, obj);
			evaluateAll();
			tableModel.fireTableStructureChanged();
			// select row
			if (table != null && row >= 0) {
				table.changeSelection(row, 1, false, false);
			}
			// inform and pass undoable edit to listeners
			UndoableEdit edit = null;
			if (postEdit && undoEditsEnabled) {
				edit = getUndoableEdit(EXPRESSION_EDIT, expression, row, 1, prev, row, 1, getName(obj));
			}
			firePropertyChange(PROPERTY_FUNCTIONEDITOR_EDIT, getName(obj), edit); // $NON-NLS-1$
			break;
		}
	}

	/**
	 * Gets the confirmChanges flag.
	 *
	 * @return true if users are required to confirm changes to function names
	 */
	public boolean getConfirmChanges() {
		return confirmChanges;
	}

	/**
	 * Sets the confirmChanges flag.
	 *
	 * @param confirm true to require users to confirm changes to function names
	 */
	public void setConfirmChanges(boolean confirm) {
		confirmChanges = confirm;
	}

	/**
	 * Adds an object.
	 *
	 * @param obj      the object
	 * @param postEdit true to post an undoable edit
	 * @return the added object
	 */
	public FObject addObject(FObject obj, boolean postEdit) {
		if (obj == null) {
			return null;
		}
		// determine row number
		int row = objects.size(); // end of table
		if (isRemovable(obj)) {
			if (removablesAtTop) {
				row = getRemovableRowCount(); // after removable rows
			}
		} else if (!removablesAtTop) {
			row = row - getRemovableRowCount(); // before removable rows
		}
		return addObject(obj, row, postEdit, true);
	}

	/**
	 * Adds an object at a specified row.
	 *
	 * @param obj                the object
	 * @param row                the row
	 * @param postEdit           true to post an undoable edit
	 * @param firePropertyChange true to fire a property change event
	 * @return the added object
	 */
	public FObject addObject(FObject obj, int row, boolean postEdit, boolean firePropertyChange) {
		obj = createUniqueObject(obj, getName(obj), confirmChanges);
		if (obj == null) {
			return null;
		}
		List<FObject> newObjects = new ArrayList<FObject>(objects);
		newObjects.add(row, obj);
		setObjects(newObjects);
		if (!haveGUI)
			return obj;
		updateTable();
		// select new object
		table.columnToSelect = 0;
		table.rowToSelect = row;
		table.selectOnFocus = true;
		table.requestFocusInWindow();
		// inform and pass undoable edit to listeners
		UndoableEdit edit = null;
		if (postEdit && undoEditsEnabled) {
			edit = getUndoableEdit(ADD_EDIT, obj, row, 0, obj, selectedRow, selectedCol, getName(obj));
		}
		if (firePropertyChange) {
			firePropertyChange(PROPERTY_FUNCTIONEDITOR_EDIT, getName(obj), edit); // $NON-NLS-1$
		}
		refreshGUI();
		return obj;
	}

	/**
	 * Removes an object.
	 *
	 * @param obj      the object to remove
	 * @param postEdit true to post an undoable edit
	 * @return the removed object
	 */
	public FObject removeObject(FObject obj, boolean postEdit) {
		if ((obj == null) || !isRemovable(obj)) {
			return null;
		}
		int undoCol = table.getSelectedColumn();
		for (int undoRow = 0; undoRow < objects.size(); undoRow++) {
			FObject next = objects.get(undoRow);
			if (!next.equals(obj))
				continue;
			objects.remove(obj);
			tableModel.fireTableStructureChanged();
			// select new row
			int row = (undoRow == objects.size()) ? undoRow - 1 : undoRow;
			if (row >= 0) {
				table.changeSelection(row, 0, false, false);
			}
			// inform and pass undoable edit to listeners
			UndoableEdit edit = null;
			if (postEdit) {
				edit = getUndoableEdit(REMOVE_EDIT, obj, row, 0, obj, undoRow, undoCol, getName(obj));
			}
			evaluateAll();
			firePropertyChange(PROPERTY_FUNCTIONEDITOR_EDIT, getName(obj), edit); // $NON-NLS-1$
			refreshGUI();
			return obj;
		}
		return null;
	}

	/**
	 * Refreshes button strings based on current locale.
	 */
	public void refreshStrings() {
		refreshGUI();
	}

	/**
	 * Responds to property change events.
	 *
	 * @param e the event
	 */
	@Override
	public void propertyChange(PropertyChangeEvent e) {
		switch (e.getPropertyName()) {
		case "focus": //$NON-NLS-1$
		case "edit": //$NON-NLS-1$
			// another table gained focus or changed
			if (haveGUI) {
				table.clearSelection();
				table.rowToSelect = 0;
				table.columnToSelect = 0;
				table.selectOnFocus = false;
			}
			enableMenuButtons();
			break;
		case "clipboard": //$NON-NLS-1$
			// clipboard contents have changed
			enableMenuButtons();
			break;
		}
	}

	/**
	 * Sets custom buttons on the button panel. Setting buttons to null removes all
	 * buttons from this editor.
	 */
	public void setCustomButtons(AbstractButton[] buttons) {
		customButtons = buttons;
		if ((buttons == null) || (buttons.length == 0)) {
			remove(buttonPanel);
			return;
		}
		if (buttonPanel == null) {
			buttonPanel = new JPanel(new FlowLayout());
		} else {
			buttonPanel.removeAll();
		}
		for (int i = 0; i < buttons.length; i++) {
			buttonPanel.add(buttons[i]);
		}
		add(buttonPanel, BorderLayout.NORTH);
	}

	JPanel getButtonPanel() {
		checkGUI();
		return buttonPanel;
	}

	/**
	 * Gets an undoable edit.
	 *
	 * @param type    may be ADD_EDIT, REMOVE_EDIT, NAME_EDIT, or EXPRESSION_EDIT
	 * @param redo    the new state
	 * @param redoRow the newly selected row
	 * @param redoCol the newly selected column
	 * @param undo    the previous state
	 * @param undoRow the previously selected row
	 * @param undoCol the previously selected column
	 * @param name    the name of the edited object
	 */
	protected UndoableEdit getUndoableEdit(int type, Object redo, int redoRow, int redoCol, Object undo, int undoRow,
			int undoCol, String name) {
		if (type == EXPRESSION_EDIT) {
			ArrayList<AbstractButton> selectedButtons = new ArrayList<AbstractButton>();
			undo = new Object[] { undo, selectedButtons };
			redo = new Object[] { redo, selectedButtons };
			if (customButtons != null) {
				for (AbstractButton b : customButtons) {
					if (b.isSelected()) {
						selectedButtons.add(b);
					}
				}
			}
		}
		return new DefaultEdit(this, type, redo, redoRow, redoCol, undo, undoRow, undoCol, name);
	}

	/**
	 * Determines if an object's name is editable.
	 *
	 * @param obj the object
	 * @return true if the name is editable
	 */
	public boolean isNameEditable(FObject obj) {
		return true;
	}

	/**
	 * Determines if an object's expression is editable.
	 *
	 * @param obj the object
	 * @return true if the expression is editable
	 */
	public boolean isExpressionEditable(FObject obj) {
		return true;
	}

	/**
	 * Determines if an object is removable.
	 *
	 * @param obj the object
	 * @return true if removable
	 */
	protected boolean isRemovable(FObject obj) {
		return !isImportant(obj) && isNameEditable(obj) && isExpressionEditable(obj);
	}

	/**
	 * Determines if an object is important.
	 *
	 * @param obj the object
	 * @return true if important
	 */
	abstract protected boolean isImportant(FObject obj);

	/**
	 * Sets the anglesInDegrees flag. Angles are displayed in degrees when true,
	 * radians when false.
	 *
	 * @param degrees true to display angles in degrees
	 */
	public void setAnglesInDegrees(boolean degrees) {
		anglesInDegrees = degrees;
		if (!haveGUI())
			return;
		table.repaint();
	}

	/**
	 * Evaluates all current objects.
	 */
	abstract public void evaluateAll();

	protected void setArrays() {
		// refresh names array
		evaluate.clear();
		circularErrors.clear();
		// sortedObjects.clear();
		errors.clear();
		int nObj = objects.size();
		if (names.length != nObj) {
			names = new String[nObj];
		}
		for (int i = 0; i < names.length; i++) {
			names[i] = getName(objects.get(i));
		}
		// sort the objects by name length
		if (nObj == 0)
			return;
//		sortedObjects.add(objects.get(0));
//		for (int i = 1; i < nObj; i++) {
//			int size = sortedObjects.size();
//			for (int j = 0; j < size; j++) {
//				FObject obj = objects.get(i);
//				String name = getName(obj);
//				if (name.length() > getName(sortedObjects.get(j)).length()) {
//					sortedObjects.add(j, obj);
//					break;
//				} else if (j == size - 1) {
//					sortedObjects.add(obj);
//				}
//			}
//		}
		// check for circular references
		for (int i = 0; i < nObj; i++) {
			if (hasReference(i, i)) {
				circularErrors.set(i);
			}
		}
		// find all functions that reference circular errors
		if (!circularErrors.isEmpty()) {
			for (int j = circularErrors.nextSetBit(0); j >= 0; j = circularErrors.nextSetBit(j + 1)) {
				for (int i = 0; i < nObj; i++) {
					if (hasReference(i, j)) {
						errors.set(i);
						// DB commented out break since need to set ALL errors, not just first found
//						break;
					}
				}
			}
		}
		// establish evaluation order
		BitSet temp = new BitSet(nObj);
		temp.set(0, nObj);
		// ArrayList<FObject> temp = new ArrayList<FObject>(objects);
		temp.andNot(errors);
		BitSet names = new BitSet(nObj);
		while (!temp.isEmpty()) {
			for (int i = temp.nextSetBit(0); i >= 0; i = temp.nextSetBit(i + 1)) {
				FObject next = objects.get(i);
				BitSet references = getReferences(i, null);
				int n = references.cardinality();
				if (n > 0)
					references.or(names);
				// The idea here is that "A contains B" iff (A or B) == A.
				// That is, if no more bits were added. So we do a fast cardinality test
				// rather than a full equivalence test. BitSets are GREAT!!
				if (n == 0 || references.cardinality() == names.cardinality()) {
					evaluate.add(next);
					names.set(i);
					temp.clear(i);
				}
			}
		}
	}

	public boolean hasReference(int i1, int i2) {
		return getReferences(i1, null).get(i2);
	}

	/**
	 * Gets the BitSet of indexes in objects of this class referenced in a function
	 * expression of this class either directly or indirectly.
	 *
	 * @param iObj the objects index of this item * @param references a BitSet to
	 *             add references to (may be null)
	 * @return the BitSet of referenced objects
	 */
	private BitSet getReferences(int iObj, BitSet references) {
		FObject obj = objects.get(iObj);
		int nObj = objects.size();
		if (references == null) {
			references = new BitSet(nObj);
		}
		String eqn = UserFunction.padNames(getExpression(obj));
		BitSet directReferences = new BitSet();
		for (int i = 0; i < nObj; i++) {
			if (i == iObj)
				continue;
			if (UserFunction.containsWord(eqn, getName(objects.get(i)))) {
				directReferences.set(i);
				if (!references.get(i)) {
					references.set(i);
					references.or(getReferences(i, references));
				}
			}
		}
		setReferences(obj, directReferences);
		return references;
	}

	/**
	 * Determines if a test expression is valid.
	 *
	 * @param statement
	 * @return true if valid
	 */
	protected boolean isValidExpression(String expression) {
		Parameter p = new Parameter("xxzz", expression); //$NON-NLS-1$
		String s = getVariablesString(""); //$NON-NLS-1$
		String start = ToolsRes.getString("FunctionPanel.Instructions.ValueCell"); //$NON-NLS-1$
		if (!s.startsWith(start)) {
			return !Double.isNaN(p.evaluate(new Parameter[0]));
		}
		String[] names = s.substring(start.length()).split(" "); //$NON-NLS-1$
		ArrayList<FObject> temp = new ArrayList<FObject>();
		for (String name : names) {
			Parameter next = new Parameter(name, "1"); //$NON-NLS-1$
			temp.add(next);
		}
		double result = p.evaluate(temp);
		return !Double.isNaN(result);
	}

	/**
	 * Determines if a name is referenced by any functions in this editor
	 * 
	 * @param name the name to look for
	 * @param checked a set of previously checked names (to prevent endless loops)
	 * @return
	 */
	protected boolean references(String name, HashSet<String> checked) {
		if (checked.contains(name))
			return false;
		FObject obj = getObject(name);
		if (obj == null)
			return false;
		checked.add(name);
		String eqn = UserFunction.padNames(getExpression(obj));
		for (int i = 0, n = objects.size(); i < n; i++) {
			FObject next = objects.get(i);
			if (next == obj) {
				continue;
			}
			name = getName(next);
			if (UserFunction.containsWord(eqn, name) || references(name, checked))
				return true;
		}
		return false;
	}

	/**
	 * Subclasses implement to set objects referenced in an object's expression.
	 */
	abstract protected void setReferences(FObject obj, BitSet directRefrences);

	protected boolean addButtonPanel = true;

	MouseListener tableFocuser = new MouseAdapter() {
		@Override
		public void mousePressed(MouseEvent e) {
			table.requestFocusInWindow();
			functionPanel.clearSelection();
		}

	};

	protected String newButtonTipText;
	protected String titledBorderText;
	private boolean haveGUI;

	protected boolean haveGUI() {
		return haveGUI;
	}

	abstract protected void setTitles();

	/**
	 * Creates the GUI.
	 */
	protected void createGUI() {
		titledBorder = BorderFactory.createTitledBorder(""); //$NON-NLS-1$
		setBorder(titledBorder);
		// create table and scroller
		table = new FTable(this, tableModel);
		JScrollPane tableScroller = new JScrollPane(table);
		tableScroller.createHorizontalScrollBar();
		add(tableScroller, BorderLayout.CENTER);
		if (addButtonPanel) {
			buttonPanel = new JPanel(new FlowLayout());
			newButton = new JButton();
			newButton.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					String name = getDefaultName();
					FObject obj = createUniqueObject(null, name, false);
					addObject(obj, true);
				}

			});
			cutButton = new JButton();
			cutButton.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					FObject[] array = getSelectedObjects();
					copy(array);
					for (int i = array.length; i > 0; i--) {
						removeObject(array[i - 1], true);
					}
					evaluateAll();
				}

			});
			copyButton = new JButton();
			copyButton.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					copy(getSelectedObjects());
				}

			});
			pasteButton = new JButton();
			pasteButton.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					pasteAction();
				}

			});
			buttonPanel.add(newButton);
			buttonPanel.add(copyButton);
			buttonPanel.add(cutButton);
			buttonPanel.add(pasteButton);
			add(buttonPanel, BorderLayout.NORTH);
			buttonPanel.addMouseListener(tableFocuser);
//BH twice?		buttonPanel.addMouseListener(tableFocuser);
		}
		table.getTableHeader().addMouseListener(tableFocuser);
		tableScroller.addMouseListener(tableFocuser);
		addMouseListener(tableFocuser);
		haveGUI = true;
	}

	String lang;
	/**
	 * Refreshes the GUI.
	 */
	public void refreshGUI() {
		if (!haveGUI)
			return;
		if (lang == ToolsRes.getLanguage())
			return;
		lang = ToolsRes.getLanguage();
		setTitles();
		titledBorder.setTitle(
				titledBorderText == null ? ToolsRes.getString("FunctionEditor.Border.Title") : titledBorderText); //$NON-NLS-1$
		if (addButtonPanel) {
			cutButton.setText(ToolsRes.getString("FunctionEditor.Button.Cut")); //$NON-NLS-1$
			cutButton.setToolTipText(ToolsRes.getString("FunctionEditor.Button.Cut.Tooltip")); //$NON-NLS-1$
			copyButton.setText(ToolsRes.getString("FunctionEditor.Button.Copy")); //$NON-NLS-1$
			copyButton.setToolTipText(ToolsRes.getString("FunctionEditor.Button.Copy.Tooltip")); //$NON-NLS-1$
			pasteButton.setText(ToolsRes.getString("FunctionEditor.Button.Paste")); //$NON-NLS-1$
			pasteButton.setToolTipText(ToolsRes.getString("FunctionEditor.Button.Paste.Tooltip")); //$NON-NLS-1$
			newButton.setText(ToolsRes.getString("FunctionEditor.Button.New")); //$NON-NLS-1$
			newButton.setToolTipText(newButtonTipText == null ? ToolsRes.getString("FunctionEditor.Button.New.Tooltip") //$NON-NLS-1$
					: newButtonTipText);
		}
		sciFormat0000.setDecimalFormatSymbols(OSPRuntime.getDecimalFormatSymbols());
		decimalFormat.setDecimalFormatSymbols(OSPRuntime.getDecimalFormatSymbols());		
		for (int i = 2; --i >= 0;)
			table.getColumnModel().getColumn(i).setHeaderValue(tableModel.getColumnName(i));
 		//might as well just repaint the whole thing, for decimal separations
 		//table.getTableHeader().repaint();
 		repaint();
// original
//		discards any table columns that it had and reallocates
//	    default columns in the order they appear in the model. This is the
//	    same as calling setModel(TableModel) on the JTable.
//		int[] rows = table.getSelectedRows();
//		int col = table.getSelectedColumn();
//		tableModel.fireTableStructureChanged(); // refreshes table header strings
//	    revalidate();
//		for (int i = 0; i < rows.length; i++) {
//			table.addRowSelectionInterval(rows[i], rows[i]);
//		}
//		if (rows.length > 0) {
//			table.setColumnSelectionInterval(col, col);
//			table.requestFocusInWindow();
//		}
 		
 		// BH must recreate the popupEditor?
 		if (popupEditor != null && popupEditor.isVisible()) {
 			// should not be possible for a modal dialog, but covering this.
			tableCellEditor.stopCellEditing();
 		}
		popupEditor = null;
	}

	/**
	 * Sets the border title.
	 */
	public void setBorderTitle(String title) {
		checkGUI();
		titledBorder.setTitle(title);
	}

	/**
	 * Refreshes button states.
	 */
	protected void enableMenuButtons() {
		if (!addButtonPanel || !haveGUI)
			return;
		FObject o = getSelectedObject();
		copyButton.setEnabled(o != null);
		cutButton.setEnabled(o != null && isRemovable(getSelectedObject()));
		if (OSPRuntime.isJS) {
			pasteButton.setEnabled(true);
		} else {
			getClipboardContentsAsync((contents) -> {
				pasteButton.setEnabled(contents != null);
			});
		}
	}

	@Override
	public void setVisible(boolean visible) {
		super.setVisible(visible);
		if (visible)
			enableMenuButtons();
	}

	/**
	 * Gets the param editor that defines parameters for functions.
	 */
	protected ParamEditor getParamEditor() {
		return paramEditor;
	}

	/**
	 * Sets the param editor that defines parameters for functions. By default, the
	 * editor pasted in is ignored unless not yet set.
	 */
	protected void setParamEditor(ParamEditor editor) {
		if ((paramEditor == null) && (editor != null)) {
			paramEditor = editor;
			evaluateAll();
			refreshGUI();
		}
	}

	/**
	 * Gets the FunctionPanel that manages this editor.
	 */
	public FunctionPanel getFunctionPanel() {
		return functionPanel;
	}

	/**
	 * Sets the FunctionPanel that contains this editor.
	 *
	 * @param panel the function panel
	 */
	public void setFunctionPanel(FunctionPanel panel) {
		functionPanel = panel;
	}

	/**
	 * Returns the default name for newly created objects.
	 */
	protected String getDefaultName() {
		return ToolsRes.getString("FunctionEditor.New.Name.Default"); //$NON-NLS-1$
	}

	/**
	 * Returns a String with the names of variables available for expressions. This
	 * default returns the names of all objects in this panel except the selected
	 * object.
	 * 
	 * @param separator
	 * @return
	 */
	protected String getVariablesString(String separator) {
		String selectedName = getName(getSelectedObject());
		StringBuffer vars = new StringBuffer(""); //$NON-NLS-1$
		if (skipAllName == null || !skipAllName.equals(selectedName)) { // $NON-NLS-1$
			for (int i = 0; i < names.length; i++) {
				if (names[i].equals(selectedName)) {
					continue;
				}
				vars.append(" ");
				vars.append(names[i]);
			}
		}
		return getVariablesString(vars, separator);
	}

	public String getVariablesString(StringBuffer vars, String separator) {
		return (vars.length() == 0 ? ToolsRes.getString("FunctionPanel.Instructions.Help")
				: ToolsRes.getString("FunctionPanel.Instructions.ValueCell") //$NON-NLS-1$
						+ separator + vars.substring(1));
	}

	/**
	 * Returns the number of removable rows.
	 */
	private int getRemovableRowCount() {
		int n = 0;
		for (int i = objects.size(); --i >= 0;) {
			if (isRemovable(objects.get(i)))
				n++;
		}
		return n;
	}

	/**
	 * Returns the number of editable rows.
	 */
	protected int getPartlyEditableRowCount() {
		int n = 0;
		for (int i = objects.size(); --i >= 0;) {
			FObject obj = objects.get(i);
			if (isNameEditable(obj) || isExpressionEditable(obj)) {
				n++;
			}
		}
		return n;
	}

	/**
	 * Returns true if the object expression is invalid.
	 */
	abstract protected boolean isInvalidExpression(FObject obj);

	/**
	 * Returns true if any objects have invalid expressions.
	 */
	public boolean containsInvalidExpressions() {
		for (int i = objects.size(); --i >= 0;) {
			if (isInvalidExpression(objects.get(i))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Copies an array of objects to the clipboard.
	 *
	 * @param array the array
	 */
	private void copy(Object[] array) {
		if ((array != null) && (array.length > 0)) {
			XMLControl control = new XMLControlElement(this);
			control.setValue("selected", array); //$NON-NLS-1$
			OSPRuntime.copy(control.toXML(), null);
			pasteButton.setEnabled(true);
			firePropertyChange(PROPERTY_FUNCTIONEDITOR_CLIPBOARD, null, null); // $NON-NLS-1$
		}
	}

	/**
	 * Pastes the clipboard contents.
	 */
	protected void pasteAction() {
		getClipboardContentsAsync((controls) -> {
			if (controls == null) {
				return;
			}
			for (int i = 0; i < controls.length; i++) {
				// create a new object
				FObject obj = (FObject) controls[i].loadObject(null);
				addObject(obj, true);
			}
			evaluateAll();
		});
	}

	/**
	 * Gets the clipboard contents.
	 */
	protected void getClipboardContentsAsync(Consumer<XMLControl[]> c) {
		OSPRuntime.paste((dataString) -> {
			if (dataString != null) {
				XMLControlElement control = new XMLControlElement();
				control.readXML(dataString);
				if (control.getObjectClass() == this.getClass()) {
					List<XMLProperty> list = control.getPropsRaw();
					for (int i = 0, n = list.size(); i < n; i++) {
						XMLProperty prop = list.get(i);
						if (prop.getPropertyName().equals("selected")) { //$NON-NLS-1$
							c.accept(prop.getChildControls());
							return;
						}
					}
				}
			}
			c.accept(null);
		});
	}

	/**
	 * Returns the currently selected object, if any.
	 */
	protected FObject getSelectedObject() {
		if (table == null)
			return null;
		int row = table.getSelectedRow();
		if (row == -1) {
			return null;
		}
		return objects.get(row);
	}

	/**
	 * Returns the currently selected objects, if any.
	 */
	protected FObject[] getSelectedObjects() {
		if (table == null)
			return null;
		int[] rows = table.getSelectedRows();
		FObject[] selected = new FObject[rows.length];
		for (int i = 0; i < rows.length; i++) {
			selected[i] = objects.get(rows[i]);
		}
		return selected;
	}

	/**
	 * Creates an object with specified name and expression. An existing object may
	 * be passed in for modification or cloning, but there is no guarantee the same
	 * object will be returned.
	 *
	 * @param name       the name
	 * @param expression the expression
	 * @param obj        an object to assign values (may be null)
	 * @return the object
	 */
	abstract protected FObject createObject(String name, String expression, FObject obj);

	/**
	 * Returns true if a name is forbidden or in use.
	 *
	 * @param obj  the object (may be null)
	 * @param name the proposed name for the object
	 * @return true if disallowed
	 */
	protected boolean isDisallowedName(FObject obj, String name) {
		if (forbiddenNames.contains(name)) {
			return true;
		}
		Iterator<FObject> it = objects.iterator();
		while (it.hasNext()) {
			FObject next = it.next();
			if (next == obj) {
				continue;
			}
			if (name.equals(getName(next))) {
				return true;
			}
		}
		if ((paramEditor != null) && (paramEditor != this)) { // check for
			Parameter[] params = paramEditor.getParameters();
			for (int i = 0; i < params.length; i++) {
				if ((params[i] != obj) && name.equals(params[i].getName())) {
					return true;
				}
			}
		}
		return !Double.isNaN(getNumber(name));
	}

	private static double getNumber(String name) {
		if (couldBeNumber(name)) {
			try {
				return Double.parseDouble(name);
			} catch (NumberFormatException e) {
			}
		}
		return Double.NaN;
	}

	/**
	 * before we test for a NFE, at least check that it COULD be a number. I is for
	 * "Infinity"
	 * 
	 * @param n
	 * @return
	 */
	private static boolean couldBeNumber(String n) {
		return (n.length() > 0 && "+-.I0123456789".indexOf(n.charAt(0)) >= 0);
	}

	/**
	 * Returns a valid function name by removing spaces and symbols.
	 *
	 * @param proposed the proposed name
	 * @return a valid name
	 */
	private String getValidName(String proposedName) {
		if (proposedName == null || proposedName.trim().equals("")) { //$NON-NLS-1$
			return ""; //$NON-NLS-1$
		}
		String name = proposedName;
		ArrayList<String> invalid = getInvalidTokens(name);
		while (!invalid.isEmpty()) {
			for (Iterator<String> it = invalid.iterator(); it.hasNext();) {
				String next = it.next();
				int n = name.indexOf(next);
				while (n > -1) {
					name = (n == 0) ? name.substring(next.length())
							: name.substring(0, n) + name.substring(n + next.length());
					n = name.indexOf(next);
				}
			}
			String input = GUIUtils.showInputDialog(FunctionEditor.this,
					ToolsRes.getString("FunctionEditor.Dialog.InvalidName.Message"), //$NON-NLS-1$
					ToolsRes.getString("FunctionEditor.Dialog.InvalidName.Title"), //$NON-NLS-1$
					JOptionPane.WARNING_MESSAGE, name);
			if (input == null) {
				return null;
			}
			if (input.equals(name)) {
				break;
			}
			name = input;
			invalid = getInvalidTokens(name);
		}
		if (name.length() > 0 && Character.isDigit(name.charAt(0))) {
			// warn users and don't accept names that start with a number
			JOptionPane.showMessageDialog(FunctionEditor.this,
					ToolsRes.getString("FunctionEditor.Dialog.InvalidNumberInName.Text"), //$NON-NLS-1$
					ToolsRes.getString("FunctionEditor.Dialog.InvalidName.Title"), //$NON-NLS-1$
					JOptionPane.WARNING_MESSAGE);
			return ""; //$NON-NLS-1$
		}
		return name;
	}

	/**
	 * Returns a list of invalid tokens found in the name. Invalid tokens include
	 * spaces and mathematical symbols.
	 *
	 * @param name the name
	 * @return a list of invalid tokens
	 */
	private ArrayList<String> getInvalidTokens(String name) {
		ArrayList<String> invalid = new ArrayList<String>();
		if (name.indexOf(" ") > -1) { //$NON-NLS-1$
			invalid.add(" "); //$NON-NLS-1$
		}
		String[] suspects = FunctionTool.parserOperators;
		for (int i = 0; i < suspects.length; i++) {
			if (name.indexOf(suspects[i]) > -1) {
				invalid.add(suspects[i]);
			}
		}
		return invalid;
	}

	/**
	 * Creates an object with a unique name.
	 *
	 * @param obj            the object (may be null)
	 * @param proposedName   the proposed name
	 * @param confirmChanges true to require user to confirm changes
	 * @return the object
	 */
	protected FObject createUniqueObject(FObject obj, String proposedName, boolean confirmChanges) {
		// construct a unique name from that proposed if nec
		proposedName = getValidName(proposedName);
		if (proposedName == null || proposedName.trim().equals("")) { //$NON-NLS-1$
			return null;
		}
		String name = proposedName;
		while (isDisallowedName(obj, proposedName)) {
			int i = 0;
			while (isDisallowedName(obj, name)) {
				i++;
				name = proposedName + i;
			}
			if (!confirmChanges) {
				break;
			}
			String input = GUIUtils.showInputDialog(this, "\"" + proposedName + "\" " + //$NON-NLS-1$ //$NON-NLS-2$
					ToolsRes.getString("FunctionEditor.Dialog.DuplicateName.Message"), //$NON-NLS-1$
					ToolsRes.getString("FunctionEditor.Dialog.DuplicateName.Title"), //$NON-NLS-1$
					JOptionPane.WARNING_MESSAGE, name);
			if (input == null) {
				return null;
			}
			if (input.equals("") || input.equals(name)) { //$NON-NLS-1$
				break;
			}
			name = proposedName = input;
		}
		String expression = (obj == null) ? SuryonoParser.NULL : getExpression(obj); //$NON-NLS-1$
		return createObject(name, expression, obj);
	}

	/**
	 * Class description
	 *
	 */
	public static class FTable extends JTable {
		public boolean selectOnFocus = true;
		int rowToSelect, columnToSelect;
		private FunctionEditor editor;

		// constructor
		FTable(FunctionEditor functionEditor, TableModel model) {
			this.editor = functionEditor;
			setModel(model);
			setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
			setColumnSelectionAllowed(false);
			getTableHeader().setReorderingAllowed(false);
			setGridColor(Color.BLACK);
			addMouseListener(new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					doMousePressed(e);
				}

				@Override
				public void mouseClicked(MouseEvent e) {
					if (OSPRuntime.isPopupTrigger(e)) {
						doMouseClicked(e);
					}
				}

			});
			addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent e) {
					doFocusGained();
				}

				@Override
				public void focusLost(FocusEvent e) {
					rowToSelect = Math.max(0, getSelectedRow());
					columnToSelect = Math.max(0, getSelectedColumn());
				}

			});
			// enter key action starts editing
			InputMap im = getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
			Action enterAction = new AbstractAction() {
				@Override
				public void actionPerformed(ActionEvent e) {
					doEnterAction(e);
				}

			};
			KeyStroke enter = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0);
			OSPRuntime.setOSPAction(im, enter, "enter", getActionMap(), enterAction);
			// tab key tabs to next editable cell or component
			KeyStroke tab = KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0);
			Action tabAction = new AbstractAction() {
				@Override
				public void actionPerformed(ActionEvent e) {
					doTabAction();
				}

			};
			getActionMap().put(im.get(tab), tabAction);
		}

		protected void doTabAction() {
			int rowCount = getRowCount();
			int row = rowToSelect;
			int col = columnToSelect;
			boolean atEnd = ((col == 1) && (row == rowCount - 1));
			// determine next cell row and column
			col = (col == 0) ? 1 : 0;
			row = (col == 0) ? ((row == getRowCount() - 1) ? 0 : row + 1) : row;
			if (isEditing()) {
				rowToSelect = row;
				columnToSelect = col;
				editor.tableCellEditor.stopCellEditing();
			}
			if (atEnd) {
				editor.functionPanel.tabToNext(editor);
				clearSelection();
			} else {
				requestFocusInWindow();
				selectCell(row, col);
				editor.functionPanel.refreshInstructions(editor, col);
			}
		}

		protected void doEnterAction(ActionEvent e) {
			// start editing
			JTable table = (JTable) e.getSource();
			int row = table.getSelectedRow();
			int column = table.getSelectedColumn();
			table.editCellAt(row, column, e);
			editor.tableCellEditor.field.requestFocus();
			editor.tableCellEditor.field.selectAll();			
		}

		protected void doFocusGained() {
			firePropertyChange("focus", null, null); //$NON-NLS-1$
			if (getRowCount() == 0) {
				editor.functionPanel.tabToNext(editor);
				return;
			}
			if (selectOnFocus && (getRowCount() > 0)) {
				selectCell(rowToSelect, columnToSelect);
				int col = getSelectedColumn();
				editor.functionPanel.refreshInstructions(editor, col);
			}
			selectOnFocus = true;
		}

		protected void doMouseClicked(MouseEvent e) {
			int col = columnAtPoint(e.getPoint());
			if (col != 0)
				return;
			int row = rowAtPoint(e.getPoint());
			if (editor.tableModel.isCellEditable(row, col)) {
				String name = (String) getValueAt(row, col);
				FObject obj = editor.getObject(name);
				String desc = editor.getDescription(obj);
				String message = ToolsRes.getString("FunctionEditor.Dialog.SetDescription.Message"); //$NON-NLS-1$
				message += " \"" + name + "\""; //$NON-NLS-1$ //$NON-NLS-2$
				String input = GUIUtils.showInputDialog(editor, message,
						ToolsRes.getString("FunctionEditor.Dialog.SetDescription.Title"), //$NON-NLS-1$
						JOptionPane.PLAIN_MESSAGE, desc);
				if (input == null || input.equals(desc)) {
					return;
				}
				desc = input;
				editor.setDescription(obj, desc);
			}
		}

		protected void doMousePressed(MouseEvent e) {
			int row = rowAtPoint(e.getPoint());
			int col = columnAtPoint(e.getPoint());
			if (OSPRuntime.isPopupTrigger(e)) {
				String name = getValueAt(row, 0).toString();
				if (name.contains(THETA) || name.contains(OMEGA)) {
					JPopupMenu popup = new JPopupMenu();
					JMenuItem item = new JMenuItem();
					item.setText(editor.anglesInDegrees
							? ToolsRes.getString("FunctionEditor.Popup.MenuItem.SwitchToRadians") //$NON-NLS-1$
							: ToolsRes.getString("FunctionEditor.Popup.MenuItem.SwitchToDegrees")); //$NON-NLS-1$
					item.addActionListener(new ActionListener() {
						@Override
						public void actionPerformed(ActionEvent e) {
							
							editor.setAnglesInDegrees(!editor.anglesInDegrees);
							editor.firePropertyChange(PROPERTY_FUNCTIONEDITOR_ANGLESINRADIANS,
									null, !editor.anglesInDegrees); // $NON-NLS-1$
						}
					});
					popup.add(item);
					popup.show(this, e.getX(), e.getY());
				}
			}
			rowToSelect = row;
			columnToSelect = col;
			if (!editor.tableModel.isCellEditable(row, col)) {
				editor.functionPanel.clearSelection();
				selectOnFocus = false;
			} else if (e.getClickCount() == 1) {
				editor.functionPanel.refreshInstructions(editor, col);
				selectOnFocus = hasFocus();
			}
		}

		public void selectCell(int row, int col) {
			// trap for high row numbers
			if (row == getRowCount()) {
				row = getRowCount() - 1;
				col = 0;
			}
			if (row == -1) {
				return;
			}
			while (!isCellEditable(row, col)) {
				if (col == 0) {
					col = 1;
				} else {
					col = 0;
					row += 1;
				}
				if (row == getRowCount()) {
					row = 0;
				}
				if ((row == getSelectedRow()) && (col == getSelectedColumn())) {
					break;
				}
			}
			rowToSelect = row;
			columnToSelect = col;
			changeSelection(row, col, false, false);
		}

		// gets the cell editor
		@Override
		public TableCellEditor getCellEditor(int row, int column) {
			editor.tableCellEditor.isExpression = column == 1;
			return editor.tableCellEditor;
		}

		// gets the cell renderer
		@Override
		public TableCellRenderer getCellRenderer(int row, int column) {
			return editor.tableCellRenderer;
		}

		@Override
		public void setFont(Font font) {
			super.setFont(font);
			getTableHeader().setFont(font);
			editor.tableCellRenderer.font = font;
			editor.tableCellEditor.field.setFont(font);
			int size = Math.max(font.getSize(), 24);
			editor.tableCellEditor.popupField.setFont(font.deriveFont((float) size));
			setRowHeight(font.getSize() + 4);
		}

	}

	/**
	 * The table model.
	 */
	protected static class TableModel extends AbstractTableModel {
		boolean settingValue = false;
		private FunctionEditor editor;

		public TableModel(FunctionEditor functionEditor) {
			this.editor = functionEditor;
		}

		// returns the number of columns in the table
		@Override
		public int getColumnCount() {
			return 2;
		}

		// returns the number of rows in the table
		@Override
		public int getRowCount() {
			return editor.objects.size();
		}

		// gets the name of the column
		@Override
		public String getColumnName(int col) {
			return (col == 0) ? ToolsRes.getString("FunctionEditor.Table.Column.Name") : //$NON-NLS-1$
					ToolsRes.getString("FunctionEditor.Table.Column.Value"); //$NON-NLS-1$
		}

		// gets the value in a cell
		@Override
		public Object getValueAt(int row, int col) {
			FObject obj = editor.objects.get(row);
			String name = editor.getName(obj);
			if (col == 0)
				return name;
			String expression = editor.getExpression(obj);
			// for angles in degrees, convert
			if (editor.anglesInDegrees && (name.indexOf(THETA) >= 0 || name.indexOf(OMEGA) >= 0)) {
				// use periods as decimal separators for parsing
				// but don't make substitutions in "if" statements since they use commas
				String express = expression;
				if (express.indexOf("if") == -1) { //$NON-NLS-1$
					express = express.replaceAll(",", "."); //$NON-NLS-1$ //$NON-NLS-2$
				}
				double value = getNumber(express);
				if (Double.isNaN(value))
					return expression;
				String s = format(value * 180 / Math.PI, 0.0001);
				boolean isOmega = (name.indexOf(OMEGA) >= 0);
				if (isOmega || name.indexOf(THETA) >= 0)
//					s += DEGREES + (isOmega ? "/s" : "");
					s += DEGREES;
				return s;
			}
			// for other names, return expression with appropriate decimal separator
			if (expression.indexOf("if") == -1) { //$NON-NLS-1$
				boolean isComma = OSPRuntime.getCurrentDecimalSeparator() == OSPRuntime.DECIMAL_SEPARATOR_COMMA;
				String express = expression;
				if (isComma)
					express = express.replaceAll("\\.", ","); //$NON-NLS-1$ //$NON-NLS-2$
				else
					express = express.replaceAll(",", "."); //$NON-NLS-1$ //$NON-NLS-2$
				return express;
			}
			return expression;
		}

		// changes the value of a cell
		@Override
		public void setValueAt(Object value, int row, int col) {
			if (settingValue) {
				return;
			}
			if (value instanceof String) {
				String val = (String) value;
				int n = val.indexOf(DEGREES);
				if (n >= 0)
					val = val.substring(0, n);
				// get previous state for undoable edit
				String prev = null;
				int type = 0;
				FObject obj = editor.objects.get(row);
				if (col == 0) { // name
					prev = editor.getName(obj);
					type = NAME_EDIT;
					settingValue = true;
					if (!val.equals(prev)) {
						obj = editor.createUniqueObject(obj, val, true);
						// name may have changed
						val = editor.getName(obj);
					}
					settingValue = false;
					if (obj == null || val.equals(prev)) {
						editor.functionPanel.refreshInstructions(editor, 0);
						return;
					}
					editor.objects.remove(row);
					editor.objects.add(row, obj);
				} else { // expression
					prev = editor.getExpression(obj);
					type = EXPRESSION_EDIT;
					if (val.equals(prev)) {
						editor.functionPanel.refreshInstructions(editor, 1);
						return;
					}
					if (val.equals("")) { //$NON-NLS-1$
						val = SuryonoParser.NULL;
					}
					String name = editor.getName(obj);
					if (editor.anglesInDegrees && (name.indexOf(THETA) >= 0 || name.indexOf(OMEGA) >= 0)) {
						double d = getNumber(val);
						if (!Double.isNaN(d))
							val = String.valueOf(d * Math.PI / 180);
					}
					obj = editor.createObject(editor.getName(obj), val, obj);
					editor.objects.remove(row);
					editor.objects.add(row, obj);
				}
				editor.evaluateAll();
				editor.table.repaint();
				UndoableEdit edit = null;
				if (undoEditsEnabled) {
					// create undoable edit
					edit = editor.getUndoableEdit(type, val, row, col, prev, row, col, editor.getName(obj));
				}
				// inform listeners
				editor.firePropertyChange("edit", editor.getName(obj), edit); //$NON-NLS-1$
				editor.functionPanel.refreshInstructions(editor, col);
			}
		}

		// determines if a cell is editable
		@Override
		public boolean isCellEditable(int row, int col) {
			FObject obj = editor.objects.get(row);
			return (col == 0 ? editor.isNameEditable(obj) : editor.isExpressionEditable(obj));
		}

	}

	JDialog popupEditor;

	private static class CellEditor extends AbstractCellEditor implements TableCellEditor {
		JPanel panel = new JPanel(new BorderLayout());
		JTextField field = new JTextField();
		boolean keyPressed = false;
		boolean mouseClicked = false;
		JPanel editorPane;
		JPanel dragPane;
		JTextField popupField = new JTextField();
		JTextPane variablesPane;
		JButton revertButton;
		ValueMouseControl valueMouseController;
		int minPopupWidth, varBegin, varEnd;
		FObject prevObject;
		String prevName, prevExpression;
		boolean isExpression;
		private FunctionEditor editor;

		// Constructor.
		CellEditor(FunctionEditor functionEditor) {
			this.editor = functionEditor;
			panel.setFocusable(false);
			panel.add(field, BorderLayout.CENTER);
			panel.setOpaque(false);
			panel.setBorder(BorderFactory.createEmptyBorder(0, 1, 1, 2));
			field.setBorder(null);
			field.setEditable(true);
			field.setFont(field.getFont().deriveFont(18f));
			field.addKeyListener(new KeyAdapter() {
				@Override
				public void keyPressed(KeyEvent e) {
					if (e.getKeyCode() == KeyEvent.VK_ENTER) {
						keyPressed = true;
						stopCellEditing();
					} else {
						field.setBackground(Color.yellow);
					}
				}

			});
			field.addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent e) {
					doFocusGained();
				}

				@Override
				public void focusLost(FocusEvent e) {
					doFocusLost();
				}

			});
		}

		protected void doFocusLost() {
			if (!mouseClicked) {
				stopCellEditing();
			}
			if (keyPressed) {
				keyPressed = false;
				editor.requestFocusInWindow();
			}
		}

		protected void doFocusGained() {
			stopCellEditing();
			undoEditsEnabled = true;
			mouseClicked = false;
			editor.table.clearSelection();
		}

		// Gets the component to be displayed while editing.
		@Override
		public Component getTableCellEditorComponent(JTable atable, Object value, boolean isSelected, int row,
				int column) {
			editor.table.rowToSelect = row;
			editor.table.columnToSelect = column;
			undoEditsEnabled = false;
			JDialog popup = getPopupEditor();
			if (editor.functionPanel.functionTool != null) {
				// set font level of popup editor
				int level = editor.functionPanel.functionTool.getFontLevel();
				FontSizer.setFonts(popup, level);
			}
			editor.dragLabel.setText(ToolsRes.getString("FunctionEditor.DragLabel.Text")); //$NON-NLS-1$

			prevObject = editor.objects.get(row);
			if (prevObject != null) {
				prevName = editor.getName(prevObject);
				prevExpression = editor.getExpression(prevObject);
			}

			// BH bug here after language change, this can popup with "4,000" not "4.000"
			String val = value.toString();
			if (prevObject != null && column > 0) {
				int n = val.indexOf(DEGREES);
				if (n >= 0) {
					val = val.substring(0, n);
				} else {
					val = prevExpression;
				}
			}

			popupField.setText(val);
			popupField.requestFocusInWindow();
			setInitialValues();
			popupField.selectAll();
			popupField.setBackground(Color.WHITE);
			if (column == 1) {
				variablesPane.setText(editor.getVariablesString(":\n")); //$NON-NLS-1$
				StyledDocument doc = variablesPane.getStyledDocument();
				Style blue = doc.getStyle("blue"); //$NON-NLS-1$
				doc.setCharacterAttributes(0, variablesPane.getText().length(), blue, false);
				popup.getContentPane().add(variablesPane, BorderLayout.CENTER);
			} else {
				popup.getContentPane().remove(variablesPane);
			}
			Rectangle cell = editor.table.getCellRect(row, column, true);
			minPopupWidth = cell.width + 2;
			boolean b = dragPane.isVisible();
			dragPane.setVisible(true);
			Dimension dim = resizePopupEditor();
			dragPane.setVisible(b);
			Point p = editor.table.getLocationOnScreen();
			popup.setLocation(p.x + cell.x + cell.width / 2 - dim.width / 2,
					p.y + cell.y + cell.height / 2 - dim.height / 2);
			popup.setVisible(true);
			return panel;
		}

		void setInitialValueAsync() {
			SwingUtilities.invokeLater(() -> {
				setInitialValues();
			});
		}

		protected void setInitialValues() {
			String val = popupField.getText().replaceAll(",", "."); //$NON-NLS-1$ //$NON-NLS-2$
			if ("".equals(val)) //$NON-NLS-1$
				val = SuryonoParser.NULL;
			double value = getNumber(val);
			if (Double.isNaN(value)) {
				dragPane.setVisible(false);
//				editor.getContentPane().remove(dragPane);
			} else {
				valueMouseController.prevValue = value;
				popupField.setToolTipText(ToolsRes.getString("FunctionEditor.PopupField.Tooltip")); //$NON-NLS-1$
				revertButton.setToolTipText(ToolsRes.getString("FunctionEditor.Button.Revert.Tooltip")); //$NON-NLS-1$
				variablesPane.setToolTipText(ToolsRes.getString("FunctionEditor.VariablesPane.Tooltip")); //$NON-NLS-1$
				int row = editor.table.rowToSelect;
				String tooltip = ToolsRes.getString("FunctionEditor.DragLabel.Tooltip"); //$NON-NLS-1$
				editor.dragLabel.setToolTipText(tooltip);
				String name = (String) editor.table.getValueAt(row, 0);
				if (!name.equals("t")) { //$NON-NLS-1$
					dragPane.setVisible(true);
				} else {
					dragPane.setVisible(false);
//					editor.getContentPane().remove(dragPane);
				}
			}
		}

		// Determines when editing starts.
		@Override
		public boolean isCellEditable(EventObject e) {
			if ((e == null) || (e instanceof ActionEvent)) {
				return true;
			}
			if (e instanceof MouseEvent) {
				editor.firePropertyChange(PROPERTY_FUNCTIONEDITOR_FOCUS, null, null); // $NON-NLS-1$
				if (((MouseEvent) e).getClickCount() == 2) {
					mouseClicked = true;
					SwingUtilities.invokeLater(()-> {
						field.selectAll();
					});
					return true;
				}
			}
			return false;
		}

		// Called when editing is completed.
		@Override
		public Object getCellEditorValue() {
			popupField.setBackground(Color.WHITE);
			field.setBackground(Color.WHITE);
			// revalidate table to keep cell widths correct (workaround)
			SwingUtilities.invokeLater(() -> {
				editor.table.revalidate();
			});
			return field.getText();
		}

		// Resizes the popup editor and returns the new size
		private Dimension resizePopupEditor() {
			String s = popupField.getText();
			Font font = popupField.getFont();
			Rectangle rect = font.getStringBounds(s, OSPRuntime.frc).getBounds();
			int h = rect.height;
			int w = Math.max(minPopupWidth, rect.width + 32);
			if (editor.table.columnToSelect == 1) {
				s = variablesPane.getText();
				int n = s.indexOf("\n"); //$NON-NLS-1$
				s = s.substring(n + 1);
				font = variablesPane.getFont().deriveFont(Font.BOLD);
				rect = font.getStringBounds(s, OSPRuntime.frc).getBounds();
				w = Math.max(w, rect.width);
			}
			Dimension dim = new Dimension(w, h);
			editorPane.setPreferredSize(dim);
			editor.popupEditor.pack();
			dim.width = editor.popupEditor.getWidth();
			return dim;
		}

		// Gets the popup editor
		private JDialog getPopupEditor() {
			if (editor.popupEditor != null)
				return editor.popupEditor;
			popupField.setEditable(true);
			Font font = popupField.getFont().deriveFont(24f);
			int level = editor.functionPanel.functionTool.getFontLevel();
			font = FontSizer.getResizedFont(font, level);
			popupField.setFont(font);
			popupField.addKeyListener(new KeyAdapter() {
				@Override
				public void keyPressed(KeyEvent e) {
					//System.out.println("FE key " + variablesPane.getText() + " " + variablesPane.isVisible());
					if (e.getKeyCode() == KeyEvent.VK_ENTER) {
						getPopupValue();
					} else {
						popupField.setBackground(Color.yellow);
						// !BH editor is resizing even when SHIFT key is pressed?
						// this causes the field to lose focus and stops entry
						//resizePopupEditor();
					}
				}

				@Override
				public void keyReleased(KeyEvent e) {
					if (e.getKeyCode() == KeyEvent.VK_ENTER)
						return;
					setInitialValueAsync();
				}
			});

			// create variables pane
			variablesPane = GUIUtils.newJTextPane();
			variablesPane.setEditable(false);
			variablesPane.setFocusable(false);
			variablesPane.setBorder(popupField.getBorder());
			font = popupField.getFont().deriveFont(14f);
			font = FontSizer.getResizedFont(font, level);
			variablesPane.setFont(font);
			StyledDocument doc = variablesPane.getStyledDocument();
			Style def = StyleContext.getDefaultStyleContext().getStyle(StyleContext.DEFAULT_STYLE);
			StyleConstants.setFontFamily(def, "SansSerif"); //$NON-NLS-1$
			Style blue = doc.addStyle("blue", def); //$NON-NLS-1$
			StyleConstants.setBold(blue, false);
			StyleConstants.setForeground(blue, Color.blue);
			Style red = doc.addStyle("red", blue); //$NON-NLS-1$
			StyleConstants.setBold(red, true);
			StyleConstants.setForeground(red, Color.red);
			varBegin = varEnd = 0;
			variablesPane.addMouseListener(new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					doVarPaneMousePressed();
				}

				@Override
				public void mouseExited(MouseEvent e) {
					doVarPaneMouseExited();
				}

			});
			variablesPane.addMouseMotionListener(new MouseMotionAdapter() {
				@Override
				public void mouseMoved(MouseEvent e) {
					doVarPaneMouseMoved(e);
				}
			});

			// create drag pane
			dragPane = new JPanel(new BorderLayout());
			dragPane.setBackground(new Color(240, 255, 240)); // very light green
			editor.dragLabel = new JLabel();
			editor.dragLabel.setHorizontalAlignment(JLabel.CENTER);
			Border line = BorderFactory.createLineBorder(LIGHT_BLUE);
			Border space = BorderFactory.createEmptyBorder(2, 3, 2, 3);
			editor.dragLabel.setBorder(BorderFactory.createCompoundBorder(line, space));
			font = popupField.getFont().deriveFont(12f);
			font = FontSizer.getResizedFont(font, level);
			editor.dragLabel.setFont(font);
			editor.dragLabel.setForeground(Color.green.darker().darker());
			dragPane.add(editor.dragLabel, BorderLayout.CENTER);

			valueMouseController = new ValueMouseControl(editor);
			editor.dragLabel.addMouseListener(valueMouseController);
			editor.dragLabel.addMouseMotionListener(valueMouseController);

			// make revert button
			String imageFile = "/org/opensourcephysics/resources/tools/images/close.gif"; //$NON-NLS-1$
			Icon icon = ResourceLoader.getImageIcon(imageFile);
			revertButton = new JButton(icon);
			line = BorderFactory.createLineBorder(Color.LIGHT_GRAY);
			space = BorderFactory.createEmptyBorder(0, 2, 0, 2);
			revertButton.setBorder(BorderFactory.createCompoundBorder(line, space));
			revertButton.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					doRevertAction();
				}
			});
			// assemble components
			JFrame frame = (JFrame) GUIUtils.getFrameForComponent(editor);
			editor.popupEditor = new JDialog(frame, true);
			editor.popupEditor.setUndecorated(true);
			editor.popupEditor.getRootPane().setWindowDecorationStyle(JRootPane.NONE);
			JPanel contentPane = new JPanel(new BorderLayout());
			editor.popupEditor.setContentPane(contentPane);
			editorPane = new JPanel(new BorderLayout());
			editorPane.setBackground(Color.WHITE);
			editorPane.add(popupField, BorderLayout.CENTER);
			editorPane.add(revertButton, BorderLayout.EAST);
			contentPane.add(editorPane, BorderLayout.NORTH);
			contentPane.add(dragPane, BorderLayout.SOUTH);
			// variablesPane and dragPane are added/removed from contentPane as needed
			return editor.popupEditor;
		}

		protected void doVarPaneMouseExited() {
			StyledDocument doc = variablesPane.getStyledDocument();
			doc.setCharacterAttributes(0, variablesPane.getText().length(), doc.getStyle("blue"), false); //$NON-NLS-1$
			varBegin = varEnd = 0;
		}

		protected void doVarPaneMouseMoved(MouseEvent e) {
			varBegin = varEnd = 0;
			int[] ret = FunctionEditor.tempRange;
			if (getVariablePoints(variablesPane, e.getPoint(), ret)) {
				varBegin = ret[0];
				varEnd = ret[1];
			}
		}

		protected void doRevertAction() {
			if (prevObject != null) {
				// restore original value
				if (editor.table.columnToSelect == 1) {
					editor.table.setValueAt(prevExpression, editor.table.rowToSelect, 1);
					field.setText(prevExpression);
				} else {
					editor.table.setValueAt(prevName, editor.table.rowToSelect, 0);
					field.setText(prevName);
				}
				stopCellEditing();
				undoEditsEnabled = true;
			}
			popupField.setBackground(Color.WHITE);
			editor.popupEditor.setVisible(false);
		}

		protected void doVarPaneMousePressed() {
			if (varEnd > 0) {
				variablesPane.setCaretPosition(varBegin);
				variablesPane.moveCaretPosition(varEnd);
				popupField.replaceSelection(variablesPane.getSelectedText());
				popupField.setBackground(Color.yellow);
				setInitialValueAsync();
			}
		}

		protected void getPopupValue() {
			String text = popupField.getText().trim();
			char separator = sciFormat0000.getDecimalFormatSymbols().getDecimalSeparator();
			// warn of if statements that fail if user expects comma separator to work
			if (separator == ',' && editor.tableCellEditor.isExpression) {
				if (!editor.isValidExpression(text)) {
					if (text.contains("if(") || text.contains("if (")) {
						// warn that if statements can use only periods for separators
						JOptionPane.showMessageDialog(editor,
								ToolsRes.getString("FunctionEditor.Dialog.IfStatementError.Message1") //$NON-NLS-1$
										+ "\n" //$NON-NLS-1$
										+ ToolsRes.getString("FunctionEditor.Dialog.IfStatementError.Message2"), //$NON-NLS-1$
								ToolsRes.getString("FunctionEditor.Dialog.IfStatementError.Title"), //$NON-NLS-1$
								JOptionPane.ERROR_MESSAGE);
						return;
					}
				}
			}

			// restore previous name and expression for undoable edit
			// in case they were changed with mouse
			int row = editor.table.rowToSelect;
			editor.objects.remove(row);
			editor.objects.add(row, prevObject);
			if (editor.table.columnToSelect == 1) {
//  		setExpression(prevName, prevExpression, false);
				editor.table.setValueAt(prevExpression, row, 1);
			}
			// be sure editor field has correct text
			field.setText(text);

			undoEditsEnabled = true;
			keyPressed = true;
			editor.popupEditor.setVisible(false);
			if (editor.table.columnToSelect == 1) {
				// explicitly set value in case focus listener not triggered!
				editor.table.setValueAt(text, row, 1);
			}
			field.requestFocusInWindow(); // triggers call to stopCellEditing()
			field.selectAll();
		}

	}

	/**
	 * Scan a JTextPane entry such as 
	 * 
	 * blah blah blah:
	 * vr fr x y t
	 * 
	 * for the mouse being over one of these. 
	 * 
	 * Turn it red and return the character positions in the ret array.
	 * 
	 * @param variablesPane
	 * @param pt
	 * @param ret [pt, pt+len]
	 * @return true if variable was found
	 */
	protected static boolean getVariablePoints(JTextPane variablesPane, Point pt, int[] ret) {
		// select and highlight the variable under mouse
		String text = variablesPane.getText();
		// first separate the instructions from the variables
		int pt0 = text.indexOf(":\n") + 2; //$NON-NLS-1$
		if (pt0 < 2) {
			return false;
		}
		StyledDocument doc = variablesPane.getStyledDocument();
		doc.setCharacterAttributes(0, text.length(), doc.getStyle("blue"), false); //$NON-NLS-1$
		int ptvar = variablesPane.viewToModel(pt);
		if (ptvar < pt0 || ptvar == text.length()) {
			// mouse is over instructions
			// BH adds check for past the length as well
			return false;
		}
		while (ptvar > pt0) {
			// back up to preceding space
			String s = text.substring(pt0, ptvar);
			if (s.endsWith(" ")) //$NON-NLS-1$
				break;
			ptvar--;
		}
		// find following comma, space or end
		String s = text.substring(ptvar);
		int len = s.indexOf(","); //$NON-NLS-1$
		if (len < 0)
			len = s.indexOf(" "); //$NON-NLS-1$
		if (len < 0)
			len = s.length();
		// set variable bounds and character style
		doc.setCharacterAttributes(ptvar, len, doc.getStyle("red"), false); //$NON-NLS-1$
		ret[0] = ptvar;
		ret[1] = ptvar + len;
		return true;
	}

	private static class CellRenderer extends DefaultTableCellRenderer {
		Font font = new JTextField().getFont();
		private FunctionEditor editor;

		/**
		 * Constructor CellRenderer
		 * @param functionEditor 
		 */
		public CellRenderer(FunctionEditor functionEditor) {
			super();
			this.editor = functionEditor;
			setOpaque(true); // make background visible
			setFont(font);
			setHorizontalAlignment(SwingConstants.LEFT);
			setBorder(BorderFactory.createEmptyBorder(2, 1, 2, 2));
		}

		// Returns a label for the specified cell.
		@Override
		public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus,
				int row, int col) {
			String val = value.toString();
			if (col == 0 && (editor.functionPanel instanceof FitFunctionPanel)) {
				val = FitBuilder.localize(val);
			}
			setText(val);

			FObject obj = editor.objects.get(row);
			String tooltip = editor.getTooltip(obj);
			String tooltipText = (col == 0 && tooltip != null) ? tooltip
			: (col == 0) ? ToolsRes.getString("FunctionEditor.Table.Cell.Name.Tooltip") : //$NON-NLS-1$
					ToolsRes.getString("FunctionEditor.Table.Cell.Value.Tooltip"); //$NON-NLS-1$
			if (tooltip == null && col == 0) {
				tooltipText += " (" + ToolsRes.getString("FunctionEditor.Tooltip.HowToEdit") + ")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
			}
			setToolTipText(tooltipText);

			if ((col == 1) && editor.circularErrors.get(row)) {
				setToolTipText(ToolsRes.getString("FunctionEditor.Table.Cell.CircularErrors.Tooltip")); //$NON-NLS-1$
				setForeground(DARK_RED);
				if (isSelected) {
					setBackground(MEDIUM_RED);
				} else {
					setBackground(LIGHT_RED);
				}
			} else if ((col == 1) && editor.isInvalidExpression(obj)) { // error condition
				setToolTipText(ToolsRes.getString("FunctionEditor.Table.Cell.Invalid.Tooltip")); //$NON-NLS-1$
				setForeground(DARK_RED);
				if (isSelected) {
					setBackground(MEDIUM_RED);
				} else {
					setBackground(LIGHT_RED);
				}
			} else if (((col == 0) && !editor.isNameEditable(obj)) || ((col == 1) && !editor.isExpressionEditable(obj))) { // uneditable
																												// cell
				setForeground(Color.BLACK);
				setBackground(LIGHT_GRAY);
			} else {
				if (isSelected) { // selected editable cell
					setForeground(hasFocus ? Color.BLUE : Color.BLACK);
					setBackground(LIGHT_BLUE);
				} else { // unselected editable cell
					setForeground(Color.BLACK);
					setBackground(Color.WHITE);
				}
			}
			setFont(((col == 0) && editor.isImportant(obj)) ? font.deriveFont(Font.BOLD) : font);
			editor.enableMenuButtons();
			return this;
		}

	}

	/**
	 * A MouseAdapter to change numerical values in a CellEditor by dragging a
	 * mouse.
	 */
	private static class ValueMouseControl extends MouseAdapter {

		CellEditor cellEditor;
		double prevValue, newValue;
		Point startingPoint;
		int logDelta; // log (base 10) of step size delta
		private FunctionEditor editor;

		/**
		 * Constructor.
		 * 
		 * @param editor the CellEditor
		 */
		private ValueMouseControl(FunctionEditor functionEditor) {
			editor = functionEditor;
			cellEditor = functionEditor.tableCellEditor;
		}

		/**
		 * Determines logDelta from a String value and relative level. Relative level is
		 * a number from 0 to 1 (eg relative mouse position within a component). Strings
		 * may be in decimal (eg 0.00) or scientific (eg 0.000E0) format.
		 * 
		 * @param val       the value string
		 * @param relativeX number from 0-1 (higher relativeX ==> farther right in
		 *                  string digits)
		 * @return the log base 10 of the step size delta
		 */
		int getLogDelta(String val, double relativeX) {
			if ("".equals(val)) //$NON-NLS-1$
				return 0;
			int digits = val.length();
			int powerOfTen = 0;
			// handle decimal point
			int decimal = val.replaceAll(",", ".").indexOf("."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
			if (decimal > -1) {
				digits--;
			}
			// handle minus sign
			int minus = val.indexOf("-"); //$NON-NLS-1$
			if (minus > -1) {
				digits--;
				decimal--;
			}
			// handle sci format
			int exp = val.indexOf("E"); //$NON-NLS-1$
			if (exp > -1) {
				String exponent = val.substring(exp + 1);
				digits -= exponent.length() + 1;
				powerOfTen = Integer.parseInt(exponent);
			}
			// determine power of ten
			int selectableDigits = exp > -1 ? digits : digits + 1;
			int selectedDigit = (int) Math.floor(relativeX * selectableDigits);
			int integerDigits = decimal > -1 ? decimal : digits;
			powerOfTen += integerDigits - selectedDigit - 1;
			return powerOfTen;
		}

		/**
		 * Determines the text selection start index for a String. Strings may be in
		 * decimal (eg 0.00) or scientific (eg 0.000E0) format.
		 * 
		 * @param val the value string
		 * @return the text selection start index
		 */
		int getSelectionIndex(String val) {
			int powerOfTen = logDelta;
			int digits = val.length();
			int offset = 0;
			// handle decimal point
			int decimal = val.replaceAll(",", ".").indexOf("."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
			if (decimal > -1) {
				digits--;
			}
			// handle minus sign
			int minus = val.indexOf("-"); //$NON-NLS-1$
			if (minus > -1) {
				digits--;
				offset = 1;
				decimal--;
			}
			// handle sci format
			int exp = val.indexOf("E"); //$NON-NLS-1$
			if (exp > -1) {
				String exponent = val.substring(exp + 1);
				digits -= exponent.length() + 1;
				powerOfTen -= Integer.parseInt(exponent);
			}
			int integerDigits = decimal > -1 ? decimal : digits;
			int selectedDigit = integerDigits - powerOfTen - 1;
			offset += decimal > -1 && selectedDigit >= decimal ? 1 : 0;
			int selectionIndex = selectedDigit + offset;
			return selectionIndex;
		}

		@Override
		public void mousePressed(MouseEvent e) {
			int row = editor.table.rowToSelect;
			String name = (String) editor.table.getValueAt(row, 0);
			// return if this control is not suitable for a variable (eg time)
			if (name.equals("t")) { //$NON-NLS-1$
				startingPoint = null;
				return;
			}
			startingPoint = e.getPoint();
			newValue = prevValue;
			double level = 1.0 * startingPoint.x / cellEditor.dragPane.getWidth();
			logDelta = getLogDelta(cellEditor.popupField.getText(), level);
		}

		@Override
		public void mouseReleased(MouseEvent e) {
			if (startingPoint == null)
				return;
			prevValue = newValue;
			startingPoint = null;
			// deselect text
			String val = cellEditor.popupField.getText();
			cellEditor.popupField.select(val.length(), val.length());
		}

		@Override
		public void mouseDragged(MouseEvent e) {
			if (startingPoint == null || Double.isNaN(prevValue))
				return;
			// use shift key accelerator
			int pixelsPerStep = e.isShiftDown() ? 1 : 10;
			int d = (e.getPoint().x - startingPoint.x) / pixelsPerStep;
			// change value in steps of delta
			double delta = Math.pow(10, logDelta);
			newValue = prevValue + d * delta;
			String s = format(newValue, 0);
			int row = editor.table.rowToSelect;
			editor.table.setValueAt(s, row, 1);
			cellEditor.popupField.setText(s);
			cellEditor.popupField.setBackground(Color.yellow);
			cellEditor.popupField.requestFocusInWindow();
			String val = cellEditor.popupField.getText();
			int index = getSelectionIndex(val);
			cellEditor.popupField.select(index, index + 1);
		}

		@Override
		public void mouseMoved(MouseEvent e) {
			double level = 1.0 * e.getPoint().x / cellEditor.dragPane.getWidth();
			String val = cellEditor.popupField.getText();
			logDelta = getLogDelta(val, level);
			int index = getSelectionIndex(val);
			cellEditor.popupField.select(index, index + 1);
		}

		@Override
		public void mouseEntered(MouseEvent e) {
			cellEditor.dragPane.setCursor(Cursor.getPredefinedCursor(Cursor.W_RESIZE_CURSOR));
		}

		@Override
		public void mouseExited(MouseEvent e) {
			cellEditor.dragPane.setCursor(Cursor.getDefaultCursor());
		}
	}

	/**
	 * A static class to undo/redo edits.
	 */
	public static class DefaultEdit extends AbstractUndoableEdit {
		Object redoObj, undoObj;
		int redoRow, redoCol, undoRow, undoCol, editType;
		String name;
		boolean isNew = true;
		private FunctionEditor editor;

		/**
		 * A static class to undo/redo edits.
		 *
		 * @param type    may be ADD_EDIT, REMOVE_EDIT, NAME_EDIT, or EXPRESSION_EDIT
		 * @param newVal  the new object, name or expression
		 * @param newRow  the row selected
		 * @param newCol  the col selected
		 * @param prevVal the previous object, name or expression
		 * @param prevRow the previous row selected
		 * @param prevCol the previous col selected
		 * @param name    the name of the edited object
		 */
		public DefaultEdit(FunctionEditor functionEditor, int type, Object newVal, int newRow, int newCol, Object prevVal, int prevRow, int prevCol,
				String name) {
			this.editor = functionEditor;
			editType = type;
			redoObj = newVal;
			undoObj = prevVal;
			redoRow = newRow;
			redoCol = newCol;
			undoRow = prevRow;
			undoCol = prevCol;
			this.name = name;
//			OSPLog.finer(editTypes[type] + ": \"" + name + "\"" //$NON-NLS-1$ //$NON-NLS-2$
//					+ "\nold value: " + prevVal //$NON-NLS-1$
//					+ "\nnew value: " + newVal); //$NON-NLS-1$
		}

		// undoes the change
		@Override
		public void undo() throws CannotUndoException {
			isNew = false;
			super.undo();
			undoEditsEnabled = false;
			switch (editType) {
			case ADD_EDIT: {
				editor.removeObject((FObject) undoObj, false);
				break;
			}
			case REMOVE_EDIT: {
				editor.addObject((FObject) undoObj, undoRow, false, true);
				break;
			}
			case NAME_EDIT: {
				FObject obj = editor.objects.get(undoRow);
				String expression = editor.getExpression(obj);
				name = undoObj.toString();
				String prevName = redoObj.toString();
				obj = editor.createObject(name, expression, obj);
				editor.objects.remove(undoRow);
				editor.objects.add(undoRow, obj);
				editor.evaluateAll();
				editor.firePropertyChange("edit", name, prevName); //$NON-NLS-1$
				break;
			}
			case EXPRESSION_EDIT: {
				FObject obj = editor.objects.get(undoRow);
				Object[] undoArray = (Object[]) undoObj; // array is {expression, buttons}
				obj = editor.createObject(name, undoArray[0].toString(), obj);
				editor.objects.remove(undoRow);
				editor.objects.add(undoRow, obj);
				editor.evaluateAll();
				editor.firePropertyChange("edit", name, this); //$NON-NLS-1$
			}
			}
			// select cell and request keyboard focus
			editor.table.rowToSelect = undoRow;
			editor.table.columnToSelect = undoCol;
			editor.table.selectOnFocus = true;
			editor.table.requestFocusInWindow();
			editor.refreshGUI();
			undoEditsEnabled = true;
		}

		// redoes the change
		@Override
		public void redo() throws CannotUndoException {
			isNew = false;
			super.redo();
			undoEditsEnabled = false;
			switch (editType) {
			case ADD_EDIT: {
				editor.addObject((FObject) redoObj, redoRow, false, true);
				break;
			}
			case REMOVE_EDIT: {
				editor.removeObject((FObject) redoObj, false);
				break;
			}
			case NAME_EDIT: {
				FObject obj = editor.objects.get(redoRow);
				String expression = editor.getExpression(obj);
				name = redoObj.toString();
				String prevName = undoObj.toString();
				obj = editor.createObject(name, expression, obj);
				editor.objects.remove(redoRow);
				editor.objects.add(redoRow, obj);
				editor.evaluateAll();
				editor.firePropertyChange("edit", name, prevName); //$NON-NLS-1$
				break;
			}
			case EXPRESSION_EDIT: {
				FObject obj = editor.objects.get(redoRow);
				Object[] redoArray = (Object[]) redoObj; // array is {expression, buttons}
				ArrayList<?> buttons = (ArrayList<?>) redoArray[1];
				for (Object next : buttons) {
					AbstractButton b = (AbstractButton) next;
					if (!b.isSelected()) {
						b.doClick(0);
					}
				}
				obj = editor.createObject(name, redoArray[0].toString(), obj);
				editor.objects.remove(redoRow);
				editor.objects.add(redoRow, obj);
				editor.evaluateAll();
				editor.firePropertyChange("edit", name, this); //$NON-NLS-1$
			}
			}
			// select cell and request keyboard focus
			editor.table.rowToSelect = redoRow;
			editor.table.columnToSelect = redoCol;
			editor.table.selectOnFocus = true;
			editor.table.requestFocusInWindow();
			editor.refreshGUI();
			undoEditsEnabled = true;
		}

		// returns the presentation name
		@Override
		public String getPresentationName() {
			if (editType == REMOVE_EDIT) {
				return "Deletion"; //$NON-NLS-1$
			}
			return "Edit"; //$NON-NLS-1$
		}
		
		/**
		 * Return true if this is a new undoable edit.
		 *
		 * @return true if new
		 */
		public boolean isNew() {
			return isNew;
		}

		/**
		 * Gets the edit type 
		 *
		 * @return ADD_EDIT, REMOVE_EDIT, NAME_EDIT or EXPRESSION_EDIT
		 */
		public int getEditType() {
			return editType;
		}

	}

	/**
	 * Formats a number.
	 *
	 * @param value     the number
	 * @param zeroLevel the level below which the value is considered zero
	 * @return the formatted string
	 */
	public static String format(double value, double zeroLevel) {
		if (Math.abs(value) < zeroLevel) {
			value = 0;
		}
		int rounded = (int) Math.round(value);
		if (Math.abs(value - rounded) < zeroLevel) {
			value = rounded;
		}
		double absVal = Math.abs(value);
		boolean scientific = ((absVal < 0.01) && (value != 0)) || (absVal >= 1000);
		String s = scientific ? sciFormat0000.format(value) : decimalFormat.format(value);
		// eliminate trailing "0000x" and "9999x"
		int n = s.indexOf("E"); // exponential symbol //$NON-NLS-1$
		String tail = (n > -1) ? s.substring(n) : ""; //$NON-NLS-1$
		s = (n > -1) ? s.substring(0, n) : s;
		n = s.indexOf("0000"); //$NON-NLS-1$
		if (n > 1) {
			s = s.substring(0, n + 1); // leave one trailing zero
		}
		n = s.indexOf("9999"); //$NON-NLS-1$
		if (n > 1) {
			s = s.substring(0, n);
			DecimalFormatSymbols symbols = sciFormat0000.getDecimalFormatSymbols();
			char separator = symbols.getDecimalSeparator();
			int m = s.indexOf(separator);
			if (m == s.length() - 1) {
				int i = Integer.parseInt(s.substring(0, m)) + 1;
				s = Integer.toString(i) + separator + "0"; //$NON-NLS-1$
			} else {
				int i = Integer.parseInt(s.substring(n - 1)) + 1;
				s = s.substring(0, n - 1) + i;
			}
		}
		return s + tail;
	}

	/**
	 * Rounds a number.
	 *
	 * @param value   the number
	 * @param sigfigs the number of significant figures in the rounded value
	 * @return the rounded value
	 */
	public static double round(double value, int sigfigs) {
		if (value == 0)
			return value;
		int multiplier = value < 0 ? -1 : +1;
		value = Math.abs(value);
		// increase or decrease value by factors of 10 to get sigfigs
		double limit = Math.pow(10, sigfigs - 1);
		int power = 0;
		while (value < limit) {
			value *= 10;
			power++;
		}
		while (value > 10 * limit) {
			value /= 10;
			power--;
		}
		value = Math.round(value);
		return multiplier * value / Math.pow(10, power);
	}

	public void tabToNext() {
		newButton.requestFocusInWindow();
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
 * Copyright (c) 2027 The Open Source Physics project
 * http://www.opensourcephysics.org
 */
