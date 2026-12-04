/*
 * Open Source Physics software is free software as described near the bottom of this code file.
 *
 * For additional information and documentation on Open Source Physics please see:
 * <http://www.opensourcephysics.org/>
 */

package org.opensourcephysics.tools;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.FileFilter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Stack;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.zip.ZipEntry;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.TransferHandler;
import javax.swing.WindowConstants;
import javax.swing.border.Border;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.opensourcephysics.controls.ListChooser;
import org.opensourcephysics.controls.OSPLog;
import org.opensourcephysics.controls.XML;
import org.opensourcephysics.controls.XMLControl;
import org.opensourcephysics.controls.XMLControlElement;
import org.opensourcephysics.desktop.OSPDesktop;
import org.opensourcephysics.display.GUIUtils;
import org.opensourcephysics.display.OSPButton;
import org.opensourcephysics.display.OSPRuntime;
import org.opensourcephysics.display.ResizableIcon;
import org.opensourcephysics.display.TextFrame;
import org.opensourcephysics.media.core.VideoIO;
import org.opensourcephysics.tools.Library.ListMap;
import org.opensourcephysics.tools.LibraryResource.Metadata;

import javajs.async.AsyncDialog;
import javajs.async.AsyncFileChooser;

/**
 * A GUI for browsing OSP digital library collections.
 *
 * @author Douglas Brown
 */
@SuppressWarnings("serial")
public class LibraryBrowser extends JPanel {

	// static constants

	/**
	 * Ever want this false? Maybe for testing? See below launchTrackerJar()
	 */
	private static final boolean useOnlineOnly = true;

	public static final String TRACKER_LIBRARY = "https://opensourcephysics.github.io/resources/CAB/tracker_library.xml"; //$NON-NLS-1$
	public static final String SHARED_LIBRARY = "https://opensourcephysics.github.io/resources/CAB/shared_library.xml"; //$NON-NLS-1$
	public static final String HINT_LOAD_RESOURCE = "LOAD";
	public static final String HINT_DOWNLOAD_RESOURCE = "DOWNLOAD";
	public static final String PROPERTY_LIBRARY_TARGET = "target";

	protected static final String PROPERTY_LIBRARY_EDITED = "collection_edit";

	public static final String PROPERTY_RECORD_DOWNLOAD_NAME = "download_filename";

	private static final String MY_LIBRARY_NAME = "my_library.xml"; //$NON-NLS-1$
	private static final String MY_COLLECTION_NAME = "my_collection.xml"; //$NON-NLS-1$
	private static final String RECENT_COLLECTION_NAME = "recent_collection.xml"; //$NON-NLS-1$
	private static final String LIBRARY_HELP_NAME = "library_browser_help.html"; //$NON-NLS-1$
	private static final String LIBRARY_HELP_ONLINE = "https://opensourcephysics.github.io/tracker-website/help/library_browser.html"; //$NON-NLS-1$
	private static final String WINDOWS_OSP_DIRECTORY = "/My Documents/OSP/"; //$NON-NLS-1$
	private static final String OSP_DIRECTORY = "/Documents/OSP/"; //$NON-NLS-1$
//	private static final String WEB_SEARCH_BASE_PATH = "https://physlets.org/tracker/library/Search/";
	private static final String WEB_SEARCH_BASE_PATH = "https://opensourcephysics.github.io/resources/Search/";
	private static final String WEB_EJS = "https://www.um.es/fem/wikis/runwebejs/?url=";
	private static final String TRACKER_ONLINE = "https://opensourcephysics.github.io/tracker-online/?j2sargs=";
	private static final String DATATOOL_ONLINE = "https://opensourcephysics.github.io/tracker-online/DataTool.html?j2sargs=";

	private static final int maxRecentCollectionSize = 18;

	private static final int width = 900, hight = 560;

	private static final TrackerDLFilter TRACKER_FILTER = new TrackerDLFilter();

	/**
	 * the only static variable field
	 */
	private static LibraryBrowser browser;

	private static String ospPath;

	protected final Library library = new Library();
	protected final LibraryHistory history = new LibraryHistory();

	private final LibraryWorkerManager workerManager = new LibraryWorkerManager();
	private static Map<String, LibraryResource> searchResourceMap; // path to resource
	private TreeMap<String, String> searchPathMap; // name to path
	private static boolean isSearchMapLoaded = false;

	/**
	 * A JFrame was supplied or made here
	 */
	private JFrame frame;
	/**
	 * A external JDialog was supplied
	 */
	private JDialog externalDialog;

	/**
	 * either frame or externalDialog; never null
	 */
	private Window window;

	private LibraryManager libraryManager;

	private FilesAndFoldersFilter filesAndFoldersFilter = new FilesAndFoldersFilter();

	private JMenuBar menubar;

	private Action commandAction, searchAction, openRecentAction, downloadAction;
	private PropertyChangeListener treePanelListener;
	private ActionListener loadCollectionAction;

	private Timer searchTimer;
	private JTextField commandField, searchField;
	private JButton openButton, refreshButton;
	private Border buttonBorder;
	private TextFrame helpFrame;
	private JEditorPane htmlAboutPane;
	private ListChooser searchTargetChooser;
	private LibraryTreePanel searchResultsTreePanel;
	private JTabbedPane tabbedPane;
	private JScrollPane htmlScroller;
	private JToolBar toolbar;
	private JMenu fileMenu, recentMenu, collectionsMenu, manageMenu, helpMenu;
	private JMenuItem newItem, openItem, saveItem, saveAsItem, closeItem, closeAllItem, exitItem, collectionsItem,
			searchItem, cacheItem, aboutItem, logItem, helpItem;
	private ResizableIcon expandIcon, contractIcon, heavyExpandIcon, heavyContractIcon;
	private ResizableIcon refreshIcon, downloadIcon, downloadDisabledIcon;
	private ResizableIcon searchTargetIcon;

	private JButton messageButton;
	private JLabel commandLabel, searchLabel;
	private JButton editButton, downloadButton, searchTargetButton;

	private ArrayList<String> searchTargetPaths;
	private ArrayList<String> searchTargetNames;

	private int myFontLevel;

	private boolean exitOnClose;
	private boolean viewportListenerInstalled;
	private boolean fireHelpEvent;
	private boolean isResourcePathXML;
	private boolean keyPressed;
	private boolean textChanged;
	private boolean webConnected = OSPRuntime.isJS;
	private boolean checkedWebConnection = OSPRuntime.isJS;

	private final Object lock = new Object();

	/**
	 * Common entrance point.
	 * 
	 * Get the shared singleton browser, creating one if necessary.
	 * 
	 * This is the way all current calls are made to get the LibraryBrowser
	 * singleton instance
	 * 
	 * @return the shared LibraryBrowser
	 */
	public static LibraryBrowser getBrowser() {
		return (browser == null ? browser = getBrowser(null) : browser);
	}

	public static LibraryHistory getHistory() {
		return (browser == null ? null : browser.history);
	}

	/**
	 * Alternative entrance point that can set or change the shared singleton
	 * browser in the provided JDialog or JFrame, or, if none is given, in a shared
	 * JFrame.
	 * 
	 * Currently only used privately, with null
	 * 
	 * If the window is not a JFrame, JDialog, or null, a RuntimeException is
	 * thrown.
	 * 
	 * If window is not null, then it will be used, and it will be set up with
	 * listeners before leaving this method.
	 * 
	 * This method is not called directly in Tracker; see getBrowser().
	 * 
	 * @param window a JDialog or a JFrame or, if null, a new JFrame is created;
	 *               this parameter is generally null
	 * @return the shared LibraryBrowser
	 */
	public static LibraryBrowser getBrowser(Window window) {
		if (browser == null) {
			// e.g. AppData/Local/OSP/my_library.xml
			String libraryPath = getMyLibraryXMLPath();
			browser = new LibraryBrowser(libraryPath, window);
			LibraryTreePanel treePanel = browser.getSelectedTreePanel();
			if (treePanel != null) {
				treePanel.setSelectedNode(treePanel.rootNode);
				treePanel.showInfo(treePanel.rootNode, "LibraryBrowser.getBrowser");
			}
			OSPLog.getOSPLog(); // instantiate log in case of exceptions, etc
		}
		browser.setTitle(ToolsRes.getString("LibraryBrowser.Title")); //$NON-NLS-1$
		browser.setupWindow(window);
		return browser;
	}

	/**
	 * Java only
	 * 
	 * get the libraryPath, and if the my_library.xml file does not exist, create
	 * it. In addition, if my_collection.xml does not exist, then create it as well,
	 * and add it to my_library.xml.
	 * 
	 * 
	 * @return the path to the my_library.xml
	 */
	private static String getMyLibraryXMLPath() {
		String libraryPath = null;
		/** @j2sIgnore */
		{
			String ospPath = getOSPPath();
			libraryPath = ospPath + MY_LIBRARY_NAME;
			File libraryFile = new File(libraryPath);
			// create new library if none exists
			boolean libraryExists = libraryFile.exists();
			if (!libraryExists) {
				String collectionPath = ospPath + MY_COLLECTION_NAME;
				File collectionFile = new File(collectionPath);
				// create new collection if none exists
				if (!collectionFile.exists()) {
					String name = ToolsRes.getString("LibraryCollection.Name.Local"); //$NON-NLS-1$
					LibraryCollection collection = new LibraryCollection(name);
					String base = XML.getDirectoryPath(collectionPath);
					collection.setBasePath(XML.forwardSlash(base));
					// save new collection
					XMLControl control = new XMLControlElement(collection);
					control.write(collectionPath);
				}
				Library library = new Library();
				String name = ToolsRes.getString("LibraryCollection.Name.Local"); //$NON-NLS-1$
				library.addCollection(collectionPath, name);
				// history will not be enabled here
				library.save(libraryPath);
			}
		}
		return libraryPath;
	}

	public static boolean isPopulatedCollection(LibraryTreeNode node) {
		return (node.record instanceof LibraryCollection && node.children().hasMoreElements());
	}

	public void setAlwaysOnTop(boolean alwaysOnTop) {
		if (frame != null)
			frame.setAlwaysOnTop(alwaysOnTop);
	}

	/**
	 * Sets the font level.
	 *
	 * @param level the desired font level
	 */
	public void setFontLevel(int level) {
		if (myFontLevel == level)
			return;
		myFontLevel = FontSizer.setFonts(frame);

		// resize LibraryResource stylesheet font sizes
		LibraryResource.bodyFont = FontSizer.getResizedFont(LibraryResource.bodyFont, myFontLevel);
		LibraryResource.h1Font = FontSizer.getResizedFont(LibraryResource.h1Font, myFontLevel);
		LibraryResource.h2Font = FontSizer.getResizedFont(LibraryResource.h2Font, myFontLevel);
		LibraryResource.h3Font = FontSizer.getResizedFont(LibraryResource.h3Font, myFontLevel);
		// clear LibraryTreePanel htmlPane maps to force new HTML code with new
		// stylesheets
		LibraryTreePanel.clearMaps();

		Font font = tabbedPane.getFont();
		tabbedPane.setFont(FontSizer.getResizedFont(font, level));
		for (int i = 0; i < tabbedPane.getTabCount(); i++) {
			LibraryTreePanel treePanel = getTreePanel(i);
			treePanel.setFontLevel(level);
			// special handling for ComPADRE tab
			Object c = tabbedPane.getTabComponentAt(i);
			if (c != null && c instanceof TabTitle) {
				((TabTitle) c).refreshFontSize();
			}
		}
		if (libraryManager != null) {
			libraryManager.setFontLevel(level);
		}
		OSPLog.setFonts(level);
//		HTMLDocument document = (HTMLDocument) htmlAboutPane.getDocument();
//		document.getStyleSheet().addRule(LibraryResource.getHTMLStyles());
	}

	/**
	 * Imports a library with a specified path.
	 * 
	 * (no references to this method?)
	 * 
	 * @param path the path to the Library xml file
	 */
	public void importLibrary(String path) {
		SwingUtilities.invokeLater(() -> {
			library.importLibrary(path);
			refreshCollectionsMenu();
		});
	}

	/**
	 * Adds an OSP-sponsored library with a specified path.
	 * 
	 * @param path the path to the Library xml file
	 */
	public void addOSPLibrary(String path) {
		Runnable runner = new Runnable() {
			@Override
			public void run() {
				library.addOSPLibrary(path);
//				refreshCollectionsMenu();
			}
		};
//		new Thread(runner).start();
		runner.run();
	}

	/**
	 * Adds a ComPADRE collection with a specified path.
	 * 
	 * @param path the ComPADRE query
	 */
	public void addComPADRECollection(String path) {
		library.addComPADRECollection(path, LibraryComPADRE.getCollectionName(path));
	}

	/**
	 * Refreshes the Collections menu.
	 */
	synchronized public void refreshCollectionsMenu() {
		JMenu menu = collectionsMenu;
		menu.removeAll();
		ListMap libMap;
		/** @j2sIgnore */
		{
			JMenu myLibraryMenu = new JMenu(ToolsRes.getString("Library.Name.Local")); //$NON-NLS-1$
			menu.add(myLibraryMenu);
			libMap = library.getPathToNameMap();
			if (!libMap.isEmpty()) {
				for (String path : libMap) {
					String name = libMap.getMappedName(path);
					JMenuItem item = new JMenuItem(name);
					myLibraryMenu.add(item);
					item.addActionListener(loadCollectionAction);
					item.setToolTipText(path);
					item.setActionCommand(path);
				}
			}
		}
		libMap = library.getComPADREPathToNameMap();
		if (!libMap.isEmpty()) {
			JMenu submenu = new JMenu(ToolsRes.getString("Library.Name.ComPADRE")); //$NON-NLS-1$
			menu.add(submenu);
			HashMap<String, String> map = library.getAllPathsToNameMap();
			for (String path : libMap) {
				String name = libMap.getMappedName(path);
				JMenuItem item = new JMenuItem(name);
				submenu.add(item);
				item.addActionListener(loadCollectionAction);
				item.setToolTipText(path);
				item.setActionCommand(path);
				map.put(path, name);
			}
		}
		libMap = library.getOSPPathToLibraryMap();
		if (!libMap.isEmpty()) {
			ListMap map = libMap;
			for (String path : libMap) {
				Library lib = map.getLibrary(path);
				JMenu submenu = new JMenu(lib.getName());
				menu.add(submenu);
				populateSubMenu(submenu, lib);
			}
		}
		libMap = library.getImportedPathToLibraryMap();
		if (!libMap.isEmpty()) {
			menu.addSeparator();
			ListMap map = library.getImportedPathToLibraryMap();
			for (String path : libMap) {
				Library lib = map.getLibrary(path);
				JMenu submenu = new JMenu(lib.getName());
				menu.add(submenu);
				ListMap plist = lib.getPathToNameMap();
				for (String next : plist) {
					String name = plist.getMappedName(next);
					JMenuItem item = new JMenuItem(name);
					submenu.add(item);
					item.addActionListener(loadCollectionAction);
					item.setToolTipText(next);
					item.setActionCommand(next);
					library.getAllPathsToNameMap().put(next, name);
				}
			}
		}
		FontSizer.setMenuFonts(collectionsMenu);
		setButtonEnabled(searchTargetButton, true);
	}

	private void setButtonEnabled(JButton btn, boolean b) {
		btn.setEnabled(b);
	}

	/**
	 * Populates a submenu.
	 * 
	 * @param menu the menu to populate
	 * @param lib  the library with collections for the submenu
	 */
	private void populateSubMenu(JMenu menu, Library lib) {
		ListMap list = lib.getPathToNameMap();
		HashMap<String, String> all = library.getAllPathsToNameMap();

		for (String next : list) {
			String name = list.getMappedName(next);
			JMenuItem item = new JMenuItem(name);
			menu.add(item);
			item.addActionListener(loadCollectionAction);
			item.setToolTipText(next);
			item.setActionCommand(next);
			all.put(next, name);
		}
		list = lib.getSubPathToLibraryMap();
		if (!list.isEmpty()) {
			for (String path : list) {
				if (library.getOSPPathToLibraryMap().contains(path))
					continue;
				Library sublib = list.getLibrary(path);
				JMenu submenu = new JMenu(sublib.getName());
				menu.add(submenu);
				populateSubMenu(submenu, sublib);
			}
		}

	}

	/**
	 * Sets the title of this DL browser.
	 * 
	 * @param title the title
	 */
	public void setTitle(String title) {
		if (frame != null) {
			frame.setTitle(title);
		} else if (externalDialog != null) {
			externalDialog.setTitle(title);
		}
	}

	/**
	 * Gets the fileFilter used to determine which files are DL resources.
	 * 
	 * @return the file filter
	 */
	public FileFilter getDLFileFilter() {
		return TRACKER_FILTER;
	}

//	/**
//	 * Sets the fileFilter used to determine which files are DL resources.
//	 * 
//	 * @param filter the file filter (may be null)
//	 */
//	public void setDLFileFilter(FileFilter filter) {
//		dlFileFilter = filter;
//	}

	/**
	 * Sets the visibility of this browser
	 * 
	 * @param vis true to show, false to hide
	 */
	@Override
	public void setVisible(boolean vis) {
		setFontLevel(FontSizer.getLevel());
		super.setVisible(vis);
		Window c = (Window) getTopLevelAncestor();
		if (c != null) {
			c.setVisible(vis);
			if (vis) {
				if (OSPRuntime.isJS) {
					fitToViewport();
					if (!viewportListenerInstalled) {
						GUIUtils.addWindowOrientationChangeListener(this::fitToViewport);
						viewportListenerInstalled = true;
					}
				}
				SwingUtilities.invokeLater(() -> {
					c.toFront();
				});
			}
		}
	}

	private void fitToViewport() {
		Window browserWindow = (Window) getTopLevelAncestor();
		if (browserWindow == null || !browserWindow.isVisible())
			return;

		Dimension viewport = OSPRuntime.getHTMLPageSize();
		int width = Math.min(900, (int) (viewport.width * 0.9));
		int height = Math.min(560, (int) (viewport.height * 0.9));
		if (width > 0 && height > 0) {
			browserWindow.setBounds((viewport.width - width) / 2, (viewport.height - height) / 2, width, height);
			browserWindow.validate();
		}
	}

	/**
	 * Exits this browser.
	 * 
	 * @return true if exited, false if cancelled by user
	 */
	public boolean exit() {
		// request focus?
		LibraryTreePanel selected = getSelectedTreePanel();
		if (selected != null)
			selected.refreshEntryFields();
		String recentCollectionPath = (OSPRuntime.isJS ? null : getOSPPath() + RECENT_COLLECTION_NAME);
		for (int i = 0; i < tabbedPane.getTabCount(); i++) {
			LibraryTreePanel treePanel = getTreePanel(i);
			if (!treePanel.saveChanges(getTabTitle(i)))
				return false; // true unless the user cancels
			if (recentCollectionPath != null && recentCollectionPath.equals(treePanel.rootResource.collectionPath)) {
				treePanel.save();
			}
		}
		// determine which open tabs to save
		ArrayList<String> tabsToSave = new ArrayList<String>();
		int n = tabbedPane.getTabCount();
		for (int i = 0; i < n; i++) {
			String path = getTreePanel(i).pathToRoot;
			if (path.equals("")) //$NON-NLS-1$
				continue;
			tabsToSave.add(path);
		}
		// save library if previously loaded
		if (history.localLibraryLoaded && history.libraryPath != null) {
			history.setOpenTabPaths(tabsToSave.isEmpty() ? null : tabsToSave.toArray(new String[tabsToSave.size()]));
			history.setEnabled(true);
			library.save(history.libraryPath);
			history.setEnabled(false);
		}

		if (exitOnClose) {
			System.exit(0);
		} else {
			refreshGUI();
			setVisible(false);
		}
		return true;
	}

