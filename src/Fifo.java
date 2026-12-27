import java.util.Iterator;

// FIFO queue. Enqueue at the tail and dequeue at the head.
public final class Fifo<E> implements Iterable<E> {
    private LinkedList<E> list;

    public Fifo() {
        this.list = new LinkedList<E>();
    }

    public void enqueue(E value) {
        list.addLast(value);
    }

    public E dequeue() {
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

    public void add(E value) {
        enqueue(value);
    }

    public E remove() {
        return dequeue();
    }

    public boolean remove(E value) {
        return list.remove(value);
    }

    // Return an unloaded bag to the front so it can be loaded again.
    void restoreFront(E value) {
        list.addFirst(value);
    }

    public Fifo<E> copy() {
        Fifo<E> result = new Fifo<E>();
        result.list = list.copy();
        return result;
    }

    public Iterator<E> iterator() {
        return list.iterator();
    }
}
