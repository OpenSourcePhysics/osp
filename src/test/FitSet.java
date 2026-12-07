package test;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Test to generate all required fixed parameters for a given number of
 * parameters, sorted by bit count. Output: <code>

1 0 00000001
1 1 00000010
1 2 00000100
1 3 00001000

2 0 00000011
2 1 00000101
2 2 00000110
2 3 00001001
2 4 00001010
2 5 00001100

3 0 00000111
3 1 00001011
3 2 00001101
3 3 00001110


 * </code>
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
			BitSet bs = BitSet.valueOf(new byte[] { (byte) i });
			levels.get(bs.cardinality()).add(bs);
		}
		return levels;
	}

	public static void showLevels(List<List<BitSet>> levels) {
		for (int i = 0; i < levels.size(); i++) {
			List<BitSet> set = levels.get(i);
			for (int j = 0; j < set.size(); j++) {
				System.out.println(i + " " + j + " " + strof(set.get(j)));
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