	public void cancelLoading() {
		VideoIO.setCanceled(true);
		setMessage("Loading canceled", Color.YELLOW);
		OSPRuntime.trigger(1000, (e) -> {
			doneLoading();
		});
	}

	public void doneLoading() {
		setComandButtonEnabled(true);
		LibraryTreePanel treePanel = getSelectedTreePanel();
		LibraryTreeNode node = (treePanel == null ? null : treePanel.getSelectedNode());
		setMessage(node == null ? "" : node.getToolTip(), null);
	}

//____________________ private and protected methods ____________________________

	/**
	 * Private constructor to prevent instantiation except for singleton.
	 * 
	 * @param libraryPath the path to a Library xml file
	 * @param dialog
	 */
	private LibraryBrowser(String libraryPath, Window parent) {
		super(new BorderLayout());
		history.libraryPath = libraryPath;
		setFields();
		setWindow(parent, true);
		createGUI();
		editButton.requestFocusInWindow();
		refreshGUI(true);
		ToolsRes.addPropertyChangeListener(ToolsRes.OSP_PROPERTY_LOCALE, new PropertyChangeListener() { // $NON-NLS-1$
			@Override
			public void propertyChange(PropertyChangeEvent e) {
				refreshLocale();
			}
		});
		setTransferHandler(new FileDropHandler());
		// for the top menu:
		GUIUtils.FullFrameDragHandler.addComponent(menubar, window);
		// these two are not necessary attached yet:
		GUIUtils.FullFrameDragHandler.addComponent(htmlScroller, window);
		GUIUtils.FullFrameDragHandler.addComponent(tabbedPane, window);
	}

	protected void refreshLocale() {
		refreshGUI(true);
		refreshCollectionsMenu();
		refreshLibraryManagerGUI(false);
		LibraryTreePanel.clearMaps();
		LibraryTreePanel treePanel = getSelectedTreePanel();
		if (treePanel != null)
			treePanel.showInfo(treePanel.getSelectedNode(), "LibraryBrowser locale change");
	}

	private void setFields() {
		setButtonBorder();
		menubar = new JMenuBar();
		String imageFile = "/org/opensourcephysics/resources/tools/images/expand.png"; //$NON-NLS-1$
		expandIcon = ResourceLoader.getResizableIcon(imageFile);
		imageFile = "/org/opensourcephysics/resources/tools/images/contract.png"; //$NON-NLS-1$
		contractIcon = ResourceLoader.getResizableIcon(imageFile);
		imageFile = "/org/opensourcephysics/resources/tools/images/expand_bold.png"; //$NON-NLS-1$
		heavyExpandIcon = ResourceLoader.getResizableIcon(imageFile);
		imageFile = "/org/opensourcephysics/resources/tools/images/contract_bold.png"; //$NON-NLS-1$
		heavyContractIcon = ResourceLoader.getResizableIcon(imageFile);
		imageFile = "/org/opensourcephysics/resources/tools/images/refresh.gif"; //$NON-NLS-1$
		refreshIcon = ResourceLoader.getResizableIcon(imageFile);
		imageFile = "/org/opensourcephysics/resources/tools/images/download.gif"; //$NON-NLS-1$
		downloadIcon = ResourceLoader.getResizableIcon(imageFile);
		imageFile = "/org/opensourcephysics/resources/tools/images/downloaddisabled.gif"; //$NON-NLS-1$
		downloadDisabledIcon = ResourceLoader.getResizableIcon(imageFile);
		imageFile = "/org/opensourcephysics/resources/tools/images/searchtarget.gif"; //$NON-NLS-1$
		searchTargetIcon = ResourceLoader.getResizableIcon(imageFile);
	}

	private void setButtonBorder() {
		buttonBorder = BorderFactory.createEtchedBorder();
		Border space = BorderFactory.createEmptyBorder(1, 2, 2, 2);
		buttonBorder = BorderFactory.createCompoundBorder(buttonBorder, space);
		space = BorderFactory.createEmptyBorder(0, 1, 0, 1);
		buttonBorder = BorderFactory.createCompoundBorder(space, buttonBorder);
	}

	protected Border getButtonBorder() {
		return buttonBorder;
	}

	/**
	 * This method is run twice. Once in the LibraryBrowser constructor, and once in
	 * setupWindow(Window). Both of these methods are called from
	 * LibraryBrowser.getBrowserLibrary().
	 * 
	 * If null is being passed as parent, this method only functions during the
	 * constructor, leaving whatever parent is aready set, and returns TRUE.
	 * 
	 * @param parent        a JFrame, JDialog, or null
	 * @param isConstructor when this is false, this is a later call to
	 * @return true if a new frame was created here
	 */
	private boolean setWindow(Window parent, boolean isConstructor) {
		boolean newFrame = (parent == null);
		if (newFrame) {
			if (isConstructor) {
				// just do this once
				window = frame = new JFrame();
				frame.setName("LibraryBrowser");
			}
		} else if (parent instanceof JFrame) {
			window = frame = (JFrame) parent;
			externalDialog = null;
		} else if (parent instanceof JDialog) {
			frame = null;
			window = externalDialog = (JDialog) parent;
		} else {
			throw new RuntimeException("LibraryBrowser window must be JFrame or JDialog or null");
		}
		return newFrame;
	}

	/**
	 * Called at the end of LibaryBrowser.getBrowser(JDialog)
	 * 
	 * @param parent currently always null
	 */
	private void setupWindow(Window parent) {
		boolean newFrame = (parent == null);
		setWindow(parent, false);
		if (externalDialog != null) {
			externalDialog.setContentPane(browser);
			externalDialog.setJMenuBar(menubar);
			externalDialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
			externalDialog.pack();
		} else {
			frame.setContentPane(browser);
			frame.setJMenuBar(menubar);
			frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
			try {
				frame.setIconImage(ResourceLoader.getImageIcon(OSPRuntime.OSP_ICON_FILE).getImage());
			} catch (Exception ex) {
			}
			frame.pack();
		}
		window.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				exit();
			}
		});
		if (newFrame && !OSPRuntime.isJS) {
			// center on screen
			Dimension dim = Toolkit.getDefaultToolkit().getScreenSize();
			int x = (dim.width - frame.getBounds().width) / 2;
			int y = (dim.height - frame.getBounds().height) / 2;
			frame.setLocation(x, y);
		}
	}

	protected Library getLibrary() {
		return library;
	}

	/**
	 * Gets the library manager for this browser.
	 * 
	 * @return the collections manager
	 */
	protected LibraryManager getManager() {
		if (libraryManager == null) {
			if (externalDialog != null)
				libraryManager = new LibraryManager(this, externalDialog);
			else
				libraryManager = new LibraryManager(this, frame);
		}
		return libraryManager.update();
	}

	/**
	 * Gets the selected LibraryTreePanel, if any.
	 * 
	 * @return the selected treePanel, or null if none
	 */
	public LibraryTreePanel getSelectedTreePanel() {
		return (LibraryTreePanel) tabbedPane.getSelectedComponent();
	}

	/**
	 * Gets the LibraryTreePanel at a specified tab index.
	 * 
	 * @param index the tab index
	 * @return the treePanel
	 */
	protected LibraryTreePanel getTreePanel(int index) {
		return (LibraryTreePanel) tabbedPane.getComponentAt(index);
	}

	/**
	 * Gets the title of the tab associated with a given path.
	 * 
	 * @param path the collection path
	 * @return the tab title
	 */
	protected String getTabTitle(String path) {
		int i = getTabIndexFromPath(path);
		return i > -1 ? getTabTitle(i) : null;
	}

	/**
	 * Gets the title of the tab at a given index.
	 * 
	 * @param index the tab index
	 * @return the tab title
	 */
	protected String getTabTitle(int index) {
		String title = tabbedPane.getTitleAt(index);
		if (title == null)
			return null;
		if (title.endsWith("*")) //$NON-NLS-1$
			title = title.substring(0, title.length() - 1);
		return title;
	}

	/**
	 * Gets the index of the tab associated with a given path.
	 * 
	 * @param path the collection path
	 * @return the tab index
	 */
	protected int getTabIndexFromPath(String path) {
		for (int i = 0; i < tabbedPane.getTabCount(); i++) {
			LibraryTreePanel next = getTreePanel(i);
			if (next.pathToRoot.equals(path))
				return i;
		}
		return -1;
	}

	/**
	 * Gets the index of the tab associated with a given title.
	 * 
	 * @param title the tab title
	 * @return the tab index
	 */
	protected int getTabIndexFromTitle(String title) {
		for (int i = 0; i < tabbedPane.getTabCount(); i++) {
			String next = tabbedPane.getTitleAt(i);
			if (next.equals(title))
				return i;
		}
		return -1;
	}

	/**
	 * Gets the recent collection.
	 * 
	 * @return the collection, or null if failed
	 */
	public LibraryCollection getRecentCollection() {
		/** @j2sIgnore */
		{
			String path = getOSPPath() + RECENT_COLLECTION_NAME;
			// check open tabs
			int i = getTabIndexFromPath(path);
			if (i > -1) {
				LibraryTreePanel treePanel = getTreePanel(i);
				LibraryResource record = treePanel.rootResource;
				if (record instanceof LibraryCollection) {
					return (LibraryCollection) record;
				}
			}

			File recentCollectionFile = new File(path);
			// create recent collection if none exists
			if (!recentCollectionFile.exists()) {
				String name = ToolsRes.getString("LibraryCollection.Name.Recent"); //$NON-NLS-1$
				LibraryCollection recentCollection = new LibraryCollection(name);
				String base = XML.getDirectoryPath(path);
				recentCollection.setBasePath(XML.forwardSlash(base));
				// save new collection
				XMLControl control = new XMLControlElement(recentCollection);
				control.write(path);
			}

			XMLControlElement control = new XMLControlElement(path);
			if (!control.failedToRead() && control.getObjectClass() != null
					&& LibraryCollection.class.isAssignableFrom(control.getObjectClass())) {
				LibraryCollection collection = (LibraryCollection) control.loadObject(null);
				collection.collectionPath = path;
				return collection;
			}
		}
		return null;
	}

	protected void loadResourceAsync(String path, Function<LibraryResource, Void> whenDone) {
		isResourcePathXML = false;

		// BH moving this forward; Java was looking at an "https://..." file
		// path to check if it was a directory?? SwingJS was allowing it to be a
		// directory
		if (LibraryComPADRE.isComPADREPath(path)) {
			whenDone.apply(LibraryComPADRE.getCollection(path));
			return;
		}

		// was first:
		File targetFile = new File(path);
		if (targetFile.isDirectory()) {
			whenDone.apply(createCollectionFromDirectory(targetFile, targetFile, TRACKER_FILTER));
			return;
		}

		XMLControlElement control = new XMLControlElement();
		control.readAsync(path, (fullPath) -> {
			if (control.failedToRead() || control.getObjectClass() == null
					|| !LibraryResource.class.isAssignableFrom(control.getObjectClass())) {
				whenDone.apply(createResource(targetFile, targetFile.getParentFile(), TRACKER_FILTER));
			} else {
				isResourcePathXML = true;
				whenDone.apply((LibraryResource) control.loadObject(null));
			}
			return null;
		});

	}

	/**
	 * Creates a LibraryResource that describes and targets a file.
	 * 
	 * @param targetFile the target file
	 * @param baseDir    the base directory for relative paths
	 * @param filter     a FileFilter to determine if the file is a DL library
	 *                   resource
	 * @return a LibraryResource that describes and targets the file
	 */
	protected LibraryResource createResource(File targetFile, File baseDir, FileFilter filter) {
		if (targetFile == null || !targetFile.exists())
			return null;
		if (!filter.accept(targetFile))
			return null;

		String fileName = targetFile.getName();
		String path = XML.forwardSlash(targetFile.getAbsolutePath());
		String base = XML.forwardSlash(baseDir.getAbsolutePath());
		String relPath = XML.getPathRelativeTo(path, base);
		LibraryResource record = new LibraryResource(fileName);
		record.setBasePath(base);
		record.setTarget(relPath);

		fileName = fileName.toLowerCase();
		if (fileName.indexOf(".htm") > -1) { //$NON-NLS-1$
			record.setHTMLPath(relPath);
			record.setType(LibraryResource.HTML_TYPE);
		}
		checkTrackerType(record, fileName, filter);
		boolean isTRZ = (fileName.endsWith(".zip") && filter == TRACKER_FILTER) || fileName.endsWith(".trz");
		if (isTRZ) {
			// look for html in TRZ files
			Map<String, ZipEntry> contents = ResourceLoader.getZipContents(path, true);
			if (contents != null) {
				// determine baseName
				String baseName = XML.stripExtension(XML.getName(path)); // first guess: filename
				for (String next : contents.keySet()) {
					if (next.indexOf("_thumbnail") > -1) {
						String thumb = XML.getName(next);
						baseName = thumb.substring(0, thumb.indexOf("_thumbnail"));
						break;
					}
				}
				for (String next : contents.keySet()) {
					if (next.endsWith(".html") || next.endsWith(".htm")) { //$NON-NLS-1$ //$NON-NLS-2$
						String nextName = XML.getName(next);
						if (XML.stripExtension(nextName).equals(baseName + "_info")) { //$NON-NLS-1$
							// set html path to info html
							String trzName = XML.getName(path);
							record.setHTMLPath(trzName + "!/" + next);
							break;
						}
					}
				}
			}
		}

		return record;
	}

	/**
	 * Creates a LibraryCollection containing all DL resources in a target
	 * directory.
	 * 
	 * @param targetDir the target directory
	 * @param base      the base directory for relative paths
	 * @param filter    a FileFilter to determine which files are DL resources
	 * @return the collection
	 */
	private LibraryCollection createCollectionFromDirectory(File targetDir, File base, FileFilter filter) {
		// find HTML files in this folder
		FileFilter htmlFilter = new HTMLFilter();
		File[] htmlFiles = targetDir.listFiles(htmlFilter);
		HashSet<File> matchedNames = new HashSet<File>();

		String name = targetDir.getName();
		LibraryCollection collection = new LibraryCollection(name);
		if (base == targetDir) { // set base path ONLY for the root directory
			collection.setBasePath(XML.forwardSlash(base.getAbsolutePath()));
		}
		// look for HTML with name = folder name + "_info"
		for (File htmlFile : htmlFiles) {
			if (XML.stripExtension(htmlFile.getName()).equals(name + "_info")) { //$NON-NLS-1$
				String relPath = XML.getPathRelativeTo(htmlFile.getAbsolutePath(), base.getAbsolutePath());
				collection.setHTMLPath(relPath);
				String htmlCode = ResourceLoader.getHTMLCode(htmlFile.getAbsolutePath());
				String title = ResourceLoader.getTitleFromHTMLCode(htmlCode);
				if (title != null) {
					collection.setName(title);
				}
				matchedNames.add(htmlFile);
			}
		}

		// find subfolders
		File[] subdirs = targetDir.listFiles(new DirectoryFilter());
		for (File dir : subdirs) {
			LibraryCollection subCollection = createCollectionFromDirectory(dir, base, filter);
			if (subCollection.getResources().size() > 0)
				collection.addResource(subCollection);
		}

		// find filtered DL resources
		File[] resourceFiles = filter == null ? targetDir.listFiles() : targetDir.listFiles(filter);
		for (File next : resourceFiles) {
			if (htmlFilter.accept(next))
				continue;
			String relPath = XML.getPathRelativeTo(next.getAbsolutePath(), base.getAbsolutePath());
			String fileName = next.getName();
			String baseName = XML.stripExtension(fileName);
			LibraryResource record = new LibraryResource(fileName);
			collection.addResource(record);
			record.setTarget(relPath);
			// assign resource type to zip files
			checkTrackerType(record, fileName, filter);
			// look for HTML with base name + "_info"
			for (File htmlFile : htmlFiles) {
				String htmlName = XML.stripExtension(htmlFile.getName());
				if (htmlName.equals(baseName + "_info")) { //$NON-NLS-1$
					if ("".equals(record.getHTMLPath())) { //$NON-NLS-1$
						relPath = XML.getPathRelativeTo(htmlFile.getAbsolutePath(), base.getAbsolutePath());
						record.setHTMLPath(relPath);
						String htmlCode = ResourceLoader.getHTMLCode(htmlFile.getAbsolutePath());
						String title = ResourceLoader.getTitleFromHTMLCode(htmlCode);
						if (title != null) {
							record.setName(title);
						}
					}
					matchedNames.add(htmlFile);
					break;
				}
			}

		}
		// insert unmatched HTML files at top of the collection
		int i = 0;
		for (File html : htmlFiles) {
			if (matchedNames.contains(html) || filter != null && !filter.accept(html))
				continue;
			String fileName = html.getName();
			LibraryResource record = new LibraryResource(fileName);
			String relPath = XML.getPathRelativeTo(html.getAbsolutePath(), base.getAbsolutePath());
			record.setHTMLPath(relPath);
			record.setType(LibraryResource.HTML_TYPE);
			collection.insertResource(record, i++);
		}
		return collection;
	}

	private static void checkTrackerType(LibraryResource record, String fileName, FileFilter filter) {
		if (fileName.toLowerCase().endsWith(".trz")
				|| filter == TRACKER_FILTER && fileName.toLowerCase().endsWith(".zip")) { //$NON-NLS-1$
			record.setType(LibraryResource.TRACKER_TYPE);
		}
	}

	/**
	 * Creates the visible components of this panel.
	 */
	private void createGUI() {
//		double factor = 1 + FontSizer.getLevel() * 0.25;
		double factor = 1 + (FontSizer.getFactor() - 1) * 0.5;
		int w = (int) (factor * width);
		int h = (int) (factor * hight);
		setPreferredSize(new Dimension(w, h));

		loadCollectionAction = new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				javax.swing.MenuSelectionManager.defaultManager().clearSelectedPath();
				collectionsMenu.setPopupMenuVisible(false);
				loadTab(e.getActionCommand(), null);
			}
		};

		// create command action, label, field and button
		commandAction = new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				doCommand();
			}
		};

		// create download action for button listener
		downloadAction = new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				doDownload();
			}
		};

		commandLabel = new JLabel();
		commandLabel.setAlignmentX(CENTER_ALIGNMENT);
		commandLabel.setBorder(BorderFactory.createEmptyBorder(0, 3, 0, 2));
		commandField = new JTextField() {
			@Override
			public Dimension getPreferredSize() {
				Dimension dim = super.getPreferredSize();
//BH why this? AWT will handle the width
//				dim.width = Math.max(dim.width, 400);
				return dim;
			}
		};
		LibraryTreePanel.setDefaultForeground(commandField.getForeground());
		commandField.addActionListener(commandAction);
		commandField.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				String text = commandField.getText();
				boolean enable = !"".equals(text);
				setButtonEnabled(openButton, enable); // $NON-NLS-1$
