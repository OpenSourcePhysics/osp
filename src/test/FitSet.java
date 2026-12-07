package test;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Test to generate all required fixed parameters for a given number of parameters,
 * sorted by bit count.
 * 
 * @author Bob Hanson
 *
 */
class FitSet {
	
	private static List<List<BitSet>> getLevelSets(int n) {
		int top = (1 << n) - 1;
		List<List<BitSet>> levels = new ArrayList<>();
		for (int i = 0; i < n; i++)
			levels.add(new ArrayList<>());
		for (int i = 1; i < top; i++) {
			BitSet bs = BitSet.valueOf(new byte[] {(byte) i});
			levels.get(bs.cardinality()).add(bs);
		}
		return levels;
	}

	public static void showLevels(List<List<BitSet>> levels) {
		for (int i = 0; i < levels.size(); i++) {
			List<BitSet> set = levels.get(i);
			int j = 0;
			for (BitSet fit : set) {
				System.out.println(i + " " + j + " " + strof(fit));
				j++;
			}
			System.out.println();
		}
	}

	private static String strof(BitSet fit) {
		byte[] b = fit.toByteArray();
		String s = "00000000" + Integer.toBinaryString(b[0]);
		return s.substring(s.length() - 8);
	}

	public static void main(String[] args) {
		List<List<BitSet>> levels = FitSet.getLevelSets(4);
		showLevels(levels);
	}

}
