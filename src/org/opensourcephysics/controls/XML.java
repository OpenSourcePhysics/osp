/*
 * Open Source Physics software is free software as described near the bottom of this code file.
 *
 * For additional information and documentation on Open Source Physics please see:
 * <http://www.opensourcephysics.org/>
 */
 
package org.opensourcephysics.controls;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Point;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PushbackReader;
import java.io.Reader;
import java.io.StringReader;
import java.io.UnsupportedEncodingException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * This defines the ObjectLoader interface and static methods for managing and
 * accessing ObjectLoader implementations.
 *
 * @author Douglas Brown
 * @version 1.0
 */
public class XML {
	public interface NonStaticLoader {
		// VideoPanel and VideoClip

	}

// static constants
	@SuppressWarnings("javadoc")
	public static String NEW_LINE = System.getProperty("line.separator", "\n"); //$NON-NLS-1$ //$NON-NLS-2$
	public static final int INDENT = 4;
	// static fields
	private static Map<Class<?>, ObjectLoader> loaders = new HashMap<Class<?>, ObjectLoader>();
	private static ObjectLoader defaultLoader;
	private static String dtdName;
	private static String dtd; // the dtd as a string
	private static String defaultName = "osp10.dtd"; //$NON-NLS-1$
	private static ClassLoader classLoader;


	// added by W. Christian
	static {
		try { // system properties may not be readable in some environments
			NEW_LINE = System.getProperty("line.separator", "\n"); //$NON-NLS-1$ //$NON-NLS-2$
		} catch (SecurityException ex) {

			/** empty block */
		}
	}

	/**
	 * Private constructor to prevent instantiation.
	 */
	private XML() {

		/** empty block */
	}

	/**
	 * Sets the ObjectLoader for a specified class.
	 *
	 * @param classtype the class
	 * @param loader    the ObjectLoader
	 */
	public static void setLoader(Class<?> classtype, XML.ObjectLoader loader) {
		if (!(loader instanceof NonStaticLoader))
			loaders.put(classtype, loader);
	}

	/**
	 * Gets the ObjectLoader for the specified class.
	 *
	 * @param classtype the class
	 * @return the ObjectLoader
	 */
	public static XML.ObjectLoader getLoader(Class<?> classtype) {
		// look for registered loader first
		ObjectLoader loader = loaders.get(classtype);
		// if no registered loader, look for static getLoader() method in class
		if (loader == null) {
			try {
				Method method = classtype.getMethod("getLoader", (Class<?>[]) null); //$NON-NLS-1$
				if ((method != null) && Modifier.isStatic(method.getModifiers())) {
					loader = (ObjectLoader) method.invoke(null, (Object[]) null);
					if (loader != null) {
						// register loader for future calls
						setLoader(classtype, loader);
					}
				}
			} catch (Exception ex) {

				/** empty block */
			}
		}
		// if still no loader found, use the default loader
		if (loader == null) {
			if (defaultLoader == null) {
				defaultLoader = new XMLLoader();
			}
			loader = defaultLoader;
		}
		return loader;
	}

	/**
	 * Sets the default ObjectLoader. May be set to null.
	 *
	 * @param loader the ObjectLoader
	 */
	public static void setDefaultLoader(XML.ObjectLoader loader) {
		defaultLoader = loader;
	}

	public static String getAttr(String xml, String attr, String def) {
		int i = xml.indexOf(attr + "=\""); //$NON-NLS-1$
		return (i < 0 ? def : xml.substring(i = i + attr.length() + 2, xml.indexOf('"', i)));
	}

	/**
	 * Gets the DTD for the specified doctype file name.
	 *
	 * @param doctype the doctype file name (e.g., "osp10.dtd")
	 * @return the DTD as a string
	 */
	public static String getDTD(String doctype) {
		if (dtdName != doctype) {
			// set to defaults in case doctype is not found
			dtdName = defaultName;
			try {
				String dtdPath = "/org/opensourcephysics/resources/controls/doctypes/"; //$NON-NLS-1$
				java.net.URL url = XML.class.getResource(dtdPath + doctype);
				if (url == null) {
					return dtd;
				}
				Object content = url.getContent();
				if (content instanceof InputStream) {
					BufferedReader reader = new BufferedReader(new InputStreamReader((InputStream) content));
					StringBuffer buffer = new StringBuffer(0);
					String line;
					while ((line = reader.readLine()) != null) {
						buffer.append(line + NEW_LINE);
					}
					dtd = buffer.toString();
					dtdName = doctype;
				}
			} catch (IOException ex) {
				ex.printStackTrace();
			}
		}
		return dtd;
	}

	/**
	 * Sets the ClassLoader.
	 *
	 * @param loader the classLoader
	 */
	public static void setClassLoader(ClassLoader loader) {
		classLoader = loader;
	}

