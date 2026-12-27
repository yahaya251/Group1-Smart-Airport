import java.util.Iterator;
import java.util.NoSuchElementException;

// A singly linked list. The first node is head and the last node is tail.
public final class LinkedList<E> implements Iterable<E> {
    private static class Node<E> {
        E element;
        Node<E> next;

        Node(E element) {
            if (element == null) {
                throw new IllegalArgumentException("Null element");
            }
            this.element = element;
            this.next = null;
        }
    }

    private Node<E> head;
    private Node<E> tail;
    private int size;

    public LinkedList() {
        this.head = null;
        this.tail = null;
        this.size = 0;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    public void addFirst(E element) {
        Node<E> newNode = new Node<E>(element);
        newNode.next = head;
        head = newNode;
        if (tail == null) {
            tail = head;
        }
        size++;
    }

    public void addLast(E element) {
        Node<E> newNode = new Node<E>(element);
        if (tail == null) {
            head = newNode;
        } else {
            tail.next = newNode;
        }
        tail = newNode;
        size++;
    }

    public void add(E element) {
        addLast(element);
    }

    public E peek() {
        if (isEmpty()) {
            return null;
        }
        return head.element;
    }

    public E removeFirst() {
        if (isEmpty()) {
            return null;
        }
        Node<E> temp = head;
        head = head.next;
        size--;
        if (head == null) {
            tail = null;
        }
        return temp.element;
    }

    public E remove() {
        return removeFirst();
    }

    // Remove the first matching element without disturbing the others.
    public boolean remove(E element) {
        Node<E> previous = null;
        Node<E> current = head;
        while (current != null) {
            if (current.element.equals(element)) {
                if (current == head) {
                    removeFirst();
                } else {
                    previous.next = current.next;
                    if (current == tail) {
                        tail = previous;
                    }
                    size--;
                }
                return true;
            }
            previous = current;
            current = current.next;
        }
        return false;
    }

    public LinkedList<E> copy() {
        LinkedList<E> result = new LinkedList<E>();
        Node<E> current = head;
        while (current != null) {
            result.addLast(current.element);
            current = current.next;
        }
        return result;
    }

    // Visit the nodes from head to tail without deleting them.
    public Iterator<E> iterator() {
        return new ListIterator();
    }

    private class ListIterator implements Iterator<E> {
        private Node<E> current = head;

        public boolean hasNext() {
            return current != null;
        }

        public E next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            E temp = current.element;
            current = current.next;
            return temp;
        }
    }
}