//				setButtonEnabled(downloadButton, enable && ResourceLoader.isHTTP(text)); //$NON-NLS-1$
				setButtonEnabled(downloadButton, enable);
				textChanged = keyPressed;
				LibraryTreePanel treePanel = getSelectedTreePanel();
				if (treePanel != null) {
					treePanel.command = text;
					LibraryTreeNode node = treePanel.getSelectedNode();
					if (node != null && node.isRoot() && node.record instanceof LibraryCollection
							&& treePanel.pathToRoot.equals(text)) {
						setButtonEnabled(openButton, false);
						setButtonEnabled(downloadButton, false);
					}
				} else {
					commandField.setBackground(Color.yellow);
					commandField.setForeground(LibraryTreePanel.getDefaultForeground());
				}
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				boolean enable = !"".equals(commandField.getText());
				setButtonEnabled(openButton, enable); // $NON-NLS-1$
				setButtonEnabled(downloadButton, enable); // $NON-NLS-1$
				textChanged = keyPressed;
				LibraryTreePanel treePanel = getSelectedTreePanel();
				if (treePanel != null) {
					treePanel.command = commandField.getText();
				} else {
					commandField.setBackground(Color.yellow);
					commandField.setForeground(LibraryTreePanel.getDefaultForeground());
				}
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
			}
		});
		commandField.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				keyPressed = true;
			}

			@Override
			public void keyReleased(KeyEvent e) {
				LibraryTreePanel treePanel = getSelectedTreePanel();
				if (treePanel != null && textChanged && e.getKeyCode() != KeyEvent.VK_ENTER) {
					commandField.setBackground(Color.yellow);
					commandField.setForeground(LibraryTreePanel.getDefaultForeground());
					treePanel.setSelectedNode(null);
				}
				textChanged = keyPressed = false;
			}
		});
		commandField.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				commandField.selectAll();
			}
		});

		openButton = new OSPButton(commandAction);

		downloadButton = new OSPButton(downloadAction);
		downloadButton.setIcon(downloadIcon);
		downloadButton.setDisabledIcon(downloadDisabledIcon);

		// create search action, label, field and button
		searchAction = new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				String searchTerm = searchField.getText().trim();
				if (searchTerm.length() == 0)
					return;
				searchField.selectAll();
				searchField.setBackground(Color.white);
				workerManager.startSearch(searchTerm);
			}
		};
		searchLabel = new JLabel();
		searchLabel.setAlignmentX(CENTER_ALIGNMENT);
		searchLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 3));
		searchField = new LibraryTreePanel.EntryField() {
			@Override
			public Dimension getMaximumSize() {
				Dimension dim = super.getMaximumSize();
				dim.width = (int) (120 * FontSizer.getFactor());
				return dim;
			}

			@Override
			public Dimension getPreferredSize() {
				Dimension dim = super.getPreferredSize();
				dim.width = (int) (120 * FontSizer.getFactor());
				return dim;
			}

		};
		searchField.addActionListener(searchAction);
		searchTargetButton = new OSPButton(searchTargetIcon);
		searchTargetButton.addActionListener((e) -> {
			chooseSearchTargets();
		});
		searchTargetButton.setToolTipText(ToolsRes.getString("LibraryBrowser.Dialog.SearchTargets.Text"));
		setButtonEnabled(searchTargetButton, false); // set true when Library is fully loaded

		refreshButton = new OSPButton(refreshIcon);
		refreshButton.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				doRefresh();
			}
		});

		tabbedPane = new JTabbedPane(SwingConstants.TOP) {
			@Override
			public void setTitleAt(int i, String title) {
				super.setTitleAt(i, title);
				TabTitle tab = (TabTitle) tabbedPane.getTabComponentAt(i);
				if (tab != null) {
					tab.setTitle(title);
				}
			}
		};
		tabbedPane.addChangeListener(new ChangeListener() {
			@Override
			public void stateChanged(ChangeEvent e) {
				doTabbedPaneChange();
			}
		});
		tabbedPane.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				doTabbedPaneMousePressed(e);
			}
		});

		// create property change listener for treePanels
		treePanelListener = new PropertyChangeListener() {
			@Override
			public void propertyChange(PropertyChangeEvent e) {
				// System.err.println("LibraryBroswer.propertyChange " + e.getPropertyName());
				switch (e.getPropertyName()) {
				case PROPERTY_LIBRARY_EDITED:
					// from LibraryTreePanel
					refreshGUI();
					break;
				case PROPERTY_LIBRARY_TARGET:
					doTreePanelTargeted(e.getOldValue(), e.getNewValue());
					break;
				}
			}
		};

		// create edit button
		editButton = new OSPButton();
		editButton.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				doEdit();
			}
		});

		// assemble toolbar
		toolbar = new JToolBar();
		toolbar.setFloatable(false);
		Border empty = BorderFactory.createEmptyBorder(1, 2, 1, 2);
		Border etched = BorderFactory.createEtchedBorder();
		toolbar.setBorder(BorderFactory.createCompoundBorder(etched, empty));
		toolbar.add(commandLabel);
		toolbar.add(commandField);
		toolbar.add(openButton);
		toolbar.add(downloadButton);
		toolbar.addSeparator();
		toolbar.add(searchTargetButton);
		toolbar.add(searchLabel);
		toolbar.add(searchField);
		toolbar.addSeparator();
		toolbar.add(editButton);
		toolbar.addSeparator();
		toolbar.add(refreshButton);

		add(toolbar, BorderLayout.NORTH);

		// menu items
		fileMenu = new JMenu();
		menubar.add(fileMenu);
		newItem = new JMenuItem();
		int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMask();
		newItem.setAccelerator(KeyStroke.getKeyStroke('N', mask));
		newItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				createNewCollection();
			}
		});
		openItem = new JMenuItem();
		openItem.setAccelerator(KeyStroke.getKeyStroke('O', mask));
		openItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				open();
			}
		});
		closeItem = new JMenuItem();
		closeItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				int i = tabbedPane.getSelectedIndex();
				if (closeTab(i)) {
					refreshGUI();
				}
			}
		});
		closeAllItem = new JMenuItem();
		closeAllItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				for (int i = tabbedPane.getTabCount() - 1; i >= 0; i--) {
					if (!closeTab(i))
						break;
				}
				refreshGUI();
			}
		});
		recentMenu = new JMenu();
		fileMenu.add(recentMenu);
		saveItem = new JMenuItem();
		saveItem.setAccelerator(KeyStroke.getKeyStroke('S', mask));
		saveItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				save();
			}
		});
		saveAsItem = new JMenuItem();
		saveAsItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				String path = saveAs();
				history.addRecent(path, false);
				refreshRecentMenu();
			}
		});

		exitItem = new JMenuItem();
		exitItem.setAccelerator(KeyStroke.getKeyStroke('Q', mask));
		exitItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				exit();
			}
		});

		collectionsMenu = new JMenu();
		menubar.add(collectionsMenu);

		manageMenu = new JMenu();
		if (!OSPRuntime.isJS)
			menubar.add(manageMenu);
		collectionsItem = new JMenuItem();
		manageMenu.add(collectionsItem);
		collectionsItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				getManager().selectPanel(LibraryManager.SELECT_COLLECTIONS);
			}
		});
		cacheItem = new JMenuItem();
		manageMenu.add(cacheItem);
		cacheItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				getManager().selectPanel(LibraryManager.SELECT_CACHE);
			}
		});
		searchItem = new JMenuItem();
		manageMenu.add(searchItem);
		searchItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				getManager().selectPanel(LibraryManager.SELECT_SEARCH);
			}
		});

		helpMenu = new JMenu();
		menubar.add(helpMenu);
		helpItem = new JMenuItem();
//		helpItem.setAccelerator(KeyStroke.getKeyStroke('H', mask));
		helpItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				doShowHelp();
			}
		});
		helpMenu.add(helpItem);
		helpMenu.addSeparator();
		logItem = new JMenuItem();
//		logItem.setAccelerator(KeyStroke.getKeyStroke('L', mask));
		logItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				OSPLog.showLogInvokeLater();
			}
		});
		helpMenu.add(logItem);
		helpMenu.addSeparator();
		aboutItem = new JMenuItem();
//		aboutItem.setAccelerator(KeyStroke.getKeyStroke('A', mask));
		aboutItem.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				showAboutDialog();
			}
		});
		helpMenu.add(aboutItem);

		// create html about-browser pane
		htmlAboutPane = LibraryTreePanel.newHTMLPane("about");
		htmlAboutPane.setName("BH_test_htmlAbout");
		htmlScroller = new JScrollPane(htmlAboutPane);
		htmlAboutPane.setText(getAboutLibraryBrowserText());