	/**
	 * Gets the ClassLoader. May be null.
	 *
	 * @return the classLoader
	 */
	public static ClassLoader getClassLoader() {
		return classLoader;
	}

	/**
	 * Replaces backslashes with slashes.
	 *
	 * @param path the path
	 * @return the path with forward slashes
	 */
	public static String forwardSlash(String path) {
		if (path == null) {
			return ""; //$NON-NLS-1$
		}
		int i = path.indexOf("\\"); //$NON-NLS-1$
		while (i != -1) {
			path = path.substring(0, i) + "/" + path.substring(i + 1); //$NON-NLS-1$
			i = path.indexOf("\\"); //$NON-NLS-1$
		}
		return path;
	}

	/**
	 * Gets the name from the specified path.
	 *
	 * @param path the full path
	 * @return the name alone
	 */
	public static String getName(String path) {
		if (path == null) {
			return ""; //$NON-NLS-1$
		}
		// remove path
		int i = path.lastIndexOf("/"); //$NON-NLS-1$
		if (i == -1) {
			i = path.lastIndexOf("\\"); //$NON-NLS-1$
		}
		if (i != -1) {
			return path.substring(i + 1);
		}
		return path;
	}

	/**
	 * Gets the extension of the specified file name.
	 *
	 * @param fileName the file name with or without path
	 * @return the extension, or null if none
	 */
	public static String getExtension(String fileName) {
		if (fileName == null) {
			return null;
		}
		int i = fileName.lastIndexOf('.');
		int j = forwardSlash(fileName).lastIndexOf('/');
		if (i > 0 && i < fileName.length() - 1 && i > j) {
			return fileName.substring(i + 1);
		}
		return null;
	}

	/**
	 * Gets a simple class name for the specified class type.
	 *
	 * @param type the class
	 * @return the simple class name
	 */
	public static String getSimpleClassName(Class<?> type) {
		String name = type.getName();
		// trim trailing semicolon, if any
		int i = name.indexOf(";"); //$NON-NLS-1$
		if (i > -1) {
			name = name.substring(0, i);
		}
		// add brackets for arrays
		while (name.startsWith("[")) { //$NON-NLS-1$
			name = name.substring(1);
			name = name + "[]"; //$NON-NLS-1$
		}
		// eliminate leading package name, if any
		String ext = XML.getExtension(name);
		if (ext != null) {
			name = ext;
		}
		// substitute int for I and double for D arrays
		i = name.indexOf("["); //$NON-NLS-1$
		if (i > -1) {
			String s = name.substring(0, i);
			if (s.equals("I")) { //$NON-NLS-1$
				s = "int"; //$NON-NLS-1$
			} else if (s.equals("D")) { //$NON-NLS-1$
				s = "double"; //$NON-NLS-1$
			} else if (s.equals("Z")) { //$NON-NLS-1$
				s = "boolean"; //$NON-NLS-1$
			}
			name = s + name.substring(i);
		}
		return name;
	}

	/**
	 * Strips the extension from the specified file name.
	 *
	 * @param fileName the file name with or without path
	 * @return the file name without extension
	 */
	public static String stripExtension(String fileName) {
		if (fileName == null) {
			return null;
		}
		fileName = XML.forwardSlash(fileName);
		int n = XML.forwardSlash(fileName).lastIndexOf("/"); //$NON-NLS-1$
		String name = getName(fileName);
		int i = name.lastIndexOf('.');
		if ((i > 0) && (i < name.length() - 1)) {
			name = name.substring(0, i);
		}
		fileName = fileName.substring(0, n + 1) + name;
		// strip off any extra dots at end
		while (fileName.lastIndexOf('.') == fileName.length() - 1 && fileName.length() > 0)
			fileName = fileName.substring(0, fileName.length() - 1);
		return fileName;
	}

