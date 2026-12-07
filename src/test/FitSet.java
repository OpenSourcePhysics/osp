package test;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

class FitSet extends BitSet implements Comparable<FitSet> {
	
	
	public FitSet() {
		super();
	}

	@Override
	public int compareTo(FitSet o) {
		return (strof().compareTo(o.strof()));
	}

	private static List<Set<FitSet>> getLevelSets(int n) {
		FitSet bs = new FitSet();
		List<Set<FitSet>> levels = new ArrayList<>();
		for (int i = 0; i < n; i++)
			levels.add(new TreeSet<>());
		createList(bs, n, levels);
		return levels;
	}

	public static void showLevels(List<Set<FitSet>> levels) {
		for (int i = 0; i < levels.size(); i++) {
			Set<FitSet> set = levels.get(i);
			int j = 0;
			for (FitSet fit : set) {
				System.out.println(i + " " + j + " " + fit.strof());
				j++;
			}
			System.out.println();
		}
	}

	private static void createList(FitSet bs, int n, List<Set<FitSet>> levels) {
		for (int i = bs.length(); i < n; i = bs.nextClearBit(i + 1)) {
			FitSet bs2 = (FitSet) bs.clone();
			bs2.set(i);
			int c = bs2.cardinality();
			Set<FitSet> e;
			if (c == n || (e = levels.get(c)) == null || e.contains(bs2))
				continue;
			e.add(bs2);
			createList(bs2, n, levels);
		}
	}

	public String strof() {
		byte[] b = toByteArray();
		String s = "00000000" + Integer.toBinaryString(b[0]);
		return s.substring(s.length() - 8);
	}
	
	public static void main(String[] args) {
		int n = 4;
		List<Set<FitSet>> levels = FitSet.getLevelSets(n);
		FitSet.showLevels(levels);
	}

}
