package fixtures;

public class Counter {
    public int value;

    public Counter(int start) {
        this.value = start;
    }

    public int inc() {
        value++;
        return value;
    }

    public int add(int amount) {
        value += amount;
        return value;
    }

    @Override
    public String toString() {
        return "Counter(" + value + ")";
    }
}
