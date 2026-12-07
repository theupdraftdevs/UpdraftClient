package fixtures;

public final class LambdaSample {
    private LambdaSample() {
    }

    public static int capturedValue(int input) {
        int offset = input + 4;
        Callback callback = value -> value + offset;
        return callback.apply(3);
    }

    public static int staticMethodReference(int input) {
        Callback callback = LambdaSample::twice;
        return callback.apply(input);
    }

    private static int twice(int value) {
        return value * 2;
    }
}
