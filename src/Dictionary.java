import java.util.Iterator;
import java.util.NoSuchElementException;

// Each entry belongs to a bucket chain and to a list in insertion order.
public final class Dictionary<K, V> {
    private static class Entry<K, V> {
        K key;
        V value;
        Entry<K, V> collision;
        Entry<K, V> before;
        Entry<K, V> after;

        Entry(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }

    private Entry<K, V>[] buckets;
    private Entry<K, V> first;
    private Entry<K, V> last;
    private int size;

    public Dictionary() {
        this.buckets = newArray(8);
        this.first = null;
        this.last = null;
        this.size = 0;
    }

    @SuppressWarnings("unchecked")
    private Entry<K, V>[] newArray(int capacity) {
        return (Entry<K, V>[]) new Entry<?, ?>[capacity];
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    private int bucket(K key) {
        if (key == null) {
            throw new IllegalArgumentException("A key is required.");
        }
        return Math.floorMod(key.hashCode(), buckets.length);
    }

    private Entry<K, V> find(K key) {
        int index = bucket(key);
        Entry<K, V> current = buckets[index];
        while (current != null) {
            if (key.equals(current.key)) {
                return current;
            }
            current = current.collision;
        }
        return null;
    }

    public boolean containsKey(K key) {
        return find(key) != null;
    }

    public V get(K key) {
        return getOrDefault(key, null);
    }

    public V getOrDefault(K key, V fallback) {
        Entry<K, V> current = find(key);
        if (current == null) {
            return fallback;
        }
        return current.value;
    }

    private void addToBucket(Entry<K, V> entry) {
        int index = bucket(entry.key);
        entry.collision = buckets[index];
        buckets[index] = entry;
    }

    // Rebuild the bucket chains by following the unchanged insertion list.
    private void resize() {
        buckets = newArray(2 * buckets.length);
        Entry<K, V> current = first;
        while (current != null) {
            addToBucket(current);
            current = current.after;
        }
    }

    public void put(K key, V value) {
        if (value == null) {
            throw new IllegalArgumentException("A value is required.");
        }
        Entry<K, V> current = find(key);
        if (current != null) {
            current.value = value;
            return;
        }
        if (size + 1 > buckets.length * 3 / 4) {
            resize();
        }
        Entry<K, V> newEntry = new Entry<K, V>(key, value);
        addToBucket(newEntry);
        newEntry.before = last;
        if (last == null) {
            first = newEntry;
        } else {
            last.after = newEntry;
        }
        last = newEntry;
        size++;
    }

    private void removeFromList(Entry<K, V> current) {
        if (current.before == null) {
            first = current.after;
        } else {
            current.before.after = current.after;
        }
        if (current.after == null) {
            last = current.before;
        } else {
            current.after.before = current.before;
        }
    }

    public V remove(K key) {
        int index = bucket(key);
        Entry<K, V> previous = null;
        Entry<K, V> current = buckets[index];
        while (current != null) {
            if (current.key.equals(key)) {
                if (previous == null) {
                    buckets[index] = current.collision;
                } else {
                    previous.collision = current.collision;
                }
                removeFromList(current);
                size--;
                return current.value;
            }
            previous = current;
            current = current.collision;
        }
        return null;
    }

    public Iterable<K> keys() {
        return new Keys();
    }

    private class Keys implements Iterable<K> {
        public Iterator<K> iterator() {
            return new KeyIterator();
        }
    }

    private class KeyIterator implements Iterator<K> {
        private Entry<K, V> current = first;

        public boolean hasNext() {
            return current != null;
        }

        public K next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            K temp = current.key;
            current = current.after;
            return temp;
        }
    }

    public Iterable<V> values() {
        return new Values();
    }

    private class Values implements Iterable<V> {
        public Iterator<V> iterator() {
            return new ValueIterator();
        }
    }

    private class ValueIterator implements Iterator<V> {
        private Entry<K, V> current = first;

        public boolean hasNext() {
            return current != null;
        }

        public V next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            V temp = current.value;
            current = current.after;
            return temp;
        }
    }
}
