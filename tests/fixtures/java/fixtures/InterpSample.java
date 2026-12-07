package fixtures;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class InterpSample {
    public static int staticCounter;
    public static final long LONG_MAGIC = 0x1122334455667788L;

    public static int add(int a, int b) {
        return a + b;
    }

    public static long mulLong(long a, long b) {
        return a * b;
    }

    public static int sumTo(int n) {
        int sum = 0;
        for (int i = 1; i <= n; i++) {
            sum += i;
        }
        return sum;
    }

    public static int factorial(int n) {
        return n <= 1 ? 1 : n * factorial(n - 1);
    }

    public static int fib(int n) {
        if (n < 2) return n;
        return fib(n - 1) + fib(n - 2);
    }

    public static int switchValue(int x) {
        switch (x) {
            case 1: return 10;
            case 2: return 20;
            case 5: return 50;
            default: return -1;
        }
    }

    public static int stringSwitch(String s) {
        switch (s) {
            case "a": return 1;
            case "bb": return 2;
            default: return 0;
        }
    }

    public static int arraySum(int[] values) {
        int sum = 0;
        for (int value : values) {
            sum += value;
        }
        return sum;
    }

    public static int[] makeArray(int n) {
        int[] values = new int[n];
        for (int i = 0; i < n; i++) {
            values[i] = i * i;
        }
        return values;
    }

    public static int[][] makeMatrix(int n) {
        int[][] matrix = new int[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                matrix[i][j] = i * n + j;
            }
        }
        return matrix;
    }

    public static int matrixSum(int[][] matrix) {
        int sum = 0;
        for (int[] row : matrix) {
            for (int value : row) {
                sum += value;
            }
        }
        return sum;
    }

    public static String concat(String name, int value, long big, double pi) {
        return name + ":" + value + ":" + big + ":" + pi;
    }

    public static String describe(int value) {
        return "value=" + value;
    }

    public static int parseAndDouble(String s) {
        return Integer.parseInt(s) * 2;
    }

    public static int tryCatch(int x) {
        try {
            if (x == 0) {
                throw new IllegalArgumentException("zero");
            }
            return 100 / x;
        } catch (ArithmeticException e) {
            return -1;
        } catch (IllegalArgumentException e) {
            return -2;
        } finally {
            staticCounter++;
        }
    }

    public static int catchCustom(int x) {
        try {
            if (x < 0) {
                throw new IllegalStateException("neg");
            }
            return x;
        } catch (RuntimeException e) {
            return 999;
        }
    }

    public static int counterCreateAndInc(int times) {
        Counter counter = new Counter(5);
        for (int i = 0; i < times; i++) {
            counter.inc();
        }
        counter.add(10);
        return counter.value;
    }

    public static String counterToString(int start) {
        return new Counter(start).toString();
    }

    public static int listSum(int count) {
        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(i);
        }
        int sum = 0;
        for (int i = 0; i < list.size(); i++) {
            sum += list.get(i);
        }
        return sum;
    }

    public static int mapSum(int count) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < count; i++) {
            map.put("k" + i, i);
        }
        int sum = 0;
        for (int i = 0; i < count; i++) {
            sum += map.get("k" + i);
        }
        return sum;
    }

    public static String joinValues(String[] values) {
        StringBuilder builder = new StringBuilder();
        for (String value : values) {
            builder.append(value).append(',');
        }
        return builder.toString();
    }

    public static int staticAccess() {
        staticCounter = 41;
        return ++staticCounter;
    }

    public static long longConstant() {
        return LONG_MAGIC;
    }

    public static int stringLength(String value) {
        return value.length();
    }

    public static char charAt(String value, int index) {
        return value.charAt(index);
    }

    public static double mathRound(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
