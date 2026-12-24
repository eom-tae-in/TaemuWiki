import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;

public class UnlockProbe {
    enum Scene { ACK, LOST_KNOWN, LOST_UNKNOWN, NOT_DELIVERED }
    enum Result { OPENED, PENDING }

    interface Device {
        void send(String command) throws TimeoutException;
        Result lookup(String command);
    }

    static final class Fake implements Device {
        final Scene scene;
        final List<String> sent = new ArrayList<>();
        final List<String> queried = new ArrayList<>();
        int effects;

        Fake(Scene scene) { this.scene = scene; }

        public void send(String command) throws TimeoutException {
            sent.add(command);
            if (scene != Scene.NOT_DELIVERED) effects++;
            if (scene != Scene.ACK) throw new TimeoutException("no reply");
        }

        public Result lookup(String command) {
            queried.add(command);
            boolean confirmed = scene == Scene.LOST_KNOWN && sent.contains(command);
            return confirmed ? Result.OPENED : Result.PENDING;
        }
    }

    static Result open(Device device, String id, boolean blindRetry) {
        try {
            device.send(id);
            return Result.OPENED;
        } catch (TimeoutException missing) {
            if (blindRetry) {
                try {
                    device.send(id);
                    return Result.OPENED;
                } catch (TimeoutException again) {
                    // The outcome is still unknown.
                }
            }
            return device.lookup(id);
        }
    }

    record Case(Scene scene, Result expected, int effects, int queries) {}

    public static void main(String[] args) {
        boolean blindRetry = args.length > 0 && args[0].equals("retry");
        var cases = List.of(
            new Case(Scene.ACK, Result.OPENED, 1, 0),
            new Case(Scene.LOST_KNOWN, Result.OPENED, 1, 1),
            new Case(Scene.LOST_UNKNOWN, Result.PENDING, 1, 1),
            new Case(Scene.NOT_DELIVERED, Result.PENDING, 0, 1)
        );
        for (Case c : cases) {
            var fake = new Fake(c.scene());
            var actual = open(fake, "D1", blindRetry);
            var expectedQueries = c.queries() == 0 ? List.<String>of() : List.of("D1");
            if (actual != c.expected() || fake.effects != c.effects()
                    || !fake.sent.equals(List.of("D1"))
                    || !fake.queried.equals(expectedQueries)) {
                throw new AssertionError(c.scene() + " result=" + actual
                    + " effects=" + fake.effects + " sent=" + fake.sent
                    + " queries=" + fake.queried);
            }
            System.out.printf("%s %s effects=%d%n", c.scene(), actual, fake.effects);
        }
    }
}