	/**
	 * Gets the path relative to the specified base directory.
	 *
	 * @param absolutePath the absolute path
	 * @param base         the absolute base directory path
	 * @return (with forward slashes) the path relative to the base, or the
	 *         absolutePath if no relative path is found (eg, different drive) or
	 *         the absolutePath if it is really a relative path
	 */
	public static String getPathRelativeTo(String absolutePath, String base) {
		// if no base specified then base is current user directory
		if ((base == null) || base.equals("")) { //$NON-NLS-1$
			base = getUserDirectory();
		}
		// make sure both paths use forward slashes
		absolutePath = forwardSlash(absolutePath);
		base = forwardSlash(base);
		// return absolutePath if either path not absolute
		if (!absolutePath.startsWith("/") && (absolutePath.indexOf(":") == -1)) { //$NON-NLS-1$ //$NON-NLS-2$
			return absolutePath;
		}
		if (!base.startsWith("/") && (base.indexOf(":") == -1)) { //$NON-NLS-1$ //$NON-NLS-2$
			return absolutePath;
		}
		// look for paths in jar files
		int jar = absolutePath.indexOf("jar!"); //$NON-NLS-1$
		if (jar > -1) {
			absolutePath = absolutePath.substring(jar + 5);
			return absolutePath;
		}
		// construct relative path
		String relativePath = ""; //$NON-NLS-1$
		// search for base up containing hierarchy
		if (base.endsWith("/")) { //$NON-NLS-1$
			base = base.substring(0, base.length() - 1);
		}
		for (int j = 0; j < 6; j++) {
			// move base up one level each iteration after the first
			if (j > 0) {
				int k = base.lastIndexOf("/"); //$NON-NLS-1$
				if (k != -1) {
					base = base.substring(0, k); // doesn't include the slash
					relativePath += "../"; //$NON-NLS-1$
				} else if (!base.equals("")) { //$NON-NLS-1$
					base = ""; //$NON-NLS-1$
					relativePath += "../"; //$NON-NLS-1$
				} else {
					break; // no more levels
				}
			}
			// construct and return relative path once base is in the path
			if (!base.equals("") && absolutePath.startsWith(base)
					&& (absolutePath.length() == base.length() || absolutePath.charAt(base.length()) == '/')) {
				String path = absolutePath.substring(base.length());
				// eliminate leading slash, if any
				int k = path.indexOf("/"); //$NON-NLS-1$
				if (k == 0) {
					path = path.substring(1);
				}
				relativePath += path;
				return relativePath;
			}
		}
		// relative path not found
		return absolutePath;
	}

	/**
	 * Gets a path relative to the default user directory.
	 *
	 * @param absolutePath the absolute path
	 * @return the relative path, with forward slashes
	 */
	public static String getRelativePath(String absolutePath) {
		return getPathRelativeTo(absolutePath, getUserDirectory());
	}

	/**
	 * Gets the default user directory.
	 *
	 * @return the user directory
	 */
	public static String getUserDirectory() {
		String userDir = System.getProperty("user.dir", "."); //$NON-NLS-1$ //$NON-NLS-2$
		return userDir;
	}

	/**
	 * Gets the path of the directory containing the specified file.
	 *
	 * @param fileName the full file name, including path
	 * @return the directory path, with forward slashes
	 */
	public static String getDirectoryPath(String fileName) {
		if (fileName == null) {
			return ""; //$NON-NLS-1$
		}
		fileName = forwardSlash(fileName);
		int slash = fileName.lastIndexOf("/"); //$NON-NLS-1$
		if (slash != -1) {
			return fileName.substring(0, slash);
		}
		return ""; //$NON-NLS-1$
	}

	/**
	 * Gets the absolute path of the specified file.
	 *
	 * @param file the file
	 * @return the absolute path, with forward slashes
	 */
	public static String getAbsolutePath(File file) {
		if (file == null) {
			return null;
		}
		String path = forwardSlash(file.getAbsolutePath());
		int n = path.indexOf("/../"); //$NON-NLS-1$
		while (n >= 0) {
			String pre = path.substring(0, n);
			int m = pre.lastIndexOf("/"); //$NON-NLS-1$
			if (m < 0)
				break;
			String post = path.substring(n + 3);
			path = pre.substring(0, m) + post;
			n = path.indexOf("/../"); //$NON-NLS-1$
		}
		n = path.indexOf("/./"); //$NON-NLS-1$
		while (n >= 0) {
			path = path.substring(0, n) + path.substring(n + 2);
			n = path.indexOf("/./"); //$NON-NLS-1$
		}
		return path;
	}

	/**
	 * Resolves the name of a file specified relative to a base path.
	 *
	 * @param relativePath the relative file name
	 * @param base         the absolute base path
	 * @return the resolved file name with forward slashes
	 */
	public static String getResolvedPath(String relativePath, String base) {
		if (base != null && base.endsWith("/")) //$NON-NLS-1$
			base = base.substring(0, base.length() - 1);
		relativePath = forwardSlash(relativePath);
		// return relativePath if it is really absolute
		if (relativePath.startsWith("/") || (relativePath.indexOf(":/") >= 0)) { //$NON-NLS-1$ //$NON-NLS-2$
			return relativePath;
		}
		base = forwardSlash(base);
		while (relativePath.startsWith("../") && !base.equals("")) { //$NON-NLS-1$ //$NON-NLS-2$
			if (base.indexOf("/") == -1) { //$NON-NLS-1$
				base = "/" + base; //$NON-NLS-1$
			}
			relativePath = relativePath.substring(3);
			base = base.substring(0, base.lastIndexOf("/")); //$NON-NLS-1$
		}
		if (relativePath.startsWith("./")) //$NON-NLS-1$
			relativePath = relativePath.substring(2);
		if (relativePath.equals(".")) //$NON-NLS-1$
			relativePath = ""; //$NON-NLS-1$
		if (base.equals("")) { //$NON-NLS-1$
			return relativePath;
		}
		// BH 2020.11.15 "&" check here is for https DL library calls
		if (base.endsWith("/") || relativePath.startsWith("&")) { //$NON-NLS-1$ $NON-NLS-2$
			return base + relativePath;
		}
		return base + "/" + relativePath; //$NON-NLS-1$
	}

