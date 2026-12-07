package fixtures.loader;

public class OrderLog {
    public static String log = "";

    public static void record(String value) {
        log = log + value + ";";
    }
}
