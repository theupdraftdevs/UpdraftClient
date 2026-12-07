package fixtures;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Small class used by the JavaScript parser/interpreter tests. It deliberately
 * exercises modified UTF-8 (NUL + supplementary characters), wide constants,
 * branches, loops, static state and object construction.
 */
@fixtures.Marker(value = "class", count = 7)
public class ParserSample {

    public static final String WITH_NUL = "a\u0000b";
    public static final String WITH_EMOJI = "caf\u00e9 \uD83D\uDE03";
    public static final long BIG = 0x1122334455667788L;
    public static final double PI_ISH = 3.141592653589793D;

    public static int counter;
    public static String lastValue = "";

    private final int value;

    public ParserSample(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }

    public static int add(int a, int b) {
        return a + b;
    }

    public static int sumTo(int limit) {
        int total = 0;
        for (int i = 0; i <= limit; i++) {
            total += i;
        }
        return total;
    }

    public static String classify(int number) {
        if (number < 0) {
            return "negative";
        } else if (number == 0) {
            return "zero";
        } else if (number < 10) {
            return "small";
        }
        return "large";
    }

    @Marker(value = "method", count = 2)
    public static String makeGreeting(String name) {
        return "Hello, " + name + "!";
    }

    public static int switchy(int value) {
        switch (value) {
            case 1:
                return 10;
            case 2:
                return 20;
            case 5:
                return 50;
            default:
                return -1;
        }
    }
}