	/**
	 * Creates any missing folders in the specified path.
	 *
	 * @param path the path to construct
	 */
	public static void createFolders(String path) {
		// work way up path to find existing folder
		File dir = new File(path);
		ArrayList<File> dirs = new ArrayList<File>(); // list of needed directories
		while (!dir.exists()) {
			dirs.add(0, dir);
			int j = path.lastIndexOf("/"); //$NON-NLS-1$
			if (j == -1) {
				break;
			}
			path = path.substring(0, j);
			dir = new File(path);
		}
		// work back down path and create needed directories
		Iterator<File> it = dirs.iterator();
		while (it.hasNext()) {
			dir = it.next();
			dir.mkdir();
		}
	}

	// _________________________ ObjectLoader interface
	// _____________________________

	/**
	 * This defines methods for moving xml data between an XMLControl and a
	 * corresponding Java object.
	 *
	 * @author Douglas Brown
	 * @version 1.0
	 */
	public interface ObjectLoader {
		/**
		 * Saves data from an object to an XMLControl. The object must be castable to
		 * the class control.getObjectClass().
		 *
		 * @param control the xml control
		 * @param obj     the object
		 */
		public void saveObject(XMLControl control, Object obj);

		/**
		 * Creates an object from data in an XMLControl. The returned object must be
		 * castable to the class control.getObjectClass().
		 *
		 * @param control the xml control
		 * @return a new object
		 */
		public Object createObject(XMLControl control);

		/**
		 * Loads an object with data from an XMLControl. The object must be castable to
		 * the class control.getObjectClass().
		 *
		 * @param control the xml control
		 * @param obj     the object
		 * @return the loaded object
		 */
		public Object loadObject(XMLControl control, Object obj);

	}

	// static initializer defines loaders for commonly used classes
	static {
		setLoader(Color.class, new XML.ObjectLoader() {
			@Override
			public void saveObject(XMLControl control, Object obj) {
				java.awt.Color color = (java.awt.Color) obj;
				control.setValue("red", color.getRed()); //$NON-NLS-1$
				control.setValue("green", color.getGreen()); //$NON-NLS-1$
				control.setValue("blue", color.getBlue()); //$NON-NLS-1$
				control.setValue("alpha", color.getAlpha()); //$NON-NLS-1$
			}

			@Override
			public Object createObject(XMLControl control) {
				int r = control.getInt("red"); //$NON-NLS-1$
				int g = control.getInt("green"); //$NON-NLS-1$
				int b = control.getInt("blue"); //$NON-NLS-1$
				int a = control.getInt("alpha"); //$NON-NLS-1$
				return new java.awt.Color(r, g, b, a);
			}

			@Override
			public Object loadObject(XMLControl control, Object obj) {
				int r = control.getInt("red"); //$NON-NLS-1$
				int g = control.getInt("green"); //$NON-NLS-1$
				int b = control.getInt("blue"); //$NON-NLS-1$
				int a = control.getInt("alpha"); //$NON-NLS-1$
				return new java.awt.Color(r, g, b, a);
			}
		});
		setLoader(Double.class, new XML.ObjectLoader() {
			@Override
			public void saveObject(XMLControl control, Object obj) {
				Double dbl = (Double) obj;
				control.setValue("value", dbl.doubleValue()); //$NON-NLS-1$
			}

			@Override
			public Object createObject(XMLControl control) {
				double val = control.getDouble("value"); //$NON-NLS-1$
				return Double.valueOf(val);
			}

			@Override
			public Object loadObject(XMLControl control, Object obj) {
				Double dbl = (Double) obj;
				double val = control.getDouble("value"); //$NON-NLS-1$
				if (dbl.doubleValue() == val) {
					return dbl;
				}
				return Double.valueOf(val);
			}
		});
		setLoader(Integer.class, new XML.ObjectLoader() {
			@Override
			public void saveObject(XMLControl control, Object obj) {
				Integer i = (Integer) obj;
				control.setValue("value", i.intValue()); //$NON-NLS-1$
			}

			@Override
			public Object createObject(XMLControl control) {
				int val = control.getInt("value"); //$NON-NLS-1$
				return Integer.valueOf(val);
			}

			@Override
			public Object loadObject(XMLControl control, Object obj) {
				Integer i = (Integer) obj;
				int val = control.getInt("value"); //$NON-NLS-1$
				if (i.intValue() == val) {
					return i;
				}
				return Integer.valueOf(val);
			}
		});
		setLoader(Boolean.class, new XML.ObjectLoader() {
			@Override
			public void saveObject(XMLControl control, Object obj) {
				Boolean bool = (Boolean) obj;
				control.setValue("value", bool.booleanValue()); //$NON-NLS-1$
			}

			@Override
			public Object createObject(XMLControl control) {
				boolean val = control.getBoolean("value"); //$NON-NLS-1$
				return Boolean.valueOf(val);
			}

			@Override
			public Object loadObject(XMLControl control, Object obj) {
				Boolean bool = (Boolean) obj;
				boolean val = control.getBoolean("value"); //$NON-NLS-1$
				if (bool.booleanValue() == val) {
					return bool;
				}
				return Boolean.valueOf(val);
			}
		});
		setLoader(Dimension.class, new XML.ObjectLoader() {
			@Override
			public void saveObject(XMLControl control, Object obj) {
				Dimension dim = (Dimension) obj;
				control.setValue("dimensions", new int[] { dim.width, dim.height }); //$NON-NLS-1$
			}

			@Override
			public Object createObject(XMLControl control) {
				return new Dimension();
			}

			@Override
			public Object loadObject(XMLControl control, Object obj) {
				Dimension dim = (Dimension) obj;
				int[] dimensions = (int[]) control.getObject("dimensions"); //$NON-NLS-1$
				dim.width = dimensions[0];
				dim.height = dimensions[1];
				return dim;
			}
		});
		setLoader(Point.class, new XML.ObjectLoader() {
			@Override
			public void saveObject(XMLControl control, Object obj) {
				Point p = (Point) obj;
				control.setValue("location", new int[] { p.x, p.y }); //$NON-NLS-1$
			}

			@Override
			public Object createObject(XMLControl control) {
				return new Point();
			}

			@Override
			public Object loadObject(XMLControl control, Object obj) {
				Point p = (Point) obj;
				int[] location = (int[]) control.getObject("location"); //$NON-NLS-1$
				p.x = location[0];
				p.y = location[1];
				return p;
			}
		});
	}

	
	public static XMLParser getXMLParser(Reader r) {
		return new XMLParser(r, 20);
	}

