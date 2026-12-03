package test.ai;

import org.opensourcephysics.controls.XMLControlElement;

public class Cdata {
    public static void main(String[] args) {
    	
        String[][] values = {
                {"terminator", "x]]></property>y"},
                {"unicode", " a<!\u3456test>"},
            {"marker", "a<![CDATA[b"},
            {"multiline", "note]]></property>\n<property name=\"injected\" type=\"int\">7</property>\nend"},
            {"after", "kept"},
        };
        XMLControlElement saved = new XMLControlElement();
        for (String[] v : values) {
            saved.setValue(v[0], v[1]);
        }
        String xml = saved.toXML();
        System.out.println(xml);

        XMLControlElement loaded = new XMLControlElement();
        loaded.readXML(xml);
        System.out.println("failedToRead: " + loaded.failedToRead());
        System.out.println("property names: " + loaded.getPropertyNames());
        for (String[] v : values) {
            String result;
            try {
                result = quote(loaded.getString(v[0]));
            } catch (RuntimeException e) {
                result = e.toString();
            }
            boolean isOK = quote(v[1]).equals(result);
            String msg = v[0] + ": OK? " + isOK + "\n"
            		+ "saved  " + quote(v[1])+ "\n"
            		+ "loaded " + result;
            showMessage(msg, isOK);
        }
        int i = loaded.getInt("injected");
        String msg = "injected: getInt -> " + i;
        showMessage(msg, (i == Integer.MIN_VALUE));
    }

    private static void showMessage(String msg, boolean isOK) {
        if (isOK)
            System.out.println(msg);
        else
        	System.err.println(msg);
	}

	private static String quote(String s) {
        return s == null ? "null" : "\"" + s.replace("\n", "\\n") + "\"";
    }
}