//		HTMLDocument document = (HTMLDocument) htmlAboutPane.getDocument();
//		document.getStyleSheet().addRule(LibraryResource.getHTMLStyles());
		htmlAboutPane.setCaretPosition(0);

		window.addWindowListener(new WindowAdapter() {
			@Override
			public void windowOpened(WindowEvent e) {
				workerManager.startLibararyLoader();
			}
		});
		messageButton = new JButton();
		messageButton.addActionListener((e) -> {
			if (messageButton.getBackground() == Color.YELLOW) {
				cancelLoading();
			}
		});
		messageButton.setHorizontalAlignment(SwingConstants.LEFT);
		messageButton.setBorder(BorderFactory.createEmptyBorder(1, 6, 1, 6));
		add(messageButton, BorderLayout.SOUTH);
		messageButton.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
					cancelLoading();
				}
			}
		});

		setMessage(null, null);
	}

	private void doEdit() {
		LibraryTreePanel treePanel = getSelectedTreePanel();
		if (treePanel == null)
			return;
		if (!treePanel.isEditing()) {
			treePanel.setEditing(true);
			refreshGUI();
		} else if (!treePanel.isChanged()) {
			treePanel.setEditing(false);
			refreshGUI();
		} else {
			JPopupMenu popup = new JPopupMenu();
			JMenuItem item = new JMenuItem(ToolsRes.getString("LibraryBrowser.MenuItem.SaveEdits")); //$NON-NLS-1$
			popup.add(item);
			item.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					String path = save();
					if (path == null)
						return;
					treePanel.setEditing(false);
					refreshGUI();
				}
			});
			item = new JMenuItem(ToolsRes.getString("LibraryBrowser.MenuItem.Discard")); //$NON-NLS-1$
			popup.add(item);
			item.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					treePanel.setEditing(false);
					treePanel.revert();
					refreshGUI();
				}
			});
			FontSizer.setFonts(popup, FontSizer.getLevel());
			popup.show(editButton, 0, editButton.getHeight());
		}
	}

	private void doDownload() {
		String urlPath = commandField.getText().trim();
		if (urlPath == null || "".equals(urlPath))
			return;
		String uriPath = ResourceLoader.getURIPath(urlPath);

		// special handling for ComPADRE
		LibraryTreePanel treePanel = getSelectedTreePanel();
		LibraryTreeNode node = (treePanel == null ? null : treePanel.getSelectedNode());
		LibraryResource record = node == null ? null : node.record;
		String name = getDownloadName(urlPath, record);

		// choose file and save resource
		VideoIO.getChooserFilesAsync("save resource " + name, //$NON-NLS-1$
				(files) -> {
					if (VideoIO.getChooser().getSelectedOption() == AsyncFileChooser.APPROVE_OPTION && files != null) {
						File file = ResourceLoader.downloadResourceFromDialog(uriPath, files[0]);
						if (file != null) {
							LibraryBrowser.this.firePropertyChange(PROPERTY_LIBRARY_TARGET, HINT_DOWNLOAD_RESOURCE,
									file);
						}
					}
					return null;
				});
	}

	private String getDownloadName(String name, LibraryResource record) {
		String target = (record == null ? name : record.getAbsoluteTarget());
		if (target.indexOf("document/ServeFile.cfm?") >= 0) { //$NON-NLS-1$
			target = (record == null ? null : record.getProperty(PROPERTY_RECORD_DOWNLOAD_NAME)); // $NON-NLS-1$
			if (target != null)
				return target;
			name = name + ".zip";
		}
		return XML.getName(ResourceLoader.getNonURIPath(name));
	}

	/**
	 * Loads a tab from a given path. If the tab is already loaded, this selects it.
	 * if not yet loaded, this adds a new tab and selects it. If a treePath is
	 * specified, the node it points to will be selected
	 * 
	 * @param path     the path
	 * @param treePath tree path to select in root-first order (may be null)
	 */
	protected void loadTab(String path, List<String> treePath) {
		if (path == null)
			return;
		path = XML.forwardSlash(path);
		history.addRecent(path, false);
		refreshRecentMenu();
		// select tab and treePath if path is already loaded
		int i = getTabIndexFromPath(path);
		if (i > -1) {
			tabbedPane.setSelectedIndex(i);
			LibraryTreePanel treePanel = getTreePanel(i);
			treePanel.setSelectionPath(treePath);
			return;
		}
		// otherwise add new tab
		loadTabAndListen(path, treePath, "LoadTab");
	}

	private boolean loadTabAndListen(String path, List<String> treePath, String mode) {
		return addTabAndExecute(path, treePath, new PropertyChangeListener() {
			@Override
			public void propertyChange(PropertyChangeEvent e) {
				switch (e.getPropertyName()) {
				case "progress":
					int n = ((Integer) e.getNewValue()).intValue();
					if (n >= 0)
						processTabAdded(mode, n);
					break;
				}
			}
		});
	}

	private void processTabAdded(String mode, int n) {
		OSPRuntime.showStatus("LibaryBrowser: " + n);//$NON-NLS-1$
		tabbedPane.setSelectedIndex(n);
		switch (mode) {
		case "LoadTab"://$NON-NLS-1$
			break;
		case "OpenRecent"://$NON-NLS-1$
			refreshGUI();
			break;
		case "CreateNew"://$NON-NLS-1$
			LibraryTreePanel treePanel = getSelectedTreePanel();
			if (treePanel == null)
				break;
			treePanel.setEditing(true);
			treePanel.setChanged();
			// new collection is saved in a temp xml file
			treePanel.setName("temp");
			String temp = ToolsRes.getString("LibraryBrowser.MenuItem.New");
			treePanel.rootNode.setName(temp);
			refreshGUI();
			break;
		}
	}

	/**
	 * Adds a tab displaying a library resource with a given path. If a treePath is
	 * specified, the node it points to will be selected
	 * 
	 * @param path     the path to the resource
	 * @param treePath tree path to select in root-first order (may be null)
	 * @param listener
	 * @return true if successful
	 */
	private boolean addTabAndExecute(String path, List<String> treePath, PropertyChangeListener listener) {
		if (path == null)
			return false;
		File cachedFile = ResourceLoader.getSearchCacheFile(path);
		System.err.println("LB.addTabAndExecute " + treePath + path);

		boolean isCachePath = (!history.haveMetadataLoaderListener && cachedFile.exists());
		boolean[] isDialogShown = new boolean[] { false };
		if (!isCachePath && ResourceLoader.isHTTP(path) && !isWebConnected(isDialogShown)
				&& !ResourceLoader.ignoreMissingWebConnection) {
			if (!isDialogShown[0] && ResourceLoader.showWebConnectionDialog() == ResourceLoader.WEB_CONNECTION_RETRY) {
				checkedWebConnection = false;
				ResourceLoader.clearWebTest();
				return addTabAndExecute(path, treePath, listener);
			}
			return false;
		}
		workerManager.startTabLoading(path, -1, treePath, listener);
		return true;
	}

	/**
	 * Shows the help frame and displays a help HTML page.
	 */
	protected void doShowHelp() {
		if (fireHelpEvent) {
			firePropertyChange("help", null, null); //$NON-NLS-1$
			return;
		}
		String helpPath = LIBRARY_HELP_ONLINE;
		if (ResourceLoader.getResource(helpPath) != null) {
			OSPDesktop.displayURL(helpPath); // $NON-NLS-1$ //$NON-NLS-2$
		} else {
			String classBase = "/org/opensourcephysics/resources/tools/html/"; //$NON-NLS-1$
			helpPath = XML.getResolvedPath(LIBRARY_HELP_NAME, classBase);
			if ((helpFrame == null) || !helpPath.equals(helpFrame.getTitle())) {
				helpFrame = new TextFrame(helpPath);
				helpFrame.enableHyperlinks();
				helpFrame.setSize(1000, 700);
				// center on the screen
				Dimension dim = Toolkit.getDefaultToolkit().getScreenSize();
				int x = (dim.width - helpFrame.getBounds().width) / 2;
				int y = (dim.height - helpFrame.getBounds().height) / 2;
				helpFrame.setLocation(x, y);
			}
			helpFrame.setVisible(true);
		}
	}

	protected void doRefresh() {
		LibraryTreePanel treePanel = getSelectedTreePanel();
		if (treePanel == null)
			return;
		LibraryTreeNode node = treePanel.getSelectedNode();
		// if node is root, delete the cache file, if any, and reload the entire
		// collection
		if (node == treePanel.rootNode) {
			File cachedFile = ResourceLoader.getSearchCacheFile(treePanel.pathToRoot);
			if (cachedFile.exists()) {
				cachedFile.delete();
			}
			// reload the root resource or directory
			String pathToRoot = treePanel.pathToRoot;
			workerManager.loadResourceAsync(pathToRoot, new Consumer<Object>() {

				@Override
				public void accept(Object o) {
					LibraryResource resource = (LibraryResource) o;
					if (resource != null) {
						boolean isXML = pathToRoot.toLowerCase().endsWith(".xml");
						treePanel.setRootResource(resource, treePanel.pathToRoot, treePanel.rootNode.isEditable(),
								isXML);
						refreshTabTitle(pathToRoot, treePanel.rootResource);
						// start background SwingWorker to load metadata and set up search database
						treePanel.startMetadataWorker(null);
						refreshGUI(false);
						return;
					}
				}
			});
		} else if (node != null) {
			treePanel.refreshNode(node);
		}

	}

	/**
	 * Refreshes the title of a tab based on the properties of a LibraryCollection
	 * and the path associated with that collection.
	 * 
	 * @param path       the collection path
	 * @param collection the LibraryCollection itself
	 */
	protected void refreshTabTitle(String path, LibraryResource collection) {
		int n = getTabIndexFromPath(path);
		if (n == -1)
			return;

		String title = library.getAllPathsToNameMap().get(path);
		if (title == null)
			title = collection.getTitle(path);

		// add a TabTitle with expand and contract icons to ComPADRE tab
		if (path.contains(LibraryComPADRE.TRACKER_SERVER_TREE) && tabbedPane.getTabComponentAt(n) == null) {
			boolean primary = path.contains("OSPPrimary"); //$NON-NLS-1$
			Icon icon = primary ? expandIcon : contractIcon;
			Icon heavyIcon = primary ? heavyExpandIcon : heavyContractIcon;
			TabTitle tabTitle = new TabTitle(icon, heavyIcon);
			tabTitle.refreshFontSize();
			tabTitle.iconLabel.setToolTipText(primary ? ToolsRes.getString("LibraryBrowser.Tooltip.Expand") : //$NON-NLS-1$
					ToolsRes.getString("LibraryBrowser.Tooltip.Contract")); //$NON-NLS-1$
			tabbedPane.setTabComponentAt(n, tabTitle);
		}
		boolean changed = getTreePanel(n).isChanged();
		tabbedPane.setTitleAt(n, changed ? title + "*" : title); //$NON-NLS-1$
		library.getAllPathsToNameMap().put(path, title);
		if (n == tabbedPane.getSelectedIndex()) {
			String tabname = " '" + title + "'"; //$NON-NLS-1$ //$NON-NLS-2$
			closeItem.setText(ToolsRes.getString("LibraryBrowser.MenuItem.CloseTab") + tabname); //$NON-NLS-1$
		}
	}

	/**
	 */
	protected void doTreePanelTargeted(Object hint, Object newValue) {
		// Check for a LibraryResource that is not a LibraryColletion
		LibraryTreeNode node = null;
		LibraryResource record = null;
		if (newValue instanceof LibraryTreeNode) {
			node = (LibraryTreeNode) newValue;
			String target = node.getTarget();
			if (isPopulatedCollection(node) || (target != null && target.startsWith("&OSPSubject="))) {
				processTargetCollection(node);
				return;
			}
			record = node.record.getClone(null);
			record.setBasePath(node.getBasePath());
		} else if (newValue instanceof LibraryResource) {
			record = (LibraryResource) newValue;
		}
		processTargetSelection(record, hint);
	}

	protected void doTabbedPaneMousePressed(MouseEvent e) {
		if (!OSPRuntime.isPopupTrigger(e))
			return;
		// make popup and add items
		JPopupMenu popup = new JPopupMenu();
		// close this tab
		JMenuItem item = new JMenuItem(ToolsRes.getString("MenuItem.Close")); //$NON-NLS-1$
		item.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				int i = tabbedPane.getSelectedIndex();
				closeTab(i);
			}
		});
		popup.add(item);
		// add tab to Collections menu
		LibraryTreePanel treePanel = getSelectedTreePanel();
		if (!"".equals(treePanel.pathToRoot) && !library.containsPath(treePanel.pathToRoot, false)) { //$NON-NLS-1$
			item = new JMenuItem(ToolsRes.getString("LibraryBrowser.MenuItem.AddToLibrary")); //$NON-NLS-1$
			item.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					addToCollections(treePanel.pathToRoot, null);
				}
			});
			popup.addSeparator();
			popup.add(item);
		}
		FontSizer.setFonts(popup, FontSizer.getLevel());
		popup.show(tabbedPane, e.getX(), e.getY() + 8);
	}

	protected void doTabbedPaneChange() {
		refreshGUI();
		LibraryTreePanel treePanel = getSelectedTreePanel();
		if (treePanel != null) {
			LibraryTreeNode node = treePanel.getSelectedNode();
			if (node != null) {
				String path = node.isRoot() ? treePanel.pathToRoot : node.getAbsoluteTarget();
				commandField.setText(path);
				setMessage(node.getToolTip(), null);
				treePanel.showInfo(node, "tabbedPaneChange");
			} else {
				commandField.setText(treePanel.command);
				commandField.setCaretPosition(0);
			}
		}
		commandField.setBackground(Color.white);
		commandField.setForeground(LibraryTreePanel.getDefaultForeground());
		refreshLibraryManagerGUI(false);
	}

	protected void refreshLibraryManagerGUI(boolean searchTabOnly) {
		if (libraryManager == null)
			return;
		if (searchTabOnly) {
			libraryManager.refreshSearchTab();
		} else {
			libraryManager.refreshGUI();
		}
	}

	protected void flashOpen() {
		flash(true);
		Timer t = new Timer(500, new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {
				flash(false);
			}

		});
		t.setRepeats(false);
		t.start();
	}

	protected void flash(boolean b) {
		openButton.setForeground(b ? Color.yellow : Color.black);
	}

	/**
	 * Sets a message in the message label.
	 * 
	 * @param message the message. Will be truncated if too long.
	 * @param color   the background color
	 */
	public void setMessage(String message, Color color) {
		boolean isEmpty = (message == null || "".equals(message.trim()));
		messageButton.setText(isEmpty ? " " : message);
		messageButton.setBackground(color != null ? color : Color.WHITE);
		messageButton.setFont(color != null ? openButton.getFont() : commandField.getFont());
		if (color != null)
			messageButton.requestFocusInWindow();
	}

	protected void processTargetCollection(LibraryTreeNode node) {

		Runnable onSuccess = new Runnable() {

			@Override
			public void run() {
				node.createChildNodes();
				LibraryTreePanel.removeHTMLPaneNode(node);
				getSelectedTreePanel().scrollToPath(((LibraryTreeNode) node.getLastChild()).getTreePath(), false);
				getSelectedTreePanel().showInfo(node, "LibraryBrowser.processTargetCollection");
				setCursor(Cursor.getDefaultCursor());
			}

		};

		Runnable onFailure = new Runnable() {

			@Override
			public void run() {
				setCursor(Cursor.getDefaultCursor());
				String s = "\"" + node.getName() + "\""; //$NON-NLS-1$
				JOptionPane.showMessageDialog(browser, ToolsRes.getString("LibraryBrowser.Dialog.NoResources.Message"), //$NON-NLS-1$
						s, JOptionPane.PLAIN_MESSAGE);
			}

		};
		setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		LibraryComPADRE.loadResources(node, onSuccess, onFailure);
	}

	protected void processTargetSelection(LibraryResource record, Object hint) {
		workerManager.processTargetSelectionAsyc(record, hint);
	}

	private void startupTracker(String target) {
		String trackerHome = (String) OSPRuntime.getPreference("TRACKER_HOME");
		boolean launched = false;
		if (trackerHome != null && !useOnlineOnly) {
			// never implemented?
			launched = launchTrackerJar(trackerHome, target);
		}
		if (!launched) {
			String encodedUrl = OSPRuntime.encodeURIComponent(target);
			// OSPDesktop.displayURL(TRACKER_ONLINE + "\""+encodedUrl+"\"");
			OSPDesktop.displayURL(TRACKER_ONLINE + encodedUrl);
		}
	}

	protected String getChooserDir() {
		return history.getChooserDir();
	}

	protected void setChooserDir(File file) {
		history.setChooserDir(file.isDirectory() ? file.toString() : file.getParent());
	}

	/**
	 * 
	 * LibraryHistory collects the three special library fields that are really
	 * "browser" fields -- chooserDir, openTabPaths, and recentTabs -- which were
	 * formerly fields of Library.
	 * 
	 * These three fields are only written to XML if enabled == true. Which means
	 * only from the exit() method.
	 * 
	 * The class is static and protected (package-limited).
	 * 
	 *
	 * 
	 */
	protected static class LibraryHistory {

		/**
		 * only set true upon exit; checked in Library.save()
		 */
		private boolean enabled;

		private String chooserDir;
		private String[] openTabPaths;
		private final ArrayList<String> recentTabs = new ArrayList<String>();
		private final static int maxRecentTabCount = 6;

		protected String libraryPath;
		protected PropertyChangeListener webMetadataLoaderListener;
		protected boolean haveMetadataLoaderListener;
		protected boolean localLibraryLoaded;

		public boolean isEnabled() {
			return enabled;
		}

		protected void setEnabled(boolean b) {
			enabled = b;
		}

		protected void setOpenTabPaths(String[] paths) {
			openTabPaths = paths;
		}

		protected String[] getOpenTabPaths() {
			return openTabPaths;
		}

		protected void setChooserDir(String path) {
			chooserDir = path;
		}

		protected String getChooserDir() {
			return chooserDir;
		}

		protected ArrayList<String> getRecentTabs() {
			return recentTabs;
		}

		/**
		 * Adds a path to the list of recently opened tabs.
		 * 
		 * @param filename the absolute path to a recently opened or saved file.
		 * @param atEnd    true to add at end of the list
		 */
		protected void addRecent(String filename, boolean atEnd) {
			if (filename == null)
				return;
			synchronized (recentTabs) {
				while (recentTabs.contains(filename))
					recentTabs.remove(filename);
				if (atEnd)
					recentTabs.add(filename);
				else
					recentTabs.add(0, filename);
				while (recentTabs.size() > maxRecentTabCount) {
					recentTabs.remove(recentTabs.size() - 1);
				}
			}
		}

		/**
		 * Removes a path from the list of recently opened tabs.
		 * 
		 * @param filename the path to remove.
		 */
		protected void removeRecent(String filename) {
			if (filename == null)
				return;
			synchronized (recentTabs) {
				while (recentTabs.contains(filename))
					recentTabs.remove(filename);
			}
		}

		protected void setOSPFileChooserDir() {
			if (chooserDir != null) {
				try {
					File f = new File(chooserDir);
					if (f.exists() && f.isDirectory())
						OSPRuntime.getChooser().setCurrentDirectory(f);
				} catch (Exception e) {
					// nevermind...
				}
			}
		}

	}

	protected void doCommand() {
		if (!openButton.isEnabled())
			return;
		commandField.setBackground(Color.white);
		commandField.setForeground(LibraryTreePanel.getDefaultForeground());

		// get or create LibraryResource to send to TFrame and other listeners
		LibraryResource record = null;

		// see if the command field describes a resource that can be found
		String path = commandField.getText().trim();
		LibraryTreePanel tpanel = getSelectedTreePanel();
		LibraryTreeNode node = (tpanel == null ? null : tpanel.getSelectedNode());
		if (node != null && path.equals(node.getAbsoluteTarget())) {
			if (node.record != null && !path.equals(node.record.getAbsoluteTarget())) {
				node.record.setBasePath(node.getBasePath());
			}
			processTargetSelection(node.record, HINT_LOAD_RESOURCE);
			return;
		}
		if (path.equals("")) //$NON-NLS-1$
			return;
		path = XML.forwardSlash(path);
		Resource res = null;
		ResourceLoader.warningShown = false;
		// BH 2020.11.12 presumes file not https here
		String xmlPath = ResourceLoader.getNonURIPath(path);
		if (ResourceLoader.isHTTP(path)) {
			path = path.replace("/OSP/", "/osp/");
			if (OSPRuntime.isJS) {
				path = path.replace("http:", "https:");
			}
		}
		// if path has no extension, look for xml file with same name
		if (!path.startsWith("https://www.compadre.org/osp/") //$NON-NLS-1$
				&& XML.getExtension(path) == null) {
			while (xmlPath.endsWith("/")) //$NON-NLS-1$
				xmlPath = xmlPath.substring(0, xmlPath.length() - 1);
			if (!xmlPath.equals("")) { //$NON-NLS-1$
				String name = XML.getName(xmlPath);
				xmlPath += "/" + name + ".xml"; //$NON-NLS-1$ //$NON-NLS-2$
				res = ResourceLoader.getResource(xmlPath);
			}
		}

		if (res != null)
			path = xmlPath;
		else
			res = ResourceLoader.getResourceZipURLsOK(path);

		if (res == null) {
			commandField.setForeground(LibraryTreePanel.darkRed);
			return;
		}

		boolean isCollection = (res.getFile() != null && res.getFile().isDirectory())
				|| !TRACKER_FILTER.acceptPath(path) && "LibraryCollection".equals(res.getXMLClassName());

		if (isCollection) {
			loadTab(path, null);
			refreshGUI();
			LibraryTreePanel treePanel = getSelectedTreePanel();
			if (treePanel != null && treePanel.pathToRoot.equals(path)) {
				treePanel.setSelectedNode(treePanel.rootNode);
				commandField.setBackground(Color.white);
				commandField.repaint();
			}
			return;
		}

		record = new LibraryResource(""); //$NON-NLS-1$
		record.setTarget(path);
		record.setProperty(PROPERTY_RECORD_DOWNLOAD_NAME, getDownloadName(path, null));
		// send LibraryResource via property change event to TFrame and other listeners
		firePropertyChange(PROPERTY_LIBRARY_TARGET, HINT_LOAD_RESOURCE, record); // $NON-NLS-1$
	}

	/**
	 * Enables/disables the command button.
	 * 
	 * @param enabled true if enabled
	 */
	public void setComandButtonEnabled(boolean enabled) {
		String text = commandField.getText();
		setButtonEnabled(openButton, enabled && !"".equals(text)); //$NON-NLS-1$
	}

	/**
	 * Refreshes the GUI, including locale-dependent resources strings.
	 */
	public void refreshGUI() {
		refreshGUI(false);
	}

	/**
	 * Refreshes the GUI, including locale-dependent resources strings.
	 * 
	 * @param andRebuild true to refresh strings and rebuild file menu
	 */
	protected void refreshGUI(boolean andRebuild) {
		if (tabbedPane.getTabCount() == 0) {
			// BH unnecessary refresh causes flashing in JavaScript
			if (htmlScroller.getParent() != this) {
				remove(tabbedPane);
				add(htmlScroller, BorderLayout.CENTER);
				validate();
			}
		} else {
			// BH unnecessary refresh causes flashing in JavaScript
			if (tabbedPane.getParent() != this) {
				remove(htmlScroller);
				add(tabbedPane, BorderLayout.CENTER);
			}
		}
		if (andRebuild) {
			// set text strings
			setTitle(ToolsRes.getString("LibraryBrowser.Title")); //$NON-NLS-1$
			fileMenu.setText(ToolsRes.getString("Menu.File")); //$NON-NLS-1$
			newItem.setText(ToolsRes.getString("LibraryBrowser.MenuItem.New")); //$NON-NLS-1$
			openItem.setText(ToolsRes.getString("LibraryBrowser.MenuItem.Open")); //$NON-NLS-1$
			closeAllItem.setText(ToolsRes.getString("LibraryBrowser.MenuItem.CloseAll")); //$NON-NLS-1$
			saveItem.setText(ToolsRes.getString("LibraryBrowser.MenuItem.Save")); //$NON-NLS-1$
			saveAsItem.setText(ToolsRes.getString("LibraryBrowser.MenuItem.SaveAs")); //$NON-NLS-1$
			exitItem.setText(ToolsRes.getString("MenuItem.Exit")); //$NON-NLS-1$
			collectionsMenu.setText(ToolsRes.getString("LibraryBrowser.Menu.Collections")); //$NON-NLS-1$
			manageMenu.setText(ToolsRes.getString("LibraryBrowser.Menu.Manage")); //$NON-NLS-1$
			collectionsItem.setText(ToolsRes.getString("LibraryManager.Tab.MyLibrary") + "..."); //$NON-NLS-1$ //$NON-NLS-2$
			searchItem.setText(ToolsRes.getString("LibraryManager.Tab.Search") + "..."); //$NON-NLS-1$ //$NON-NLS-2$
			cacheItem.setText(ToolsRes.getString("LibraryManager.Tab.Cache") + "..."); //$NON-NLS-1$ //$NON-NLS-2$
			helpMenu.setText(ToolsRes.getString("Menu.Help")); //$NON-NLS-1$
			helpItem.setText(ToolsRes.getString("LibraryBrowser.MenuItem.Help")); //$NON-NLS-1$
			logItem.setText(ToolsRes.getString("MenuItem.Log")); //$NON-NLS-1$
			aboutItem.setText(ToolsRes.getString("MenuItem.About")); //$NON-NLS-1$
			commandLabel.setText(ToolsRes.getString("LibraryTreePanel.Label.Target")); //$NON-NLS-1$
			openButton.setText(ToolsRes.getString("LibraryTreePanel.Button.Load")); //$NON-NLS-1$
			commandField.setToolTipText(ToolsRes.getString("LibraryBrowser.Field.Command.Tooltip")); //$NON-NLS-1$
			searchLabel.setText(ToolsRes.getString("LibraryBrowser.Label.Search") + ":"); //$NON-NLS-1$
			searchField.setToolTipText(ToolsRes.getString("LibraryBrowser.Field.Search.Tooltip")); //$NON-NLS-1$
			refreshRecentMenu();
			// rebuild file menu
			fileMenu.removeAll();
			fileMenu.add(newItem);
			fileMenu.add(openItem);
			fileMenu.add(recentMenu);
			fileMenu.addSeparator();
			fileMenu.add(closeItem);
			fileMenu.add(closeAllItem);
			fileMenu.addSeparator();
			fileMenu.add(saveItem);
			fileMenu.add(saveAsItem);
			fileMenu.addSeparator();
			fileMenu.add(exitItem);
		}
		LibraryTreePanel treePanel = getSelectedTreePanel();
		if (treePanel != null) {
			editButton.setText(!treePanel.isEditing() ? ToolsRes.getString("LibraryBrowser.Button.OpenEditor") : //$NON-NLS-1$
					ToolsRes.getString("LibraryBrowser.Button.CloseEditor")); //$NON-NLS-1$
			setButtonEnabled(editButton, treePanel.isEditable());
			String tabname = " '" + getTabTitle(treePanel.pathToRoot) + "'"; //$NON-NLS-1$ //$NON-NLS-2$
			closeItem.setText(ToolsRes.getString("LibraryBrowser.MenuItem.CloseTab") + tabname); //$NON-NLS-1$
			closeItem.setEnabled(true);
			closeAllItem.setEnabled(true);
			saveItem.setEnabled(treePanel.isChanged());
			saveAsItem.setEnabled(true);
			int i = tabbedPane.getSelectedIndex();
			String title = tabbedPane.getTitleAt(i);
			if (treePanel.isChanged() && !title.endsWith("*")) { //$NON-NLS-1$
				tabbedPane.setTitleAt(i, title + "*"); //$NON-NLS-1$
			} else if (!treePanel.isChanged() && title.endsWith("*")) { //$NON-NLS-1$
				tabbedPane.setTitleAt(i, title.substring(0, title.length() - 1));
			}
			treePanel.refreshGUI(andRebuild);
		} else {
			refreshButton.setToolTipText(ToolsRes.getString("LibraryBrowser.Tooltip.Refresh")); //$NON-NLS-1$
			downloadButton.setToolTipText(ToolsRes.getString("LibraryBrowser.Button.Download.Tooltip"));
			editButton.setText(ToolsRes.getString("LibraryBrowser.Button.OpenEditor")); //$NON-NLS-1$
			saveItem.setEnabled(false);
			closeItem.setText(ToolsRes.getString("LibraryBrowser.MenuItem.CloseTab")); //$NON-NLS-1$
			closeItem.setEnabled(false);
			closeAllItem.setEnabled(false);
			setButtonEnabled(editButton, false);
			setButtonEnabled(refreshButton, false);
			commandField.setText(null);
			setButtonEnabled(openButton, false);
			setButtonEnabled(downloadButton, false);
			saveAsItem.setEnabled(false);
		}
		repaint();
	}

	/**
	 * Refreshes the open recent files menu.
	 *
	 * @param menu the menu to refresh
	 */
	public void refreshRecentMenu() {
		synchronized (lock) {
			recentMenu.setText(ToolsRes.getString("LibraryBrowser.Menu.OpenRecent")); //$NON-NLS-1$
			recentMenu.setEnabled(!history.getRecentTabs().isEmpty());
			if (openRecentAction == null) {
				openRecentAction = new AbstractAction() {
					@Override
					public void actionPerformed(ActionEvent e) {
						String path = e.getActionCommand();
						history.addRecent(path, false);
						// select tab if path is already loaded
						int i = getTabIndexFromPath(path);
						if (i > -1) {
							tabbedPane.setSelectedIndex(i);
							return;
						}
						if (!loadTabAndListen(path, null, "OpenRecent")) {
							history.removeRecent(path);
							refreshRecentMenu();
							JOptionPane.showMessageDialog(LibraryBrowser.this,
									ToolsRes.getString("LibraryBrowser.Dialog.FileNotFound.Message") //$NON-NLS-1$
											+ ": " + path, //$NON-NLS-1$
									ToolsRes.getString("LibraryBrowser.Dialog.FileNotFound.Title"), //$NON-NLS-1$
									JOptionPane.WARNING_MESSAGE);
						}
					}
				};
			}
			recentMenu.removeAll();
			recentMenu.setEnabled(!history.recentTabs.isEmpty());
			for (String next : history.recentTabs) {
				String text = library.getAllPathsToNameMap().get(next);
				if (text == null)
					text = XML.getName(next);
				if (text.contains("temp_"))
					continue;
				JMenuItem item = new JMenuItem(text);
				item.setActionCommand(next);
				item.setToolTipText(next);
				item.addActionListener(openRecentAction);
				recentMenu.add(item);
			}
		}
		FontSizer.setMenuFonts(recentMenu);
	}

	/**
	 * Opens a file using an AsyncFileChooser.
	 */
	protected void open() {
		AsyncFileChooser fileChooser = OSPRuntime.getChooser();
		if (fileChooser == null)
			return;
		for (javax.swing.filechooser.FileFilter filter : fileChooser.getChoosableFileFilters()) {
			fileChooser.removeChoosableFileFilter(filter);
		}
		fileChooser.addChoosableFileFilter(filesAndFoldersFilter);
		fileChooser.addChoosableFileFilter(Launcher.getXMLFilter());
		fileChooser.setAcceptAllFileFilterUsed(false);
		fileChooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
		fileChooser.setFileFilter(filesAndFoldersFilter);
		String oldTitle = fileChooser.getDialogTitle();
		fileChooser.showOpenDialog(this, new Runnable() {

			@Override
			public void run() {
				File file = fileChooser.getSelectedFile();
				if (file != null) {
					setChooserDir(file);
					open(file.getAbsolutePath());
				}
			}

		}, null);
		// reset chooser to original state
		fileChooser.setDialogTitle(oldTitle);
		fileChooser.removeChoosableFileFilter(filesAndFoldersFilter);
		fileChooser.removeChoosableFileFilter(Launcher.getXMLFilter());
		fileChooser.setAcceptAllFileFilterUsed(true);
		fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
	}

	/**
	 * Opens a file with a specified path.
	 * 
	 * @param path the path to the file
	 */
	public void open(String path) {
		loadTab(path, null);
	}

	/**
	 * Closes a tab.
	 * 
	 * @param index the tab number
	 * @return true unless cancelled by user
	 */
	public boolean closeTab(int index) {
		if (index < 0 || index >= tabbedPane.getTabCount())
			return true;
		LibraryTreePanel treePanel = getTreePanel(index);
		if (!treePanel.saveChanges(getTabTitle(index)))
			return false;
		if (treePanel.rootResource == getRecentCollection()) {
			treePanel.save();
		}
		tabbedPane.removeTabAt(index);
		treePanel.cancelMetadataWorker();
		return true;
	}

	/**
	 * Gets the current tab count.
	 * 
	 * @return tab count
	 */
	public int getTabCount() {
		return tabbedPane.getTabCount();
	}

	public void setCommandFieldText(String path) {
		commandField.setText(path);
	}

	public void setCommandField(String path, boolean isRoot, boolean available) {
//		commandField.setText(path);
		commandField.setForeground(available ? LibraryTreePanel.getDefaultForeground() : LibraryTreePanel.darkRed);
		commandField.setCaretPosition(0);
		if (isRoot)
			setButtonEnabled(openButton, false);
		else if (available) {
			flashOpen();
		}
	}

	protected boolean isPath(String path) {
		return commandField.getText().equals(path);
	}

	protected void setMessageForNode(String message, boolean isRoot) {
		setMessage(message, null);
		setRefreshToolTip(isRoot);
	}

	protected void setRefreshForNode(boolean selected, boolean isRoot) {
		setButtonEnabled(refreshButton, selected);
		setRefreshToolTip(isRoot);
	}

	private void setRefreshToolTip(boolean isRoot) {
		refreshButton.setToolTipText(
				ToolsRes.getString(isRoot ? "LibraryBrowser.Tooltip.Reload" : "LibraryBrowser.Tooltip.Refresh")); //$NON-NLS-1$
	}

	public Window getWindow() {
		return window;
	}

	/**
	 * Saves the selected LibraryTreePanel collection.
	 * 
	 * @return the path to the saved file, or null if not saved
	 */
	protected String save() {
		LibraryTreePanel treePanel = getSelectedTreePanel();
		if (treePanel == null)
			return null;

		String path = null;
		if ("temp".equals(treePanel.getName())) {
			treePanel.setName("");
			String tempPath = treePanel.pathToRoot;
			path = saveAs();
			if (path != null && tempPath != null) {
				File tempFile = new File(tempPath);
				tempFile.delete();
				history.addRecent(path, false);
				refreshRecentMenu();
			}
		} else {
			path = treePanel.save();
		}

//		String path = treePanel.save();
		refreshGUI();
		return path;
	}

	/**
	 * Saves the current root resource as a new xml file.
	 * 
	 * @return the path to the saved file, or null if not saved
	 */
	protected String saveAs() {
		String title = ToolsRes.getString("LibraryBrowser.FileChooser.Title.SaveAs"); //$NON-NLS-1$
		String path = getChooserSavePath(title);
		if (path != null) {
			setChooserDir(new File(path));
			path = XML.forwardSlash(path);
			LibraryTreePanel treePanel = getSelectedTreePanel();
			if (treePanel == null)
				return null;
			treePanel.setRootResource(treePanel.rootResource, path, true, true);
			path = save();
			treePanel.setEditing(true);
			refreshTabTitle(path, treePanel.rootResource);
			refreshGUI();
			commandField.setForeground(LibraryTreePanel.getDefaultForeground());
		}
		return path;
	}

	/**
	 * Uses a file chooser to define a path to which a library or resource file
	 * (xml) can be saved. This adds the extension ".xml", if none, and checks for
	 * duplicates.
	 * 
	 * @param chooserTitle the title of the file chooser
	 * @return the path, or null if canceled by the user
	 */
	protected String getChooserSavePath(String chooserTitle) {
		File file = GUIUtils.showSaveDialog(this, chooserTitle);
		if (file == null)
			return null;
		String path = file.getAbsolutePath();
		String extension = XML.getExtension(path);
		if (extension == null) {
			path = XML.stripExtension(path) + ".xml"; //$NON-NLS-1$
			file = new File(path);
			if (file.exists()) {
				int response = JOptionPane.showConfirmDialog(this, ToolsRes.getString("Tool.Dialog.ReplaceFile.Message") //$NON-NLS-1$
						+ " " + file.getName() + "?", //$NON-NLS-1$ //$NON-NLS-2$
						ToolsRes.getString("Tool.Dialog.ReplaceFile.Title"), //$NON-NLS-1$
						JOptionPane.YES_NO_CANCEL_OPTION);
				if (response != JOptionPane.YES_OPTION) {
					return null;
				}
			}
		}
		return path;
	}

	/**
	 * Shows a dialog for the user to choose search targets.
	 */
	private void chooseSearchTargets() {
		workerManager.loadSearchPathMap();
		boolean firstTime = searchTargetChooser == null;
		if (firstTime) {
			searchTargetChooser = new ListChooser(ToolsRes.getString("LibraryManager.Title.Search"),
					ToolsRes.getString("LibraryBrowser.Dialog.SearchTargets.Text") + ":", (JFrame) null, (e) -> {
						Set<String> set = library.getNoSearchSet();
						set.clear();
						for (int i = 0; i < searchTargetNames.size(); i++) {
							String path = searchPathMap.get(searchTargetNames.get(i));
							if (!searchTargetPaths.contains(path)) {
								set.add(path);
							}
						}
					});
			searchTargetChooser.includeCancelButton(false);
			searchTargetChooser.setIconImage(((ImageIcon) searchTargetIcon.getBaseIcon()).getImage());
		}

		searchTargetPaths.clear();
		boolean[] selected = new boolean[searchPathMap.size()];
		int i = 0;
		Set<String> set = library.getNoSearchSet();
		for (String name : searchPathMap.keySet()) {
			String path = searchPathMap.get(name);
			searchTargetPaths.add(path);
			selected[i] = !set.contains(path);
			i++;
		}
		searchTargetChooser.choose(searchTargetPaths, searchTargetNames, null, null, selected, null);
	}

	/**
	 * Returns the set of searchable resources.
	 * 
	 * @return a set of searchable resources
	 */
	protected Set<LibraryResource> getSearchTargets() {
		workerManager.loadSearchResourceMap();
		Set<LibraryResource> searchTargets = new TreeSet<LibraryResource>();
		Set<String> set = library.getNoSearchSet();
		if (searchResourceMap != null) {
			for (LibraryResource r : searchResourceMap.values()) {
				LibraryResource rc = r.getClone(null);
				String path = rc.collectionPath;
				if (path != null && !set.contains(path)) {
					searchTargets.add(rc);
				}
			}
		} else {
			// use only cached targets
			List<File> xmlFiles = ResourceLoader.getSearchFileList();
			for (File file : xmlFiles) {
				XMLControl control = new XMLControlElement(file);
				if (!control.failedToRead() && LibraryResource.class.isAssignableFrom(control.getObjectClass())) {
					LibraryResource resource = (LibraryResource) control.loadObject(null);
					resource.collectionPath = control.getString("real_path"); //$NON-NLS-1$
					String path = resource.collectionPath;
					if (path != null && !set.contains(path)) {
						searchTargets.add(resource);
					}
				}
			}
		}
		return searchTargets;
	}

	private LibraryTreePanel getSearchResultsTreePanel() {
		if (searchResultsTreePanel == null) {
			searchResultsTreePanel = createLibraryTreePanel();
			searchResultsTreePanel.setShowInfoEnabled(false);
			LibraryCollection collection = new LibraryCollection("");
			searchResultsTreePanel.setRootResource(collection, "", false, false); //$NON-NLS-1$
		}
		searchResultsTreePanel.getCollection().setName(ToolsRes.getString("LibraryBrowser.SearchResults"));
		return searchResultsTreePanel;
	}

	/**
	 * Adds a collection to this browser's library after prompting the user to
	 * assign it a name.
	 * 
	 * @param path the path to the collection
	 */
	protected void addToCollections(String path, Runnable whenDone) {
		if (library.containsPath(path, true)) {
			return;
		}
		Consumer<String> addCollection = (proposedName) -> {
			if (proposedName == null)
				return;
			if (proposedName.equals("")) { //$NON-NLS-1$
				proposedName = XML.getName(path); // filename
			}
			library.addCollection(path, proposedName);
			refreshCollectionsMenu();
			refreshGUI();
			if (whenDone != null)
				whenDone.run();
		};
		String proposed = getTabTitle(path);
		if (proposed != null) {
			addCollection.accept(proposed);
		} else {
			workerManager.loadResourceAsync(path, (collection) -> {
				if (collection != null) {
				  addCollection.accept(((LibraryResource) collection).getName());
				}
			});
		}
	}

	/**
	 * Creates a new LibraryCollection file.
	 * 
	 * @return the path to the new collection
	 */
	protected String createNewCollection() {
		// get default path to OSP folder
		String osppath = LibraryBrowser.getOSPPath();
		String path = null;
		if (osppath != null) {
			// save a temp xml file
			String name = "temp_";
			path = osppath + name + "0.xml";
			File file = new File(path);
			if (file.exists()) {
				int i = 1;
				while (i < 100) {
					path = osppath + name + i + ".xml";
					file = new File(path);
					if (!file.exists()) {
						break;
					}
					i++;
				}
			}

			LibraryCollection collection = new LibraryCollection(null);

			// save new collection
			XMLControl control = new XMLControlElement(collection);
			control.write(path);
			path = XML.forwardSlash(path);
			loadTabAndListen(path, null, "CreateNew");
		}
		return path;
	}

	/**
	 * Returns a name that is not a duplicate of an existing name.
	 * 
	 * @param proposed     a proposed name
	 * @param nameToIgnore a name that is ignored when comparing
	 * @return a unique name that is the proposed name plus a possible suffix
	 */
	protected String getUniqueName(String proposed, String nameToIgnore) {
		proposed = proposed.trim();
		if (isDuplicateName(proposed, nameToIgnore)) {
			int i = 2;
			String s = proposed + " (" + i + ")"; //$NON-NLS-1$ //$NON-NLS-2$
			while (isDuplicateName(s, nameToIgnore)) {
				i++;
				s = proposed + " (" + i + ")"; //$NON-NLS-1$ //$NON-NLS-2$
			}
			return s;
		}
		return proposed;
	}

	/**
	 * Determines if a name duplicates an existing name.
	 * 
	 * @param name         the proposed name
	 * @param nameToIgnore a name that is ignored when comparing
	 * @return true if name is a duplicate
	 */
	protected boolean isDuplicateName(String name, String nameToIgnore) {
		// compare with existing names in library and tabbedPane
		for (String next : library.getNames()) {
			if (next.equals(nameToIgnore))
				continue;
			if (name.equals(next))
				return true;
		}
		for (int i = 0; i < tabbedPane.getTabCount(); i++) {
			String title = tabbedPane.getTitleAt(i);
			if (title.endsWith("*")) //$NON-NLS-1$
				title = title.substring(0, title.length() - 1);
			if (title.equals(nameToIgnore))
				continue;
			if (name.equals(title))
				return true;
		}
		return false;
	}

	/**
	 * Creates a new empty LibraryTreePanel.
	 * 
	 * @return the library tree panel
	 */
	protected LibraryTreePanel createLibraryTreePanel() {
		LibraryTreePanel treePanel = new LibraryTreePanel(this);
		treePanel.addPropertyChangeListener(treePanelListener);
		return treePanel;
	}

	/**
	 * Shows the about dialog.
	 */
	protected void showAboutDialog() {
		String date = OSPRuntime.getLaunchJarBuildDate();
		if ("".equals(date))
			date = OSPRuntime.RELEASE_DATE;

		String aboutString = ToolsRes.getString("LibraryBrowser.Version") + " " + OSPRuntime.VERSION + "\nRelease date " //$NON-NLS-3$
				+ date + "\n" //$NON-NLS-1$ //$NON-NLS-3$
				+ "Open Source Physics\n" //$NON-NLS-1$
				+ "www.opensourcephysics.org"; //$NON-NLS-1$
		JOptionPane.showMessageDialog(this, aboutString, ToolsRes.getString("Dialog.About.Title") + " " //$NON-NLS-1$ //$NON-NLS-2$
				+ ToolsRes.getString("LibraryBrowser.Title"), //$NON-NLS-1$
				JOptionPane.INFORMATION_MESSAGE);
	}

	public void setFireHelpEvent(boolean b) {
		fireHelpEvent = b;
	}

	/**
	 * Returns html code that describes this browser. This is displayed when no
	 * LibraryTreePanel is loaded.
	 * 
	 * @return the html code
	 */
	private static String getAboutLibraryBrowserText() {
		String path = "/org/opensourcephysics/resources/tools/images/compadre_banner.jpg"; //$NON-NLS-1$
		Resource res = ResourceLoader.getResource(path);
		return (res == null ? ""
				: "<p align=\"center\"><img style=\"max-width:100%;height:auto\" src=\"" + res.getURL() + "\"></p>")
				+ "<div style=\"font-family:'Verdana';container-type:inline-size\"><h1 align=\"center\" style=\"font-size:min(2em,4cqw);white-space:nowrap\">Open Source Physics Library Browser</h1>"
				+ "<p>Use the OSP Library Browser to browse online collections of Tracker projects, EJS simulations and other learning resources.</p><ul> <li>Open a collection by choosing from the Collections menu or entering a URL directly in the toolbar as with a web browser.</li>"
				+ "<li>Collections are organized and displayed in a tree. Each tree node is a resource or sub-collection. Click a node to learn about the resource or double-click to download and/or open it in Tracker, EJS, DataTool or your web browser.</li>"
				+ "<li>To build your own collection choose File|New Collection. Add your own resources or copy and paste from other collections. Collections are saved as xml documents that contain references to the actual resource files. For more information, choose Help.</li>"
				+ "</ul><p><strong>ComPADRE</strong> is a network of online resource collections and community web sites supporting physics education with content, tools, and expert advice. Open a ComPADRE collection by choosing from the Collections|ComPADRE Library menu."
				+ "  You can help build the ComPADRE collection by reviewing resources, participating in discussions, and adding your own OSP resources. For more information, see <a href=\"https://www.compadre.org/osp/\">http://www.compadre.org/osp/</a>. "
				+ "To recommend a resource for ComPADRE, visit <em>Suggest a Resource</em> at <a href=\"https://www.compadre.org/osp/items/suggest.cfm\">http://www.compadre.org/osp/items/suggest.cfm</a>. Contact Wolfgang Christian, the OSP Collection editor, for more information.</p>"
				+ "</div>";
	}

