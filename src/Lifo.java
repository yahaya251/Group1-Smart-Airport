import java.util.Iterator;

// LIFO stack. The head of the linked list is the top of this stack.
public final class Lifo<E> implements Iterable<E> {
    private LinkedList<E> list;

    public Lifo() {
        this.list = new LinkedList<E>();
    }

    public void push(E value) {
        list.addFirst(value);
    }

    public E pop() {
        return list.removeFirst();
    }

    public E peek() {
        return list.peek();
    }

    public boolean isEmpty() {
        return list.isEmpty();
    }

    public int size() {
        return list.size();
    }

    public boolean remove(E value) {
        return list.remove(value);
    }

    public Lifo<E> copy() {
        Lifo<E> result = new Lifo<E>();
        result.list = list.copy();
        return result;
    }

    public Iterator<E> iterator() {
        return list.iterator();
    }
}
