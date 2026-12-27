/** Values with the worst possible collisions also exercise negative hash codes. */
public final class DictionaryTest {
    static final class Key {
        final int n;
        Key(int n) { this.n = n; }
        public int hashCode() { return Integer.MIN_VALUE; }
        public boolean equals(Object other) {
            return other instanceof Key && n == ((Key) other).n;
        }
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        Dictionary<Key,Integer> d = new Dictionary<>();
        for (int i = 0; i < 100; i++) d.put(new Key(i), i);
        d.put(new Key(50), 500);
        check(d.get(new Key(50)) == 500 && d.size() == 100);
        check(d.remove(new Key(50)) == 500);
        check(d.remove(new Key(50)) == null && !d.containsKey(new Key(50)));
        check(d.remove(new Key(0)) == 0);
        check(d.remove(new Key(99)) == 99);
        int i = 1;
        for (Key key : d.keys()) {
            if (i == 50) i++;
            check(key.n == i && d.get(key) == i);
            i++;
        }
        check(i == 99);
        for (i = 1; i <= 98; i++) d.remove(new Key(i));
        check(d.isEmpty() && !d.values().iterator().hasNext());
        check(d.getOrDefault(new Key(5), 42) == 42);
        // Mixed buckets must remain searchable after repeated rehashes.
        Dictionary<String,Integer> table = new Dictionary<>();
        for (i = 0; i < 1024; i++) table.put("K" + i, i);
        for (i = 0; i < 1024; i++) check(table.get("K" + i) == i);
        System.out.println("DictionaryTest PASS (collisions, updates, growth, ordered deletion)");
    }
}