//______________________________ inner classes _________________________________

	protected boolean processTabIconClicked(String title, boolean primaryOnly) {
		int i = getTabIndexFromTitle(title);
		if (i >= 0 && tabbedPane.getSelectedIndex() != i)
			tabbedPane.setSelectedIndex(i);
		int index = getTabIndexFromTitle(title);
		if (index < 0) {
			return false;
		}
		LibraryTreePanel treePanel = getTreePanel(index);
		String path = LibraryComPADRE.getCollectionPath(treePanel.pathToRoot, primaryOnly);
		workerManager.startTabLoading(path, index, null, null);
		return true;
	}

	/**
	 * A class to display and handle actions for a ComPADRE tab title.
	 */
	class TabTitle extends JPanel {
		protected JLabel titleLabel, iconLabel;
		protected Icon normalIcon, boldIcon;

		TabTitle(Icon lightIcon, Icon heavyIcon) {
			super(new BorderLayout());
			this.setOpaque(false);
			titleLabel = new JLabel();
			iconLabel = new JLabel();
			iconLabel.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0));
			iconLabel.addMouseListener(new MouseAdapter() {
				@Override
				public void mouseClicked(MouseEvent e) {
					doMouseClicked();
				}

				@Override
				public void mouseEntered(MouseEvent e) {
					iconLabel.setIcon(boldIcon);
				}

				@Override
				public void mouseExited(MouseEvent e) {
					iconLabel.setIcon(normalIcon);
				}
			});
			add(titleLabel, BorderLayout.WEST);
			add(iconLabel, BorderLayout.EAST);
			setIcons(lightIcon, heavyIcon);
		}

		protected void doMouseClicked() {
			boolean primaryOnly = (normalIcon == contractIcon);
			if (processTabIconClicked(titleLabel.getText(), primaryOnly)) {
				setIcons(primaryOnly ? expandIcon : contractIcon, primaryOnly ? heavyExpandIcon : heavyContractIcon);
				iconLabel.setToolTipText(primaryOnly ? ToolsRes.getString("LibraryBrowser.Tooltip.Expand") : //$NON-NLS-1$
						ToolsRes.getString("LibraryBrowser.Tooltip.Contract")); //$NON-NLS-1$
			}
		}

		void setTitle(String title) {
			titleLabel.setText(title);
		}

		void setIcons(Icon lightIcon, Icon heavyIcon) {
			normalIcon = lightIcon;
			boldIcon = heavyIcon;
			iconLabel.setIcon(normalIcon);
		}

		void refreshFontSize() {
			FontSizer.setFont(titleLabel);
		}
	}

	public void loadMyLocalLibrary() {
		System.err.println("LB loadMyLibrary");
		library.load(history.libraryPath);
		history.localLibraryLoaded = true;
		history.setOSPFileChooserDir();
		// add previously open tabs that are available
		// but NOT when refreshing DL search data (non-null metadataLoaderListener)
		String[] paths = history.getOpenTabPaths();
		if (paths != null && !history.haveMetadataLoaderListener) {
			ArrayList<String> unopenedTabs = new ArrayList<String>();
			ArrayList<String> openedTabs = new ArrayList<String>();
			for (String path : paths) {
				// is path already open?
				int k = getTabIndexFromPath(path);
				if (k > -1 || openedTabs.contains(path)) {
					continue;
				}
				// first check cache
				File cachedFile = ResourceLoader.getSearchCacheFile(path); //
				if (cachedFile.exists()) {
					addTabAndExecute(path, null, null);
					openedTabs.add(path);
				} else {
					unopenedTabs.add(path);
				}
			}
			if (!unopenedTabs.isEmpty()) {
				paths = unopenedTabs.toArray(new String[unopenedTabs.size()]);
				unopenedTabs.clear();
				for (String path : paths) {
					// check for local resource
					Resource res = ResourceLoader.getResource(path);
					if (res != null && !ResourceLoader.isHTTP(path)) {
						addTabAndExecute(path, null, null);
					} else {
						unopenedTabs.add(path);
					}
				}
			}
			boolean done = unopenedTabs.isEmpty();
			// save web-based tabs for done() method
			history.setOpenTabPaths(done ? null : unopenedTabs.toArray(new String[unopenedTabs.size()]));
		}
	}

	public void warnNotLoaded(String path) {
		String s = ToolsRes.getString("LibraryBrowser.Dialog.CollectionNotFound.Message") + ":\n" + path; //$NON-NLS-1$
		System.out.println("WARN - LibraryBrowser " + s);
	}

	/**
	 * Returns true if connected to the web OR if JavaScript.
	 * 
	 * @return true if web connected
	 */
	protected boolean isWebConnected(boolean[] isDialogShown) {
		if (!checkedWebConnection) { // checkedWebConnection == OSPRuntime.isJS by default
			// Java only
			checkedWebConnection = true;
			webConnected = ResourceLoader.isWebConnected(); // can block for 1 second
			if (!webConnected) {
				if (isDialogShown != null)
					isDialogShown[0] = true;
				if (ResourceLoader.showWebConnectionDialog() == ResourceLoader.WEB_CONNECTION_RETRY) {
					checkedWebConnection = false;
					ResourceLoader.clearWebTest();
					return isWebConnected(isDialogShown);
				}
			}
//		JOptionPane.showMessageDialog(null, ToolsRes.getString("LibraryBrowser.Dialog.ServerUnavailable.Message"), //$NON-NLS-1$
//		ToolsRes.getString("LibraryBrowser.Dialog.ServerUnavailable.Title"), //$NON-NLS-1$
//		JOptionPane.WARNING_MESSAGE);
		}
		// webConnected == OSPRuntime.isJS by default
		return webConnected;
	}

	/**
	 * Returns the redirect URL path, if any, of an HTML page.
	 * 
	 * @param code the HTML code
	 * @return the redirect path
	 */
	protected static String getRedirectFromHTMLCode(String code) {
		if (code == null)
			return null;
		String[] parts = code.split("<!--"); //$NON-NLS-1$
		if (parts.length > 1) {
			for (int i = 1; i < parts.length; i++) {
				if (parts[i].trim().startsWith("redirect:")) { //$NON-NLS-1$
					String[] subparts = parts[i].split("-->"); //$NON-NLS-1$
					return subparts.length > 1 ? subparts[0].substring(9).trim() : null;
				}
			}
		}
		return null;
	}

	/**
	 * Returns the metadata, if any, defined in HTML code
	 * 
	 * @param htmlCode the HTML code
	 * @return a list of String[] {name, value}
	 */
	public static ArrayList<String[]> getMetadataFromHTML(String htmlCode) {
		ArrayList<String[]> results = new ArrayList<>();
		if (htmlCode == null)
			return results;
		String[] parts = htmlCode.split("<meta name=\""); //$NON-NLS-1$
		for (int i = 1; i < parts.length; i++) { // ignore parts[0]
			// parse metadata and add to array
			int n = parts[i].indexOf("\">"); //$NON-NLS-1$
			if (n > -1) {
				parts[i] = parts[i].substring(0, n);
				String divider = "\" content=\""; //$NON-NLS-1$
				String[] subparts = parts[i].split(divider);
				if (subparts.length > 1) {
					String name = subparts[0];
					String value = subparts[1];
					results.add(new String[] { name, value });
				}
			}
		}
		return results;
	}

	/**
	 * 
	 * JavaScript only
	 * 
	 * Adds a listener to be notified whenever a LibraryTreePanel.MetadataLoader
	 * finishes. This is used only for refreshing metadata for Tracker JS.
	 * 
	 * 
	 * @param listener will be LibraryJSSearchRefresher
	 */
	void setMetadataLoaderListener(PropertyChangeListener listener) {
		history.webMetadataLoaderListener = listener;
	}

	void fireTreePanelPropertyChange(String pathToRoot, File cacheFile) {
		if (history.webMetadataLoaderListener != null) {
			history.webMetadataLoaderListener
					.propertyChange(new PropertyChangeEvent(this, "cacheFile", null, cacheFile));
		}
	}

	/**
	 * Gets the path to the local OSP folder.
	 * 
	 * @return the path
	 */
	protected static String getOSPPath() {
		/** @j2sIgnore */
		{
			if (ospPath == null) {
				String userHome = OSPRuntime.getUserHome().replace('\\', '/');
				String ospFolder = OSPRuntime.isWindows() ? WINDOWS_OSP_DIRECTORY : OSP_DIRECTORY;
				ospPath = userHome + ospFolder;
				// if OSP folder doesn't exist in user home, then use
				// default OSPRuntime search directory
				if (!new File(ospPath).exists()) {
					ArrayList<String> dirs = OSPRuntime.getDefaultSearchPaths();
					ospPath = XML.forwardSlash(dirs.get(0));
				}
				if (!ospPath.endsWith("/")) { //$NON-NLS-1$
					ospPath += "/"; //$NON-NLS-1$
				}
			}
		}
		return ospPath;
	}

	static void clearCache() {
		ResourceLoader.clearOSPCache(null, false);
		LibraryTreePanel.clearMaps();
	}

	/**
	 * A FileFilter that accepts trk, pdf, html, trz and zip (if trk found inside)
	 * files with names that do NOT start with underscore. Also accepts all
	 * supported video files.
	 */
	static class TrackerDLFilter implements FileFilter {

		public boolean acceptPath(String path) {
			String name = XML.getName(path);
			if (name.startsWith("_")) //$NON-NLS-1$
				return false;
			if (name.indexOf("TrackerSet=") >= 0)
				return true;
			String ext = ("" + XML.getExtension(name)).toLowerCase();
			switch (ext) {
			case "xml":
				return false;
			case "zip": //$NON-NLS-1$
				// This is a massive test just to find out if we might have an appropriate file
				// It is used, for example, to see if a control could be NOT an XML file.
				if (ResourceLoader.isHTTP(path)) {
					return true;
				}
				Map<String, ZipEntry> files = ResourceLoader.getZipContents(path, true);
				for (String next : files.keySet()) {
					if (next.toLowerCase().endsWith(".trk")) //$NON-NLS-1$
						return true;
				}
				return false;
			case "htm": //$NON-NLS-1$
			case "html": //$NON-NLS-1$
			case "trk": //$NON-NLS-1$
			case "pdf": //$NON-NLS-1$
			case "trz": //$NON-NLS-1$
				return true;
			default:
				for (String next : VideoIO.getVideoExtensions()) {
					if (ext.equals(next.toLowerCase()))
						return true;
				}
				return false;
			}
		}

		@Override
		public boolean accept(File file) {
			return (file == null || file.isDirectory() ? false : acceptPath(file.toString()));
		}

	}

	/**
	 * A FileFilter that accepts only directories with names that do NOT start with
	 * underscore.
	 */
	static class DirectoryFilter implements FileFilter {
		@Override
		public boolean accept(File file) {
			if (file.getName().startsWith("_")) //$NON-NLS-1$
				return false;
			return file.isDirectory();
		}
	}

	/**
	 * A FileFilter that accepts html files with names that do NOT start with
	 * underscore.
	 */
	static class HTMLFilter implements FileFilter {
		@Override
		public boolean accept(File file) {
			if (file == null || file.isDirectory())
				return false;
			String name = file.getName();
			if (name.startsWith("_")) //$NON-NLS-1$
				return false;
			String ext = XML.getExtension(name);
			if (ext == null)
				return false;
			if (ext.toLowerCase().startsWith("htm")) //$NON-NLS-1$
				return true;
			return false;
		}
	}

	/**
	 * A FileFilter that accepts xml files and directories.
	 */
	static class XMLFilter implements FileFilter {
		@Override
		public boolean accept(File file) {
			if (file == null)
				return false;
			if (file.isDirectory())
				return true;
			String ext = XML.getExtension(file.getName());
			if (ext == null)
				return false;
			if (ext.toLowerCase().equals("xml")) //$NON-NLS-1$
				return true;
			return false;
		}
	}

	/**
	 * A filechooser FileFilter that accepts files and folders.
	 */
	static class FilesAndFoldersFilter extends javax.swing.filechooser.FileFilter {
		// accept all directories and files.
		@Override
		public boolean accept(File f) {
			return f != null;
		}

		// the description of this filter
		@Override
		public String getDescription() {
			return ToolsRes.getString("LibraryBrowser.FilesAndFoldersFilter.Description"); //$NON-NLS-1$
		}

	}

	public class FileDropHandler extends TransferHandler {

		@Override
		public boolean canImport(TransferHandler.TransferSupport support) {
			return true;
		}

		@Override
		public boolean importData(TransferHandler.TransferSupport support) {
			List<File> fileList = getFileList(support.getTransferable());
			try {
				if (fileList != null) {
					File f = fileList.get(0);
					if (f.getName().toLowerCase().endsWith(".xml")) {
						open(f.getAbsolutePath());
					}
					return true;
				}
			} catch (Exception e) {
				// ignore
			}
			return false;
		}

		@SuppressWarnings("unchecked")
		private List<File> getFileList(Transferable t) {
			try {
				return (List<File>) t.getTransferData(DataFlavor.javaFileListFlavor);
			} catch (Exception e) {
				return null;
			}
		}

	}

	protected TreeMap<String, String> getSearchPathMap() {
		workerManager.loadSearchPathMap();
		return searchPathMap;
	}

	protected void resetSearchMap() {
		isSearchMapLoaded = false;
	}

	public void notifyLoadingRecord(String message) {
		setMessage(message, Color.YELLOW);
		setComandButtonEnabled(false);
	}

	public void setCommandFieldForNode(LibraryTreeNode node, String path, boolean isCollection) {
		// if not the root, check to see if resource is available
		setCommandFieldText(path);
		boolean available = node.isRoot();
		if (path == null || available) {
			setCommandField(path, node.isRoot(), available);
		} else {
			workerManager.setCommandAsync(node, path, isCollection, new Consumer<Object>() {

				@Override
				public void accept(Object available) {
					setCommandField(path, node.isRoot(), ((Boolean) available).booleanValue());
				}

			});
		}
	}


	/**
	 * Collecting all the SwingWorkers here. These include:
	 * 
	 * LibraryInitializationWorker - for faster start-up
	 * 
	 * LibrarySearchWorker - handles all asynchronous searching tasks
	 * 
	 * LibraryTabWorker - asynchronously loads the browser tabs
	 * 
	 * LibraryWebWorker - handles a variety of selection options that require web interactions
	 * 
	 * @author Bob Hanson
	 *
	 */
	private class LibraryWorkerManager {

		private void startLibararyLoader() {
			new LibraryInitializationWorker().execute();
		}

		private void startSearch(String searchTerm) {
			new LibrarySearchWorker(searchTerm).execute();
		}

		private void startTabLoading(String path, int index, List<String> treePath, PropertyChangeListener listener) {
			System.err.println("LB start tab worker " + treePath + " " + path);
			new LibraryTabWorker(path, index, treePath, listener).execute();
		}

		public void setCommandAsync(LibraryTreeNode node, String path, boolean isCollection,
				Consumer<Object> setAvailable) {
			new LibraryWebWorker(node, path, isCollection, setAvailable).execute();
		}

		public void processTargetSelectionAsyc(LibraryResource record, Object hint) {
			new LibraryWebWorker(record, hint).execute();
		}

		public void loadResourceAsync(String pathToRoot, Consumer<Object> resourceRefresher) {
			new LibraryWebWorker(pathToRoot, resourceRefresher).execute();
		}

		private class LibraryWebWorker extends OSPRuntime.OSPWorker<Void, Void> {

			private String path;
			private LibraryTreeNode node;
			private Consumer<Object> consumer;
			private boolean isCollection;
			private boolean available;
			private LibraryResource resource;
			private String type;
			private Object hint;

			public LibraryWebWorker(LibraryResource record, Object hint) {
				this.type = "openRecord";
				this.resource = record;
				this.hint = hint;
			}

			public LibraryWebWorker(String pathToRoot, Consumer<Object> resourceRefresher) {
				type = "loadResource";
				this.path = pathToRoot;
				this.consumer = resourceRefresher;
			}

			public LibraryWebWorker(LibraryTreeNode node, String path, boolean isCollection,
					Consumer<Object> setAvailable) {
				type = "isAvailable";
				this.node = node;
				this.path = path;
				this.isCollection = isCollection;
				this.consumer = setAvailable;
			}

			@Override
			public Void doInBackground() {
				setMyThread(true);
				switch (type) {
				case "openRecord":
					processTargetSelectionPvt(resource, hint);
					break;
				case "loadResource":
					// refresh only
					resource = loadResourcePvt(path);
					break;
				case "isAvailable":
					available = checkResourceAvailableAsycWorker(node, path, isCollection);
					break;
				}
				return null;
			}

			@Override
			protected void done() {
				setMyThread(false);
				switch (type) {
				case "openRecord":
					break;
				case "loadResource":
					consumer.accept(resource);
					break;
				case "isAvailable":
					consumer.accept(Boolean.valueOf(available));
					break;
				}
			}
			
			private void processTargetSelectionPvt(LibraryResource record, Object hint) {
				if (record == null)
					return;
				String target = record.getAbsoluteTarget();
				String uriPath = ResourceLoader.getURIPath(target);
				// check for missing web targets
				if (ResourceLoader.isHTTP(uriPath) && !ResourceLoader.isURLAvailable(uriPath)) {
					new AsyncDialog().showMessageDialog(frame,
							ToolsRes.getString("LibraryBrowser.Dialog.NoResources.File") + " \"" + XML.getName(target) + "\" "
									+ ToolsRes.getString("LibraryBrowser.Dialog.NoResources.Message"),
							ToolsRes.getString("LibraryBrowser.Dialog.NoResources.Title"), JOptionPane.WARNING_MESSAGE, (e) -> {
							});
					return;
				}

				String ext = (target == null ? "" : target.substring(target.indexOf('.') + 1).toLowerCase());
				if (target != null) {
					switch (ext) {
					default:
						if (!LibraryResource.URL_TYPE.equals(record.getType()))
							break;
						//$FALL-THROUGH$
					case "pdf":
					case "html":
					case "htm":
						setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
						OSPDesktop.displayURL(uriPath);
						if (OSPRuntime.isJS)
							setVisible(false);
						setCursor(Cursor.getDefaultCursor());
						return;
					case "xml":
						if (record instanceof LibraryCollection)
							open(target);
						break;
					}
				}
				// fire the event to TFrame and other listeners
				String rtype = record.getType();
				if (rtype.equals(LibraryResource.UNKNOWN_TYPE)) {
					rtype = LibraryResource.getTypeFromPath(target, null);
				}
				if (getPropertyChangeListeners(PROPERTY_LIBRARY_TARGET).length > 0) {
					switch (rtype) {
					case LibraryResource.EJS_TYPE:
					case LibraryResource.URL_TYPE:
					case LibraryResource.COLLECTION_TYPE:
						break;
					default:
						LibraryBrowser.this.firePropertyChange(PROPERTY_LIBRARY_TARGET, hint, record); // $NON-NLS-1$
						break;
					}
				} else {
					// no listeners, so this is a stand-alone library browser
					String encodedUrl = null;
					switch (rtype) {
					case LibraryResource.TRACKER_TYPE:
					case LibraryResource.VIDEO_TYPE:
					case LibraryResource.IMAGE_TYPE:
						startupTracker(target);
						break;
					case LibraryResource.EJS_TYPE:
						if (target == null)
							break;
						String tar = target;
						String name = "&name=" + record.getName();
						int n = target.indexOf("&name=");
						if (n > 0) {
							name = target.substring(n);
							tar = target.substring(0, n);
						}
						encodedUrl = WEB_EJS + OSPRuntime.encodeURIComponent(tar + name);
						break;
					case LibraryResource.DATA_TYPE:
						encodedUrl = DATATOOL_ONLINE + OSPRuntime.encodeURIComponent(target);
						break;
					case LibraryResource.URL_TYPE:
						encodedUrl = DATATOOL_ONLINE + OSPRuntime.encodeURIComponent(target);
						break;
					}
					if (encodedUrl != null)
						OSPDesktop.displayURL(encodedUrl);
				}

				// if loading a local file from the recent collection, move the record to top
				// (most recent)
				if (hint == HINT_LOAD_RESOURCE) {
					checkLoadLocalResourcePvt(record);
				}
			}

			/**
			 * Check to see if a targeted selection is a local TRZ file.
			 * 
			 * @param record
			 */
			private void checkLoadLocalResourcePvt(LibraryResource record) {
				String recentCollectionPath = getOSPPath() + RECENT_COLLECTION_NAME;
				String lctarget = record.getAbsoluteTarget().toLowerCase();
				int index = getTabIndexFromPath(recentCollectionPath);
				if (index < 0 || ResourceLoader.isHTTP(lctarget) || !ResourceLoader.isJarZipTrz(lctarget, false))
					return;
				LibraryCollection collection = getRecentCollection();
				LibraryResource child = loadResourcePvt(record.getAbsoluteTarget());
				if (child == null)
					return;
				// does collection already have resource with same target?
				ArrayList<LibraryResource> resArray = collection.getResources();
				String childTarget = child.getAbsoluteTarget();
				LibraryResource out = null;
				for (LibraryResource r : resArray) {
					if (r.getAbsoluteTarget().equals(childTarget)) {
						out = r;
						break;
					}
				}
				if (out != null)
					collection.removeResource(out);
				collection.insertResource(child, 0);

				// name child before getting tree path??
				String prevName = child.getName();
				List<String> treePath = child.getTreePath(null);
				child.setName(prevName);
				getTreePanel(index).loadLocalCollectionMetadata(collection, treePath);
			}


		}

		/**
		 * A SwingWorker class to load the Library at startup.
		 */
		class LibraryInitializationWorker extends OSPRuntime.OSPWorker<Library, Object> {

			@Override
			public Library doInBackground() {
				setMyThread(true);
				if (history.libraryPath == null)
					return library;
				Runnable webChecker = new Runnable() {
					@Override
					public void run() {
						System.err.println("LB webChecker");

						boolean[] isDialogShown = new boolean[] { false };
						if (!isWebConnected(isDialogShown)) {
							if (!isDialogShown[0] && ResourceLoader
									.showWebConnectionDialog() == ResourceLoader.WEB_CONNECTION_RETRY) {
								checkedWebConnection = false;
								ResourceLoader.clearWebTest();
								run();
							}
						}
					}
				};
				if (!ResourceLoader.isHTTP(history.libraryPath)) {
					// load library
					loadMyLocalLibrary();
					webChecker.run();
				} else {
					webChecker.run(); // check web connection first
					if (isWebConnected(null)) {
						library.load(history.libraryPath);
					}
				}
				return library;
			}

			@Override
			protected void done() {
				try {
					// add previously open tabs not available for loading in doInBackground method
					// but NOT when refreshing DL search data (non-null metadataLoaderListener)
					String[] paths = history.getOpenTabPaths();
					if (!history.haveMetadataLoaderListener && paths != null) {
						for (String path : paths) {
							boolean available = isWebConnected(null) && ResourceLoader.isHTTP(path);
							if (available) {
								addTabAndExecute(path, null, null);
							}
						}
					}
				} catch (Exception ignore) {
				}
				refreshCollectionsMenu();
				refreshRecentMenu();
				setMyThread(false);
			}
		}

		private class LibrarySearchWorker extends OSPRuntime.OSPWorker<LibraryTreeNode, Object> {
			private String searchTerm;
//    		private boolean useRPN = true;
			private boolean doLog;

//    		// static constants
//    		private final static String AND = " AND "; //$NON-NLS-1$
//    		private final static String OR = " OR "; //$NON-NLS-1$
//    		private final static String OPENING = "("; //$NON-NLS-1$
//    		private final static String CLOSING = ")"; //$NON-NLS-1$
//

			public LibrarySearchWorker(String searchTerm) {
				this.searchTerm = searchTerm;
			}

			@Override
			public LibraryTreeNode doInBackground() {
				setMyThread(true);
				return searchFor(searchTerm.trim(), getSearchTargets());
			}

			@Override
			protected void done() {
				try {
					searchDone(searchTerm, get());
				} catch (Exception e) {
					OSPRuntime.beep("LibraryBrowser.Searcher failed " + e.getMessage());
				}
				setMyThread(false);
			}

			private ArrayList<RPNToken> rpnTokens;

			/**
			 * Searches a set of LibraryResources for resources matching a search phrase.
			 * 
			 * @param searchPhrase  the phrase to match
			 * @param searchTargets a set of LibraryResources to search
			 * @return a LibraryTreeNode with the search results, or null if no matches
			 *         found
			 */
			protected LibraryTreeNode searchFor(String searchPhrase, Set<LibraryResource> searchTargets) {

				if (searchPhrase == null || searchPhrase.trim().equals("")) //$NON-NLS-1$
					return null;

				doLog = (OSPLog.getLevelValue() <= Level.FINER.intValue());
				Set<LibraryResource> found = new HashSet<>();
//    			if (useRPN) {
				// rpnTokens are now set
				RPN rpn = new RPN();
				String err = rpn.parse(searchPhrase);
				if (err != null) {
					System.err.println(err);
					return null;
				}
//    			}
				for (LibraryResource target : searchTargets) {
					if (target == null)
						continue;
					if (target instanceof LibraryCollection) {
						Set<LibraryResource> set = searchCollectionFor(searchPhrase, (LibraryCollection) target);
						if (set == null) {
							// there was an error
							return null;
						}
						for (LibraryResource next : set) {
							next.collectionPath = target.collectionPath;
						}
						found.addAll(set);
					} else {
						searchAddResource(searchPhrase, target, found);
					}
				}
				Iterator<LibraryResource> it = found.iterator();
				while (it.hasNext()) {
					LibraryResource next = it.next();
					if (!next.hasSelectedResources(found)) {
						it.remove();
					}
				}
				if (found.isEmpty())
					return null;
				TreeSet<LibraryResource> ordered = new TreeSet<>(found);
				LibraryTreePanel treePanel = getSearchResultsTreePanel();
				treePanel.setShowInfoEnabled(false);
				LibraryTreeNode resultsNode = treePanel
						.addOrReplaceCollectionByName("'" + searchPhrase.toLowerCase() + "' (" + found.size() + ")");
				// add ComPADRE results first
				for (LibraryResource next : ordered) {
					if (!next.collectionPath.contains("compadre.org"))
						continue;
					treePanel.addCollectionResourceSearchResultClone(next, resultsNode, found);
				}
				// add non-ComPADRE results
				for (LibraryResource next : ordered) {
					if (next.collectionPath.contains("compadre.org"))
						continue;
					treePanel.addCollectionResourceSearchResultClone(next, resultsNode, found);
				}
				if (resultsNode.getChildCount() > 0)
					treePanel.scrollToPath(((LibraryTreeNode) resultsNode.getLastChild()).getTreePath(), false);
				treePanel.setChanged(false);
				FontSizer.setFonts(treePanel);
				treePanel.setSelectedNode(resultsNode);
				rpnTokens = null;
				return resultsNode;
			}

			private boolean searchAddResource(String text, LibraryResource target, Set<LibraryResource> found) {
				String toMatch = text.toLowerCase();
				// search node name
				if (target.getName().toLowerCase().contains(toMatch)) {
					found.add(target);
					return true;
				}
				if (target.displayName != null && target.displayName.toLowerCase().contains(toMatch)) {
					found.add(target);
					return true;
				}
				// search node type
				if (target.getType().toLowerCase().contains(toMatch)) {
					found.add(target);
					return true;
				}
				// search metadata
				Set<Metadata> metadata = target.getMetadata();
				if (metadata != null) {
					for (Metadata next : metadata) {
						if (next.getData()[1].toLowerCase().contains(toMatch)) {
							found.add(target);
							return true;
						}
					}
				}
				return false;
			}

			/**
			 * Searches a LibraryCollection for matches to a search phrase.
			 *
			 * @param searchPhrase the phrase
			 * @param collection   the LibraryResource
			 * @param justOne      TODO
			 * @return a List of String[] {where match was found, value in which match was
			 *         found}, or null if no match found
			 */
			protected Set<LibraryResource> searchCollectionFor(String searchPhrase, LibraryCollection collection) {
				// deal with logic
//    			if (rpnTokens == null)
//    				return processANDOR(searchPhrase, collection, justOne);
				return new RPN().process(rpnTokens, collection);
			}

			class RPNToken {
				private String value;
				private int mode;
				private int pt;

				RPNToken(int mode, String value, int pt) {
					this.mode = mode;
					this.value = value;
					this.pt = pt;
				}

				@Override
				public String toString() {
					return "[RPNToken " + mode + ":" + value + "]";
				}
			}

			/**
			 * Reverse Polish Notation processor
			 * 
			 * allows "xxxx", NOT, &,|,!
			 * 
			 * also does a syntax check prior to actual searching, returning null if there
			 * is a syntax error
			 * 
			 * @author hanso
			 *
			 */
			class RPN {
				/**
				 * the operand stack; must be length 1 for successful exit
				 */
				private Stack<Set<LibraryResource>> xStack = new Stack<>();
				/**
				 * the operator stack; must be empty for successful exit
				 */
				private Stack<String> oStack = new Stack<>();
				private final static int MODE_XO = 0;
				private final static int MODE_X = 1;
				private final static int MODE_O = 2;
				private final static String opEND = "0-END";
				private final static String opOR = "2-|";
				private final static String opAND = "3-&";
				private final static String opNOT = "4-!";
				private final static String opLPAREN = "5-(";
				private final static String opRPAREN = "6-)";
				private final static String operators = "(|&!)";
				private final static String opReplacements = "O|A&N!";
				private final static char NOOP = '\0';
				private int mode = MODE_XO;
				private int stringPt;
				private int parenCount = 0;
				private LibraryCollection collection;
				private Set<LibraryResource> all;

				protected RPN() {
				}

				private String parse(String search) {
					ArrayList<RPNToken> tokens = rpnTokens = new ArrayList<>();
					char op = NOOP;
					int pt2;
					boolean inQuotes = false;
					boolean inString = false;
					boolean spaceTerminated = false;
					mode = MODE_X;
					String searchUC = search.toUpperCase();
					for (int n = search.length(), pt = 0; pt < n; pt++) {
						char c = (op == '\0' ? search.charAt(pt) : op);
						if (inQuotes) {
							if (c != '"')
								continue;
							String text = search.substring(stringPt, pt);
							tokens.add(new RPNToken(MODE_X, text, -1));
							mode = MODE_O;
							pt++;
							inQuotes = false;
							spaceTerminated = false;
							continue;
						} else if (c == '"') {
							if (mode != MODE_X) {
								return "Search term error " + search.substring(0, pt + 1);
							}
							inQuotes = true;
							stringPt = pt + 1;
							continue;
						}
						// not in quotes
						boolean isOp = (operators.indexOf(c) >= 0);
						if (isOp) {
							spaceTerminated = false;
							op = NOOP;
							switch (mode) {
							case MODE_X:
								if (c == '|' || c == '&' || c == ')') {
									// & & or & )
									return "Search term error " + search.substring(0, pt + 1);
								}
								break;
							case MODE_O:
								// xxxx ! or xxxx (
								if (c == '!') {
									tokens.add(new RPNToken(MODE_O, opAND, -1));
								} else if (c == '(') {
									return "Search term error " + search.substring(0, pt + 1);
								}
								break;
							}
							mode = MODE_X;
							String strOp = null;
							switch (c) {
							case '&':
								strOp = opAND;
								break;
							case '|':
								strOp = opOR;
								break;
							case '!':
								strOp = opNOT;
								break;
							case '(':
								parenCount++;
								strOp = opLPAREN;
								break;
							case ')':
								if (--parenCount < 0) {
									return "Search term mismatched () " + search.substring(0, pt + 1);
								}
								strOp = opRPAREN;
								mode = MODE_O;
								break;
							}
							if (strOp != null)
								tokens.add(new RPNToken(MODE_O, strOp, -1));
						} else {
							// not an operator
							if (inString) {
								spaceTerminated = (c == ' ');
								if (spaceTerminated || pt + 1 == n || ((c = search.charAt(pt + 1)) == ')')) {
									String text = search.substring(stringPt, (c == ' ' ? pt : pt + 1));
									tokens.add(new RPNToken(MODE_X, text, (spaceTerminated ? stringPt : -1)));
									inString = false;
									mode = MODE_O;
								}
							} else {
								// maybe still an operator
								switch (c) {
								case 'a':
								case 'A':
									c = 'A';
									pt2 = checkOp(searchUC, pt, "AND", 3, n);
									break;
								case 'n':
								case 'N':
									c = 'N';
									pt2 = checkOp(searchUC, pt, "NOT", 3, n);
									break;
								case 'o':
								case 'O':
									c = 'O';
									pt2 = checkOp(searchUC, pt, "OR", 2, n);
									break;
								default:
									pt2 = -1;
									break;
								}
								if (pt2 > 0) {
									// predefine op
									op = opReplacements.charAt(opReplacements.indexOf(c) + 1);
									// point to penultimate char of AND OR NOT
									pt = pt2 - 2;
								} else if (c != ' ') {
									int nt = tokens.size() - 1;
									if (spaceTerminated && nt >= 0) {
										RPNToken t = tokens.get(nt);
										if (t.mode == MODE_X && t.pt >= 0) {
											stringPt = t.pt;
											tokens.remove(nt);
										}
									} else {
										stringPt = pt;
									}
									inString = true;
								}
							}
						}
					}
					if (inQuotes) {
						// x AND "
						return "Search term mismatched \" " + search;
					}
					if (parenCount != 0) {
						// x AND "... or x (...
						return "Search term mismatched () " + search;
					}
					tokens.add(new RPNToken(MODE_O, opEND, -1));
					System.err.println("LB RPN " + tokens);
					return null;
				}

				private Set<LibraryResource> process(ArrayList<RPNToken> rpnTokens, LibraryCollection collection) {
					this.collection = collection;
					for (int n = rpnTokens.size(), i = 0; i < n; i++) {
						RPNToken t = rpnTokens.get(i);
						switch (t.mode) {
						case MODE_X:
							Set<LibraryResource> result = searchCollectionText(t.value, collection);
							xStack.push(result);
							break;
						case MODE_O:
							if (!doOrPushOp(t.value)) {
								// here we are checking for proper sequence of operands and operations
								return null;
							}
							break;
						}
					}
					return xStack.pop();
				}

				private void pushOp(String op) {
					oStack.push(op);
				}

				private boolean doOrPushOp(String op) {
					// char defines precedence. | < & < !
					String lastOp = null;
					while (true) {
						if (op == opLPAREN || oStack.isEmpty()) {
							break;
						}
						lastOp = oStack.peek();
						if (lastOp == opLPAREN && op != opRPAREN)
							break;
						char clast = lastOp.charAt(0);
						char c = op.charAt(0);
						if (clast > c) {
							if (!doOp(oStack.pop()))
								return false;
							continue;
						}
						break;
					}
					if (op == opEND) {
						return doOp(op);
					}
					pushOp(op);
					return true;
				}

				@SuppressWarnings("unused")
				private void showStacks() {
					System.out.println("x: " + xStack);
					System.out.println("o: " + oStack);
				}

				private boolean doOp(String op) {
					// System.out.println("doOp " + op);
					// showStacks();
					Set<LibraryResource> x;
					switch (op) {
					case opEND:
						while (oStack.size() > 0) {
							if (!doOrPushOp(oStack.pop()))
								return false;
						}
						if (xStack.size() != 1)
							return false;
						break;
					case opAND:
						if (xStack.size() < 2)
							return false;
						x = xStack.pop();
						if (xStack.peek().size() > 0)
							xStack.peek().retainAll(x);
						break;
					case opOR:
						if (xStack.size() < 2)
							return false;
						x = xStack.pop();
						xStack.peek().addAll(x);
						break;
					case opNOT:
						if (xStack.size() < 1)
							return false;
						if (all == null) {
							all = new TreeSet<>();
							addWithAllChildren(collection, all);
						}
						x = xStack.pop();
						Set<LibraryResource> x1 = new TreeSet<>(all);
						x1.removeAll(x);
						xStack.push(x1);
						break;
					case opRPAREN:
						while (oStack.size() > 0) {
							op = oStack.pop();
							if (op == opLPAREN) {
								break;
							}
							if (!doOp(op))
								return false;
						}
						break;
					}
					return true;
				}

				private int checkOp(String search, int pt, String op, int nchar, int len) {
					if (search.indexOf(op, pt) != pt)
						return -1;
					pt += nchar;
					switch (pt == nchar || pt == search.length() ? ' ' : search.charAt(pt)) {
					case ' ':
					case '(':
						return pt;
					default:
						return -1;
					}
				}

			}

			private Set<LibraryResource> searchCollectionText(String text, LibraryCollection collection) {
				// no AND OR NOT ( )
				Set<LibraryResource> found = new TreeSet<>();
				if (collection == null || text.length() == 0) {
					// just checking or nothing to check
					return found;
				}
				if (searchAddResource(text, collection, found)) {
					// if the collection is found, add all of its children
					addWithAllChildren(collection, found);
				} else {
					// check each record in the collection
					for (LibraryResource record : collection.getResources()) {
						if (record == null)
							continue;
						if (record instanceof LibraryCollection) {
							found.addAll(searchCollectionText(text, (LibraryCollection) record));
						} else {
							searchAddResource(text, record, found);
						}
					}
				}
				return found;
			}

			private void addWithAllChildren(LibraryResource resource, Set<LibraryResource> found) {
				ArrayList<LibraryResource> children = resource.getResources();
				// BH TEST for now, skipping the Collection itself
				if (resource.getResourceCount() == 0)
					found.add(resource);
				if (children != null) {
					for (LibraryResource child : children) {
						addWithAllChildren(child, found);
					}
				}
			}

//			@SuppressWarnings("null")
//    		private Set<LibraryResource> processANDOR(String searchPhrase, LibraryCollection collection, boolean ) {
//    			boolean haveAnd = searchPhrase.contains(AND);
//    			boolean haveOr = searchPhrase.contains(OR);
//    			if (!haveAnd && !haveOr) {
//    			// just a phrase, no AND or OR
//    				return searchCollectionText(searchPhrase, collection, justOne);
//    			}
//    			String[] toAND = (haveAnd ? searchPhrase.split(AND) : null);
//    			String[] toOR = (haveOr ? searchPhrase.split(OR) : null);
//    			if (!haveOr) {
//    				Set<LibraryResource> results = processANDOR(toAND[0], collection, justOne);
//    				if (doLog)
//    					OSPLog.finer("AND '" + toAND[0] + "' (found: " + results.size() + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
//    				for (int i = 1; i < toAND.length; i++) {
//    					Set<LibraryResource> next = processANDOR(toAND[i], collection, justOne);
//    					if (doLog)
//    						OSPLog.finer("AND '" + toAND[i] + "' (found: " + results.size() + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
//    					results = applyAND(results, next);
//    				}
//    				if (doLog)
//    					OSPLog.finer("AND found: " + results.size()); //$NON-NLS-1$
//    				return results;
//    			} else if (!haveAnd) {
//    				Set<LibraryResource> results = processANDOR(toOR[0], collection, justOne);
//    				if (doLog)
//    					OSPLog.finer("OR '" + toOR[0] + "' (found: " + results.size() + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
//    				for (int i = 1; i < toOR.length; i++) {
//    					Set<LibraryResource> next = processANDOR(toOR[i], collection, justOne);
//    					if (doLog)
//    						OSPLog.finer("OR '" + toOR[i] + "' (found: " + results.size() + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
//    					results = applyOR(results, next);
//    				}
//    				if (doLog)
//    					OSPLog.finer("OR found: " + results.size()); //$NON-NLS-1$
//    				return results;
//    			}
//    			// haveAnd && haveOr
//    			// apply operations in left-to-right order but give precedence to parentheses
//    			String[] split = getNextSplit(searchPhrase);
//    			Set<LibraryResource> results = processANDOR(split[0], collection, justOne);
//    			while (split.length > 2) {
//    				String operator = split[1];
//    				String remainder = split[2];
//    				split = getNextSplit(remainder);
//    				Set<LibraryResource> next = processANDOR(split[0], collection, justOne);
//    				if (operator.equals(AND)) {
//    					results = applyAND(results, next);
//    				} else if (operator.equals(OR)) {
//    					results = applyOR(results, next);
//    				}
//    			}
//    			return results;
//    		}
//
//    		/**
//    		 * Searches a LibraryResource for matches to a search phrase.
//    		 * 
//    		 * 
//    		 * 
//    		 * @param text the text to search for
//    		 * @param record       the LibraryResource
//    		 * @param justOne      true to return if any hit is found (always true)
//    		 * @return a List of String[] {category where match found, value where match
//    		 *         found}, or null if no match found
//    		 *         
//    		 */
//    		protected List<String[]> searchResourceText(String text, LibraryResource record, boolean justOne) {
//    			String toMatch = text.toLowerCase();
//    			ArrayList<String[]> foundData = new ArrayList<>();
//    			// search node name
//    			String name = record.getName();
//    			if (name.toLowerCase().contains(toMatch)) {
//    				foundData.add(new String[] { "name", name }); //$NON-NLS-1$
//    				if (justOne)
//    					return foundData;
//    			}
//    			// search node type
//    			String type = record.getType();
//    			if (type.toLowerCase().contains(toMatch)) {
//    				foundData.add(new String[] { "type", type }); //$NON-NLS-1$
//    				if (justOne)
//    					return foundData;
//    			}
//    			// search metadata
//    			Set<Metadata> metadata = record.getMetadata();
//    			if (metadata != null) {
//    				for (Metadata next : metadata) {
//    					String key = next.getData()[0];
//    					String value = next.getData()[1];
//    					if (value.toLowerCase().indexOf(toMatch) > -1) {
//    						foundData.add(new String[] { key, value });
//    						if (justOne)
//    							return foundData;
//    					}
//    				}
//    			}
//    			return foundData.isEmpty() ? null : foundData;
//    		}
//
//    		/**
//    		 * Returns the phrase before the next AND or OR operator, the operator itself,
//    		 * and the remainder of the phrase.
//    		 *
//    		 * @param phrase a search phrase
//    		 * @return String[]
//    		 */
//    		protected String[] getNextSplit(String phrase) {
//    			String[] and = phrase.split(AND, 2);
//    			String[] or = phrase.split(OR, 2);
//    			String[] open = phrase.split(Pattern.quote(OPENING), 2);
//    			int which = and[0].length() <= or[0].length() ? and[0].length() <= open[0].length() ? 0 : 2
//    					: or[0].length() <= open[0].length() ? 1 : 2;
//    			if (which == 2 && open.length > 1) { // found opening parentheses
//
//    				// split remainder into parenthesis contents and remainder
//    				String[] split = getParenthesisSplit(open[1]);
//    				if (split.length == 1) {
//    					return new String[] { split[0] };
//    				}
//    				int n = split[1].indexOf(AND);
//    				int m = split[1].indexOf(OR);
//    				if (n == -1 && m == -1) {
//    					return new String[] { open[1] };
//    				}
//    				if (n > -1 && (m == -1 || n < m)) { // AND
//    					return new String[] { split[0], AND, split[1].substring(n + AND.length()) };
//    				}
//    				if (m > -1 && (n == -1 || m < n)) { // OR
//    					return new String[] { split[0], OR, split[1].substring(m + OR.length()) };
//    				}
//    			}
//    			switch (which) {
//    			case 0:
//    				if (and.length == 1)
//    					return new String[] { and[0] };
//    				return new String[] { and[0], AND, and[1] };
//    			case 1:
//    				if (or.length == 1)
//    					return new String[] { or[0] };
//    				return new String[] { or[0], OR, or[1] };
//    			}
//    			return new String[] { phrase };
//    		}
//
//    		/**
//    		 * Returns the phrase enclosed in parentheses along with the remainder of a
//    		 * phrase.
//    		 *
//    		 * @param phrase a phrase that starts immediately AFTER an opening parenthesis
//    		 * @return String[] {the enclosed phrase, the remainder}
//    		 */
//    		private String[] getParenthesisSplit(String phrase) {
//
//    			int index = 1; // index of closing parenthesis
//    			int n = 1; // number of unpaired opening parentheses
//    			int opening = phrase.indexOf(OPENING, index);
//    			int closing = phrase.indexOf(CLOSING, index);
//    			while (n > 0) {
//    				if (opening > -1 && opening < closing) {
//    					n++;
//    					index = opening + 1;
//    					opening = phrase.indexOf(OPENING, index);
//    				} else if (closing > -1) {
//    					n--;
//    					index = closing + 1;
//    					closing = phrase.indexOf(CLOSING, index);
//    				} else
//    					return new String[] { phrase };
//    			}
//    			String token = phrase.substring(0, index - 1);
//    			String remainder = phrase.substring(index);
//    			return remainder.trim().equals("") ? new String[] { token } : new String[] { token, remainder }; //$NON-NLS-1$
//    		}
//
//    		/**
//    		 * Returns the resources that are contained in the keysets of both of two input
//    		 * maps.
//    		 * 
//    		 * @param results1
//    		 * @param results2
//    		 * @return map of resources found in both keysets
//    		 */
//    		private Set<LibraryResource> applyAND(Set<LibraryResource> results1,
//    				Set<LibraryResource> results2) {
//    			Set<LibraryResource> result = new TreeSet<>(results1);
//    			result.retainAll(results2);
//    			return result;
//    		}
//
//    		/**
//    		 * Returns the resources that are contained in the keysets of either of two
//    		 * input maps.
//    		 * 
//    		 * @param results1
//    		 * @param results2
//    		 * @return map of resources found in either keyset
//    		 */
//    		private Set<LibraryResource> applyOR(Set<LibraryResource> results1,
//    				Set<LibraryResource> results2) {
//    			Set<LibraryResource> result = new TreeSet<>(results1);
//    			result.addAll(results2);
//    			return result;
//    		}
//
//
		}

		/**
		 * Loads search collections into the search resource map. Note this loads only
		 * those collections NOT in the library.noSearchSet. Once a collection is added
		 * to the map it stays.
		 */
		private void loadSearchResourceMap() {
			loadSearchPathMap();
			// add local search cache files first when running in Java
			/** @j2sIgnore */
			{
				List<File> cacheFiles = ResourceLoader.getSearchFileList();
				for (String nextPath : searchPathMap.values()) {
					File cacheFile = ResourceLoader.getSearchCacheFile(nextPath);
					if (cacheFiles.contains(cacheFile) && !library.getNoSearchSet().contains(nextPath)
							&& (searchResourceMap == null || !searchResourceMap.keySet().contains(nextPath))) {
						// cache file should be included in searchResourceMap but is not
						XMLControl control = new XMLControlElement(cacheFile);
						if (!control.failedToRead()
								&& LibraryResource.class.isAssignableFrom(control.getObjectClass())) {
							LibraryResource resource = (LibraryResource) control.loadObject(null);
							resource.collectionPath = control.getString("real_path"); //$NON-NLS-1$
							addSearchResource(resource);
						}
					}
				}
			}
			// add searchable web files for both Java and JS
			TreeSet<String> paths = library.getAllPaths();
			XMLControl control;
			Set<String> set = library.getNoSearchSet();
			for (String path : paths) {
				if (!ResourceLoader.isHTTP(path) || set.contains(path))
					continue;
				if (searchResourceMap == null || !searchResourceMap.keySet().contains(path)) {
					// determine cache path name and try to load from WEB_SEARCH_BASE_PATH
					File f = ResourceLoader.getSearchCacheFile(path);
					String searchPath = WEB_SEARCH_BASE_PATH + f.getName();
					control = new XMLControlElement(searchPath);
					if (!control.failedToRead() && LibraryResource.class.isAssignableFrom(control.getObjectClass())) {
						LibraryCollection collection = (LibraryCollection) control.loadObject(null);
						collection.collectionPath = path;
						workerManager.addSearchResource(collection);
					}
				}
			}

		}

		public boolean checkResourceAvailableAsycWorker(LibraryTreeNode node, String path, boolean isCollection) {
			boolean available;
			if (ResourceLoader.isHTTP(path)) {
				String uriPath = ResourceLoader.getURIPath(path);
				available = ResourceLoader.isURLAvailable(uriPath);
				if (!available) {
					available = (isCollection ? ResourceLoader.getSearchCacheFile(path)
							: ResourceLoader.getOSPCacheFile(path,
									node.record.getProperty(LibraryBrowser.PROPERTY_RECORD_DOWNLOAD_NAME))).exists();
				}
			} else {
				available = ResourceLoader.getResourceZipURLsOK(ResourceLoader.getURIPath(path)) != null;
			}
			return available;
		}

		/**
		 * Adds a searchable collection to the search resource map.
		 */
		private void addSearchResource(LibraryResource resource) {
			if (searchResourceMap == null)
				searchResourceMap = new HashMap<>();
			String s = resource.collectionPath;
			if (s != null && s.length() > 0) {
				String path = resource.getBasePath();
				if (path == "") {
					resource.setBasePath(XML.getDirectoryPath(s) + "/");
				}
				setSearchChildBasePaths(resource);
				searchResourceMap.put(s, resource);
			}
		}

		private void setSearchChildBasePaths(LibraryResource resource) {
			ArrayList<LibraryResource> children = resource.getResources();
			if (children == null) {
				resource.setBasePath(resource.getInheritedBasePath());
			} else {
				for (LibraryResource child : children) {
					setSearchChildBasePaths(child);
				}
			}
		}

		/**
		 * Loads all searchable paths into the search path map.
		 */
		protected void loadSearchPathMap() {
			if (isSearchMapLoaded)
				return;
			isSearchMapLoaded = true;

			List<File> temp = (OSPRuntime.isJS ? null : new ArrayList<File>());

			if (searchPathMap == null)
				searchPathMap = new TreeMap<>();
			searchPathMap.clear();
			TreeSet<String> paths = library.getAllPaths();
			for (String path : paths) {
				if (path.contains("EJS") || !ResourceLoader.isHTTP(path))
					continue;

				String name = library.getAllPathsToNameMap().get(path);
				if (LibraryComPADRE.isComPADREPath(path))
					name = "ComPADRE " + name;
				searchPathMap.put(name, path);
				if (temp != null)
					temp.add(ResourceLoader.getSearchCacheFile(path));
			}

			if (temp != null) {
				// in Java, add local cached files if not included above
				List<File> files = ResourceLoader.getSearchFileList();
				for (int i = 0; i < files.size(); i++) {
					File next = files.get(i);
					if (!temp.contains(next)) {
						XMLControl control = new XMLControlElement(next.getPath());
						String name = control.getString("name");
						if (name != null) {
							String realPath = control.getString("real_path");
							searchPathMap.put(name, realPath == null ? next.getPath() : realPath);
						}
					}
				}
			}

			searchTargetPaths = new ArrayList<>();
			searchTargetNames = new ArrayList<>();
			for (String name : searchPathMap.keySet()) {
				String path = searchPathMap.get(name);
				searchTargetNames.add(name);
				searchTargetPaths.add(path);
				if (OSPRuntime.isJS) {
					// search current tabs and ComPADRE targets by default
					if (getTabIndexFromPath(path) > -1 || name.startsWith("ComPADRE")) {
						library.getNoSearchSet().remove(path);
					}
				}
			}
		}

		protected void searchDone(String searchTerm, LibraryTreeNode resultsTreeNode) {
			if (resultsTreeNode == null) {
				notifySearchNotFound(searchTerm);
				setShowInfoEnabled(true);
				return;
			}
			LibraryTreePanel treePanel = getSearchResultsTreePanel();
			String title = treePanel.getCollection().getName();
			int i = getTabIndexFromTitle(title);
			synchronized (tabbedPane) {
				if (i == -1)
					tabbedPane.addTab(title, treePanel);
				tabbedPane.setSelectedComponent(treePanel);
			}
			LibraryTreePanel.removeHTMLPaneNode(resultsTreeNode);
			refreshGUI();
			setShowInfoEnabled(true);
			treePanel.refreshModel(resultsTreeNode);
		}

		private void setShowInfoEnabled(boolean b) {
			if (searchResultsTreePanel != null)
				searchResultsTreePanel.setShowInfoEnabled(b);
		}

		protected void notifySearchNotFound(String searchTerm) {
			OSPRuntime.beep("LibraryBrowser " + searchTerm + " not found");
			// give visual cue, too
			setSearchText(ToolsRes.getString("LibraryBrowser.Search.NotFound"), "notifySearchNotFound"); //$NON-NLS-1$
			JTextField f = searchField;
			Color color = f.getForeground();
			f.setForeground(Color.RED);
			f.setBackground(Color.white);
			if (searchTimer == null) {
				searchTimer = OSPRuntime.trigger(1000, (e) -> {
					setSearchText(searchTerm, "timerTrigger");
					f.setForeground(color);
					f.selectAll();
					f.setBackground(Color.white);
				});
			} else {
				searchTimer.restart();
			}

		}

		protected void setSearchText(String search, String by) {
			searchField.setText(search);
		}

		/////////////////////////////// loader

		////////////////// LibraryTabLoadingWorker /////////////////

		/**
		 * A SwingWorker class to load tabs.
		 */
		private class LibraryTabWorker extends OSPRuntime.OSPWorker<LibraryTreePanel, Object> {

			int index;
			List<String> treePath;
			String path;

			LibraryTabWorker(String pathToAdd, int tabIndex, List<String> treePath, PropertyChangeListener listener) {
				path = pathToAdd;
				index = tabIndex;
				this.treePath = treePath;
				System.err.println("LB LibraryTabWorker for  " + treePath);
				if (listener != null)
					addPropertyChangeListener(listener);
			}

			@Override
			public LibraryTreePanel doInBackground() {
				setMyThread(true);
				setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
				String realPath = path;
				File cachedFile = ResourceLoader.getSearchCacheFile(path);
				// ALWAYS open web collections if metadataLoaderListener is non-null
				// since it is non-null only when refreshing metadata for JS
				if (history.webMetadataLoaderListener == null && cachedFile.exists() && ResourceLoader.isHTTP(path)) {
					realPath = cachedFile.getAbsolutePath();
				}
				// BH 2020.04.14 added to speed up zip file checking
				boolean doCache = OSPRuntime.doCacheZipContents;
				OSPRuntime.doCacheZipContents = true;
				LibraryResource resource = loadResourcePvt(realPath);
				OSPRuntime.doCacheZipContents = doCache;
				if (!doCache)
					ResourceLoader.clearZipCache();

				boolean isTRZ = (ResourceLoader.isJarZipTrz(path.toLowerCase(), false));
				boolean isLocal = (!ResourceLoader.isHTTP(realPath));

				if (resource != null) {
					LibraryTreePanel treePanel = null;
					if (isTRZ) {
						// look for html in TRZ files
						Map<String, ZipEntry> contents = ResourceLoader.getZipContents(realPath, true);
						if (contents != null) {
							// determine baseName
							String baseName = XML.stripExtension(XML.getName(realPath)); // first guess: filename
							for (String next : contents.keySet()) {
								if (next.indexOf("_thumbnail") > -1) {
									String thumb = XML.getName(next);
									baseName = thumb.substring(0, thumb.indexOf("_thumbnail"));
									resource.setName(baseName); // do we want this?
									break;
								}
							}
							for (String next : contents.keySet()) {
								if (next.endsWith(".html") || next.endsWith(".htm")) { //$NON-NLS-1$ //$NON-NLS-2$
									String nextName = XML.getName(next);
									if (XML.stripExtension(nextName).equals(baseName + "_info")) { //$NON-NLS-1$
										// set html path to info html
										String trzName = XML.getName(realPath);
										resource.setHTMLPath(trzName + "!/" + next);
										break;
									}
								}
							}
						}
						if (isLocal) {
							// open local files in the recentCollection instead of in their own tab
							String recentCollectionPath = getOSPPath() + RECENT_COLLECTION_NAME;
							path = recentCollectionPath;
							LibraryCollection collection = getRecentCollection();
							// does collection already have resource with same target?
							LibraryResource duplicate = null;
							for (LibraryResource next : collection.getResources()) {
								if (next.getTarget().equals(resource.getTarget())) {
									duplicate = next;
									break;
								}
							}
							if (collection.insertResource(resource, 0)) {
								if (duplicate != null) {
									collection.removeResource(duplicate);
								}
								// remove excess nodes from recent collection
								ArrayList<LibraryResource> resources = collection.getResources();
								for (int i = resources.size(); --i >= maxRecentCollectionSize;) {
									collection.removeResource(resources.get(i));
								}
								resource.collectionPath = recentCollectionPath;
							}
							treePath = resource.getTreePath(null);
							index = getTabIndexFromPath(recentCollectionPath);
							resource = collection;
						}
					}
					treePanel = index < 0 ? createLibraryTreePanel() : getTreePanel(index);
					if (isLocal && isTRZ) {
						// tab is non-editable XML
						treePanel.setRootResource(resource, path, false, true);
					} else {
						// tab is editable only if it is a local XML file
						// and if running in Java, not the recent collection and not in the search cache
						boolean editable = !ResourceLoader.isHTTP(path) && path.toLowerCase().endsWith(".xml"); //$NON-NLS-1$
						/** @j2sIgnore */
						{
							if (path.equals(getOSPPath() + RECENT_COLLECTION_NAME)) {
								editable = false;
								resource.collectionPath = path;
							}
							if (ResourceLoader.isSearchPath(path))
								editable = false;
						}
						treePanel.setRootResource(resource, path, editable, isResourcePathXML);
					}
					return treePanel;
				}
				return null;
			}

			@Override
			protected void done() {
				try {
					LibraryTreePanel treePanel = get();
					if (treePanel != null) {
						treePanel.setFontLevel(FontSizer.getLevel());

						if (index < 0) {
							tabbedPane.addTab("", treePanel); //$NON-NLS-1$
							index = tabbedPane.getTabCount() - 1;
						}
						refreshTabTitle(path, treePanel.rootResource);
						tabbedPane.setToolTipTextAt(index, path);
						treePanel.updateTree(treePath);
						setProgress(index);
					} else {
						warnNotLoaded(path);
						history.removeRecent(path);
						refreshRecentMenu();
						setProgress(-1);
					}
				} catch (Exception ignore) {
				}
				setCursor(Cursor.getDefaultCursor());
				setMyThread(false);
			}
		}
		
		/**
		 * Loads a library resource from a given path from a LibraryWorker.
		 * 
		 * @param path the path
		 * @return the resource, or null if failed
		 */
		private LibraryResource loadResourcePvt(String path) {
			isResourcePathXML = false;

			// BH moving this forward; Java was looking at an "https://..." file
			// path to check if it was a directory?? SwingJS was allowing it to be a
			// directory
			if (LibraryComPADRE.isComPADREPath(path)) {
				return LibraryComPADRE.getCollection(path);
			}

			boolean isHTTP = ResourceLoader.isHTTP(path);

			// BH 2020.11.12 presumes file not https here
			if (!isHTTP)
				path = ResourceLoader.getNonURIPath(path);
			// was first:
			File targetFile = null;

			targetFile = new File(path);
			if (targetFile.isDirectory()) {
				return createCollectionFromDirectory(targetFile, targetFile, TRACKER_FILTER);
			}

			if (!TRACKER_FILTER.accept(targetFile)) {
				XMLControlElement control = (isHTTP ? new XMLControlElement(path) : new XMLControlElement(targetFile));
				if (!control.failedToRead() && control.getObjectClass() != null
						&& LibraryResource.class.isAssignableFrom(control.getObjectClass())) {
					isResourcePathXML = true;
					return (LibraryResource) control.loadObject(null);
				}
			}

			return createResource(targetFile, targetFile.getParentFile(), TRACKER_FILTER);
		}



	} // End o LibraryWorkerManager

	/**
	 * Entry point when run as an independent application.
	 * 
	 * @param args String[] ignored
	 */
	public static void main(String[] args) {
		LibraryBrowser browser = LibraryBrowser.getBrowser();
		browser.addOSPLibrary(TRACKER_LIBRARY);
		browser.addOSPLibrary(SHARED_LIBRARY);
		browser.addComPADRECollection(LibraryComPADRE.EJS_SERVER_TREE + LibraryComPADRE.PRIMARY_ONLY);
		browser.addComPADRECollection(LibraryComPADRE.TRACKER_SERVER_TREE + LibraryComPADRE.PRIMARY_ONLY);
		if ((args != null) && (args.length > 0) && (args[0] != null)) {
			browser.open(args[0]);
		}
		browser.exitOnClose = true;
		Dimension dim = Toolkit.getDefaultToolkit().getScreenSize();
		int x = (dim.width - browser.getBounds().width) / 2;
		int y = (dim.height - browser.getBounds().height) / 2;
		browser.setLocation(x, y);
		browser.setVisible(true);
	}