	public static XMLParser getXMLParser(InputStream stream) {
		try {
			return (stream == null ? null : getXMLParser(new InputStreamReader(stream, "UTF-8")));
		} catch (UnsupportedEncodingException e) {
		}
		return null;
	}

	/**
	 * Return all comments as an array
	 * @param xml
	 * @return
	 */
	public static String[] getComments(String xml) {
		if (xml == null)
			return null;
		List<String> list = new ArrayList<>();
		try (XMLParser p = new XMLParser(xml)) {
			String c;
			while ((c = p.readNextComment()) != null) {
				list.add(c);
			}
			return list.toArray(new String[list.size()]);
		} catch (IOException e) {
		}
		
		return null;
	}

	/**
	 * Return a comment that starts with a given prefix after the tag.
	 * 
	 * @param xml
	 * @param prefix
	 * @return null if not found, or the trimmed information after the prefix.
	 */
	public static String getComment(String xml, String prefix) {
		try (XMLParser p = new XMLParser(xml)) {
			String c;
			while ((c = p.readNextComment()) != null) {
				if (c.trim().startsWith(prefix))
					return c.trim().substring(prefix.length()).trim();
			}
		} catch (IOException e) {
		}
		return null;
	}

	/**
	 * searches HTML code for tags. Only returns those with all specified attributes. 
	 * @param htmlCode
	 * @param tagName
	 * @param attrs one or more attributes to extract
	 * @return
	 */
	public static ArrayList<String[]> getAllTagAttributes(String htmlCode, String tagName, int maxCount, String... attrs) {
		ArrayList<String[]> results = new ArrayList<>();
		if (htmlCode == null || htmlCode.indexOf("<" + tagName) < 0)
			return results;
		if (maxCount <= 0)
			maxCount = Integer.MAX_VALUE;
		try (XMLParser p = new XMLParser(htmlCode)) {
			String c;
			out: while ((c = p.readNextTag(tagName, Integer.MAX_VALUE)) != null) {
				String[] values = new String[attrs.length];
				for (int i = attrs.length; --i >= 0;) {
					values[i] = getAttr(c, attrs[i], null);
					if (values[i] == null)
						continue out;
				}
				if (--maxCount < 0)
					break;
				results.add(values);
					
			}
		} catch (Exception e) {
		}
		return results;
	}

