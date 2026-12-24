public class FeeProbe {
    static long fee(long overSeconds, boolean fixed) {
        if (overSeconds < 0) throw new IllegalArgumentException("overSeconds");
        if (overSeconds == 0) return 0;
        long blocks = fixed ? 1 + (overSeconds - 1) / 600
                            : 1 + overSeconds / 600;
        return 200 * blocks;
    }

    public static void main(String[] args) {
        String mode = args.length == 0 ? "weak" : args[0];
        boolean fixed = switch (mode) {
            case "weak", "red" -> false;
            case "green" -> true;
            default -> throw new IllegalArgumentException("weak | red | green");
        };
        long[][] examples = {
            {0, 0}, {1, 200}, {599, 200}, {601, 400},
            {600, 200}, {1199, 400}, {1200, 400}, {1201, 600}
        };
        int count = mode.equals("weak") ? 4 : examples.length;
        for (int i = 0; i < count; i++) {
            long seconds = examples[i][0];
            long expected = examples[i][1];
            long actual = fee(seconds, fixed);
            if (actual != expected) {
                throw new AssertionError("over=" + seconds
                    + " expected=" + expected + " actual=" + actual);
            }
        }
        System.out.printf("%s PASS %d/%d%n", mode, count, count);
    }
}