//	/**
//	 2019 references to used by Tracker, but doesn't do anything
//	 since 2019.
//	*/
//	public void refreshSelectedNode() {
//		OSPRuntime.trigger(1000, (e) -> {
//			LibraryTreePanel treePanel = getSelectedTreePanel();
//			if (treePanel != null) {
//				treePanel.refreshSelectedNode();
//			}
//		});
//	}
//
	//////////// Unimplemented code ///////////

	private boolean launchTrackerJar(String trackerHome, String target) {
		trackerHome = XML.forwardSlash(trackerHome);
		// launch local Tracker
		try {
			JREFinder jreFinder = JREFinder.getFinder();
			File jreFile = jreFinder.getDefaultJRE(64, trackerHome, true, "OpenJDK");
			if (jreFile == null)
				return false;
			ArrayList<String> cmd = new ArrayList<>();
			cmd.add(XML.forwardSlash(jreFile.getAbsolutePath()) + "/bin/java");
			cmd.add("-jar"); //$NON-NLS-1$
			cmd.add(trackerHome + "/tracker_starter.jar");
			cmd.add(target);
			// prepare to execute the command
			ProcessBuilder builder = new ProcessBuilder(cmd);
			Process process = builder.start();
			int result = process.waitFor();
			// if process returns immediately with exit code 1, try online
			return (result == 0);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return false;
	}

}