	/**
	 * This is a crude generator of tag information. It assumes a straightforward standard
	 * HTML layout. It does properly ignore HTML comments and CDATA.
	 * 
	 * @param htmlCode
	 * @param tagName
	 * @return
	 */
	public static String getTagValue(String htmlCode, String tagName) {
		if (htmlCode == null || htmlCode.indexOf("<" + tagName) < 0)
			return null;
		try (XMLParser p = new XMLParser(htmlCode)) {
			String c = p.readNextTag(tagName, Integer.MAX_VALUE);
			if (c== null)
				return null;
			if (c.endsWith("/"))
				return "";
			return p.readObjectValue(tagName);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	/**
	 * A UTF-8 XML parser that uses a PushbackReader to peek at the stream and unread characters.
	 * 
	 * @author Bob Hanson
	 *
	 */
	public static class XMLParser extends PushbackReader {

		private final static char TAG_START = '<';
		private final static char TAG_END = '>';
		private static final String CDATA_TAG = "![CDATA[";
		private static final String TAG_COMMENT = "!--";
		private static final String COMMENT_OPEN = "<!--";
		private static final String CDATA_OPEN = "<![CDATA[";
		

		public XMLParser(String xml) {
			this(new StringReader(xml), xml.length());
		}

		/**
		 * Parses the XML; does not close the reader. 
		 * @param r
		 * @param maxChar the maximnum numbers that can be pushed back. Something small,
		 *                like 20; just for checking tags such as <object...> and
		 *                <property...> and for processing "<![CDATA["
		 */
		private XMLParser(Reader r, int maxChar) {
			super(r, maxChar);
		}

		/**
		 * Wrap strings when writing XML only if they need to be wrapped.
		 * 
		 * @param value
		 * @return the value or its wrapped value
		 */
		public static String encodeCDATA(String value) {
			return (requiresCDATA(value) ? "<![CDATA[" + ((String) value).replace("]]>", "]]]]><![CDATA[>") + "]]>"
					: value);
		}

		/**
		 * Peek at the next character in the stream. 
		 * 
		 * @return the UTF-8 pointCode or -1 if unable to read
		 * 
		 * @throws IOException
		 */
		public int peek() throws IOException {
			int c = read();
			if (c >= 0)
				unread(c);
			return c;
		}

		/**
		 * Read the next XML tag, returning its attributes and possibly ending in '/'.
		 * 
		 * @param input
		 * @return the 
		 * @throws IOException
		 */
		public String readNextTag() throws IOException {
			return readNextTag(null, 1000);
		}

		/**
		 * Scan to the next occurance of this tag, dispensing with anything before it.
		 * 
		 * 
		 * When tagName is not null, returns the contents ___ of <tagname___> including whitespace.
		 * 
		 * When tagName is null, returns the entire contents of the tag <___>. 
		 * 
		 * This may end in "/".
		 * 
		 * The tag must not include "<--", even if it is part of a quoted attribute.
		 * 
		 * The stream advances to just AFTER the closeing '>'.
		 * 
		 * Quotes are not tested here because "<" is not allowed in XML attributes.
		 * 
		 * @param input
		 * @param tagName the specified tag name or null for the next tag of any kind.
		 * @param lineMax maximum number of lines; 0 if not applicable
		 * @return null if no such tag was found
		 */
		public String readNextTag(String tagName, int maxChar) throws IOException {
			int i = 0;
			out: while (true) {
				if ((i = readToTargetChar(TAG_START, maxChar - i, null, tagName == TAG_COMMENT, false)) == -1)
					return null;
				if (tagName == null)
					break;
				// input is at xxx in "<xxx"
				for (int j = 0, n = tagName.length() - 1; j <= n; j++) {
					if (read() != tagName.codePointAt(j)) {
						if (i == maxChar)
							return null;
						if (j < n) {
							continue out;
						}
					}
					if (j == n)
						break;
				}
				if (tagName == TAG_COMMENT) {
					return readToEndOfComment();
				}
				int c = peek();
				switch (c) {
				case -1:
					return null;
				case ' ':
				case '\t':
				case '\n':
				case '\r':
				case '>':
				case '/':
					break;
				default:
					continue;
				}
				break;
			}
			StringBuffer sb = new StringBuffer();
			if (readToTargetChar(TAG_END, 1000, sb, false, false) < 0)
				return null;
			// discard ">"
			return sb.toString();
		}

		/**
		 * Just peek at the XML element tag name
		 * 
		 * @param input
		 * @return next tag or null if there is no next tag
		 */
		public String peekNextTag() throws IOException {
			if (readToTargetChar(TAG_START, 1000, null, false, false) < 0)
				return null;
			String tag = peekTag(20);
			unread('<');
			// input is AFTER "<"
			return tag;
		}

		/**
		 * Assume the value is something that cannot contain CDATA -- a digit or a simple name. 
		 * DO handle XML comments.
		 * 
		 * @return simple alphanumerics
		 * @throws IOException
		 */
		public String readNonStringValue() throws IOException {
			StringBuffer sb = new StringBuffer();
			if (readToTargetChar(TAG_START, Integer.MAX_VALUE, sb, false, false) < 0)
				return null;
			unread(TAG_START);
			return sb.toString();
		}

		/**
		 * 
		 * Removes CDATA serialization indicators in an XML value <xxxx>value</xxxx> A
		 * streamlined algorithm for using a PushbackReader and a StringBuffer to peek
		 * for a "<![CDATA[" PRE code and its nearest "]]>" POST code and collect only
		 * the characters outside these tags.
		 * 
		 * 1) Read until EOF or a "<" is found.
		 * 
		 * 2) Return null if EOF or peek to see if this is "<![CDATA[".
		 * 
		 * 3) If not "<![CDATA[" goto 8.
		 * 
		 * 4) Read until EOF or a ">" is found.
		 * 
		 * 5) Return null if EOF or check to see if "]]>" was read.
		 * 
		 * 6) If "]]>" was read, then remove "]]", otherwise add the ">" and goto 4.
		 * 
		 * 7) Goto 1.
		 * 
		 * 8) unread the "<" and return the remaining string.
		 * 
		 * The basis for the algorithm is that once "<![CDATA[" is found in a string, it
		 * MUST be followed by a "]]>" somewhere, or this is an error condition
		 * "unterminated XML value"
		 * 
		 * Any sequence of ...>...PRE--POST...PRE--POST...<... can be handled.
		 * 
		 * The algorithm is UTF-8 safe provided the underlying stream has been opened as
		 * UTF-8.
		 * 
		 * @param tagName for termination
		 * @return the cleaned string, or null if the CDATA block is not terminated
		 * @throws IOException
		 * @author Bob Hanson
		 */
		public String readStringValue() throws IOException {
			return readObjectValue(null);
		}

		
		
		
		/**
		 * Peek at the next tag terminating with whitespace or '>'. 
		 * May return a termination tag '/xxxx'.
		 * @param maxChar
		 * @return
		 * @throws IOException
		 */
		private String peekTag(int maxChar) throws IOException {
			StringBuffer sb = new StringBuffer();
			while (--maxChar >= 0) {
				int c = read();
				switch (c) {
				case ' ':
				case '\t':
				case '\n':
				case '\r':
				case '>':
					unread(c);
					break;
				default:
					sb.append((char) c);
					continue;
				}
				break;
			}
			for (int j = sb.length(); --j >= 0;)
				unread(sb.charAt(j));
			return sb.toString();
		}

		/**
		 * Read to the specified character, leaving the position AFTER it, but if there
		 * is a string buffer not adding the character to that.
		 * @param target
		 * @param maxChar
		 * @param sb
		 * @param readComments TODO
		 * @param isCDATA TODO
		 * @param input
		 * @return number of characters added to sb
		 * @throws IOException
		 */
		private int readToTargetChar(int target, int maxChar, StringBuffer sb, boolean readComments, boolean isCDATA)
				throws IOException {
			int n0 = (sb == null ? 0 : sb.length());
			for (int i = 0; i < maxChar; i++) {
				int c = read();
				if (c == target) {
					switch (target) {
					case TAG_END:
					if (!isCDATA && sb != null)
						checkTag(sb, n0);
					break;
					case TAG_START:
						if (!readComments)
							i = skipComment(sb, i);
						break;
					}
					return i;
				}
				if (c == -1)
					break;
				if (sb != null)
					sb.appendCodePoint(c);
			}
			return -1;
		}

		/**
		 * Check opening tag contents for CDATA and comments, 
		 * as they are not allowed anywhere within a tag. 
		 * 
		 * @param sb
		 * @param n0
		 * @throws IOException
		 */
		private void checkTag(StringBuffer sb, int n0) throws IOException {
			if (sb.indexOf(CDATA_OPEN, n0) >= 0)
				throw new IOException("XML invalid CDATA - found in tag");				
			if (sb.indexOf(COMMENT_OPEN, n0) >= 0)
				throw new IOException("XML invalid comment - found in tag");				
		}

		/**
		 * Read the contents of <tag>....</tag>. If a tagName is given, then read through
		 * elements to that tag. Otherwise, just read to the next tag start, which should be 
		 * the closing tag. 
		 * @param tagName
		 * @return
		 * @throws IOException
		 */
		private String readObjectValue(String tagName) throws IOException {
			String endTag = (tagName == null ? null : "/" + tagName);
			// adding one to clear termination character
			int endTagLen = (endTag == null ? 0 : endTag.length() + 1);
			StringBuffer sb = new StringBuffer();
			boolean eof = false;
			// 1,2,3
			while (true) {
				while (!(eof = (readToTargetChar(TAG_START, Integer.MAX_VALUE, sb, false, false) < 0)) && peek() == '!'
						&& peekTag(8).equals(CDATA_TAG)) {
					skip(8);
					// 4, 5, 6
					int nCharsAdded = 0;
					while (!(eof = ((nCharsAdded = readToTargetChar(TAG_END, Integer.MAX_VALUE, sb, false, true)) < 0))
							&& (nCharsAdded < 2 || !endsCDATA(sb))) {
						sb.append((char) TAG_END);
					}
					if (eof)
						break;
					sb.setLength(sb.length() - 2);
					// 7
				}
				if (eof)
					return null;
				if (endTag == null || peekTag(endTagLen).equals(endTag)) 
					break;				
				sb.append((char) TAG_START);
				readToTargetChar(TAG_END, Integer.MAX_VALUE, sb, false, false);
				sb.append((char) TAG_END);
			}
			// 8
			unread(TAG_START);
			return sb.toString();
		}

		/**
		 * 
		 * @param sb
		 * @return true if ]] just before the just-read '>'
		 */
		private static boolean endsCDATA(StringBuffer sb) {
			int n = sb.length();
			return n >= 2 && sb.charAt(--n) == ']' && sb.charAt(--n) == ']';
		}

		/**
		 * Skip <-- -->, throwing an exception if it is improperly placed or terminated
		 * or contains "--" or CDATA.
		 * 
		 * @param sb
		 * @param i
		 * @return updated number of characters added to the StringBuffer
		 * @throws IOException
		 */
		private int skipComment(StringBuffer sb, int i) throws IOException {
			// we are just after the start. Check for "<--" and then skip to the next
			// element after -->.
			String tag = peekTag(3);
			if (!TAG_COMMENT.equals(tag))
				return i;
			read(); //!
			read(); //-
			read(); //-
			readToEndOfComment();
			// add whatever is after the comment up to the next tag start,
			// possibly skipping more comments along the way.
			return i + readToTargetChar(TAG_START, Integer.MAX_VALUE, sb, false, false);
		}

		private String readToEndOfComment() throws IOException {
			int c1, c2 = -1;
			StringBuffer sb = new StringBuffer();
			while ((c1 = read()) >= 0 && c1 != '-' || (c2 = read()) >= 0 && c2 != '-') {
				// continue scanning for -->
				sb.append((char) c1);
				if (c2 >= 0)
					sb.append((char) c2);
				c2 = -1;
			}
			if (c2 < 0 || (c2 = read()) != '>') {
				throw new IOException("Invalid XML comment");
			}
			checkTag(sb, 0);
			return sb.toString();
		}

		private String readNextComment() throws IOException {
			return readNextTag(TAG_COMMENT, Integer.MAX_VALUE);
		}

		/**
		 * Determines whether the specified string requires CDATA tags.
		 * 
		 * Adding \n here because it is just a lot easier to read in the XML that way
		 *
		 * @param text the string
		 * @return <code>true</code> if CDATA tags are required
		 */
		private static boolean requiresCDATA(String text) {
			return (text.indexOf("\"") > 0 //$NON-NLS-1$
					|| text.indexOf("<") > 0 //$NON-NLS-1$
					|| text.indexOf(">") > 0 //$NON-NLS-1$
					|| text.indexOf("&") > 0 //$NON-NLS-1$
					|| text.indexOf("'") > 0);
		}

	}

//	static {
//		String test = "<head><title>testing</title>"
//				+ "<meta name=\"og-profile-acct\" content=\"hansonr@stolaf.edu\"><meta charset=\"UTF-8\">\r\n" + 
//				"<meta content=\"origin\" name=\"referrer\"><link href=\"//www.gstatic.com/images/branding/searchlogo/ico/favicon.ico\" rel=\"icon\">\r\n" + 
//				"<meta content=\"/images/branding/googleg/1x/googleg_standard_color_128dp.png\" itemprop=\"image\">\r\n" + 
//				"\r\n</head>";
//
//		System.out.println(getTagValue(test, "head"));
//		System.out.println(getTagValue(test, "title"));
//		
//		List<String[]> results = getAllTagAttributes(test, "meta", 0, new String[] { "name", "content"});
//		System.out.println(results);
//		
//	}
//	
//	public static void main(String[] args) {
//		// see also test/ai/Cdata.java
//		try {
//			String test = "<test><!-- comment -->here</test>" //
//					+ "<more><!-- c2 --><!-- c2 --></more>" //
//					+ "<!-- </test><test>5</test>10 --><test>0</test>" //
//					+ "<test>three<!-- -->+four</test>" //
//					+ "<test><!--</test>here-->ok</test>"; //
//			
//			String[] comments = getComments(test);
//			
//			XMLParser p = new XMLParser(test);
//			
//			System.out.println(p.readNextTag().equals("test"));
//			System.out.println(p.readStringValue().equals("here"));
//			System.out.println(p.readNextTag("test", 100).equals(""));
//			System.out.println(p.readNonStringValue().equals("0"));
//			System.out.println(p.readNextTag("test", 100).equals(""));
//			System.out.println(p.readNonStringValue().equals("three+four"));
//			System.out.println(p.readNextTag("test", 100).equals(""));
//			System.out.println(p.readNonStringValue().equals("ok"));
//			
//		} catch (Exception e) {
//			e.printStackTrace();
//		}
//	}
	

	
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
