import java.util.Comparator;
import java.util.Iterator;
import java.util.NoSuchElementException;

// The smallest item is at index 0. Each parent comes before or ties its children.
public final class MinHeap<E> implements Iterable<E> {
    private E[] arr;
    private int size;
    private Comparator<? super E> order;

    public MinHeap(Comparator<? super E> order) {
        if (order == null) {
            throw new IllegalArgumentException("Missing comparator");
        }
        this.order = order;
        this.arr = newArray(8);
        this.size = 0;
    }

    @SuppressWarnings("unchecked")
    private E[] newArray(int capacity) {
        return (E[]) new Object[capacity];
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public E peek() {
        if (isEmpty()) {
            return null;
        }
        return arr[0];
    }

    private void swap(int i, int j) {
        E temp = arr[i];
        arr[i] = arr[j];
        arr[j] = temp;
    }

    private void siftUp(int currentIndex) {
        while (currentIndex > 0) {
            int parentIndex = (currentIndex - 1) / 2;
            if (order.compare(arr[currentIndex], arr[parentIndex]) >= 0) {
                break;
            }
            swap(currentIndex, parentIndex);
            currentIndex = parentIndex;
        }
    }

    private void siftDown(int currentIndex) {
        while (currentIndex < size / 2) {
            int leftChildIndex = 2 * currentIndex + 1;
            int rightChildIndex = 2 * currentIndex + 2;
            int minIndex = leftChildIndex;
            if (rightChildIndex < size) {
                if (order.compare(arr[rightChildIndex], arr[leftChildIndex]) < 0) {
                    minIndex = rightChildIndex;
                }
            }
            if (order.compare(arr[currentIndex], arr[minIndex]) <= 0) {
                break;
            }
            swap(currentIndex, minIndex);
            currentIndex = minIndex;
        }
    }

    public void add(E newObject) {
        if (newObject == null) {
            throw new IllegalArgumentException("Null element");
        }
        if (size == arr.length) {
            E[] larger = newArray(2 * arr.length);
            for (int i = 0; i < size; i++) {
                larger[i] = arr[i];
            }
            arr = larger;
        }
        arr[size] = newObject;
        size++;
        siftUp(size - 1);
    }

    public E remove() {
        if (isEmpty()) {
            return null;
        }
        E removedObject = arr[0];
        removeAt(0);
        return removedObject;
    }

    public boolean remove(E value) {
        for (int i = 0; i < size; i++) {
            if (arr[i].equals(value)) {
                removeAt(i);
                return true;
            }
        }
        return false;
    }

    // After a cancellation the replacement may have to move up or down.
    private void removeAt(int index) {
        size--;
        arr[index] = arr[size];
        arr[size] = null;
        if (index == size) {
            return;
        }
        int parentIndex = (index - 1) / 2;
        if (index > 0 && order.compare(arr[index], arr[parentIndex]) < 0) {
            siftUp(index);
        } else {
            siftDown(index);
        }
    }

    public MinHeap<E> copy() {
        MinHeap<E> result = new MinHeap<E>(order);
        if (size > result.arr.length) {
            result.arr = newArray(size);
        }
        for (int i = 0; i < size; i++) {
            result.arr[i] = arr[i];
        }
        result.size = size;
        return result;
    }

    // An iterator visits array order. Remove from a copy for priority order.
    public Iterator<E> iterator() {
        return new HeapIterator();
    }

    private class HeapIterator implements Iterator<E> {
        private int index = 0;

        public boolean hasNext() {
            return index < size;
        }

        public E next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            E temp = arr[index];
            index++;
            return temp;
        }
    }
}
