import java.util.Comparator;
import java.util.Iterator;
import java.util.NoSuchElementException;

/** No test library or JVM assertion flag required. */
public final class StructureTest {
    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static void expectOrder(Iterable<?> values, Object... expected) {
        Iterator<?> it = values.iterator();
        for (Object value : expected) {
            check(it.hasNext() && value.equals(it.next()), "Expected " + value);
        }
        check(!it.hasNext(), "Unexpected extra element");
        try {
            it.next();
            throw new AssertionError("Exhausted iterator returned a value");
        } catch (NoSuchElementException expectedEnd) {
            // Iterator.next() must signal exhaustion.
        }
    }

    private static void rejectNull(Runnable addNull) {
        try {
            addNull.run();
            throw new AssertionError("Accepted a null element");
        } catch (IllegalArgumentException expected) {
            // Null is reserved for empty peek/remove.
        }
    }

    private static void listTest() {
        LinkedList<String> list = new LinkedList<>();
        check(list.remove() == null && list.peek() == null, "Empty chain");
        rejectNull(() -> list.add(null));
        rejectNull(() -> list.addFirst(null));
        list.addFirst("B");
        list.addFirst("A");
        list.add("C");
        LinkedList<String> snapshot = list.copy();
        check(list.remove("C") && !list.remove("C"), "Tail removal");
        list.add("D");
        expectOrder(list, "A", "B", "D");
        expectOrder(snapshot, "A", "B", "C");
        check(list.remove("A") && list.remove("B") && list.remove("D"), "Drain");
        check(list.isEmpty() && list.size() == 0, "Reset head and tail");
        list.add("E");
        check("E".equals(list.remove()) && list.isEmpty(), "Reuse after drain");
    }

    private static void queueAndStackTest() {
        Fifo<Integer> queue = new Fifo<>();
        Lifo<Integer> stack = new Lifo<>();
        rejectNull(() -> queue.add(null));
        rejectNull(() -> stack.push(null));
        for (int n : new int[] {1, 2, 3, 2, 4}) {
            queue.add(n);
            stack.push(n);
        }
        Fifo<Integer> savedQueue = queue.copy();
        Lifo<Integer> savedStack = stack.copy();
        check(queue.remove(2) && stack.remove(2), "Remove first matching value");
        expectOrder(queue, 1, 3, 2, 4);
        expectOrder(stack, 4, 3, 2, 1);
        check(queue.size() == 4 && stack.size() == 4, "Size after cancellation");
        check(queue.peek() == 1 && queue.remove() == 1, "FIFO");
        check(stack.peek() == 4 && stack.pop() == 4, "LIFO");
        expectOrder(savedQueue, 1, 2, 3, 2, 4);
        expectOrder(savedStack, 4, 2, 3, 2, 1);
        while (!queue.isEmpty()) queue.remove();
        while (!stack.isEmpty()) stack.pop();
        check(queue.remove() == null && stack.pop() == null, "Empty removals");
    }

    private static void heapTest() {
        MinHeap<Integer> heap = new MinHeap<>(Comparator.naturalOrder());
        rejectNull(() -> heap.add(null));
        check(heap.peek() == null && heap.remove() == null, "Empty heap");
        // Deleting 12 replaces it with 3, which must rise above its new parent 10.
        for (int n : new int[] {1, 10, 2, 12, 11, 4, 3}) heap.add(n);
        MinHeap<Integer> saved = heap.copy();
        check(heap.remove(12) && !heap.remove(12), "Cancel an interior entry");
        expectOrder(heap, 1, 3, 2, 10, 11, 4);
        expectOrder(saved, 1, 10, 2, 12, 11, 4, 3);
        for (int n : new int[] {1, 2, 3, 4, 10, 11}) {
            check(heap.peek() == n && heap.remove() == n, "Minimum " + n);
        }
        // Exercise multiple resizes, duplicate values and a reversed comparator.
        MinHeap<Integer> largest = new MinHeap<>(Comparator.reverseOrder());
        for (int n = 0; n < 100; n++) largest.add(n / 2);
        check(largest.remove(49) && largest.size() == 99, "Remove one equal key");
        for (int n = 98; n >= 0; n--) check(largest.remove() == n / 2, "Descending");
        check(largest.isEmpty(), "Drain heap");
    }

    public static void main(String[] args) {
        listTest();
        queueAndStackTest();
        heapTest();
        System.out.println("StructureTest PASS (LinkedList, Fifo, Lifo, MinHeap)");
    }
}
