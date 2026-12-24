public class LocalProbe {
    record Ticket(long epoch, int version, String state, long sourceSecond) {}
    static class Local {
        long epoch;
        int floor;
        Ticket saved;

        void observe(int version) {
            if (version > floor) {
                floor = version;
                epoch++;
                saved = null;
            }
        }

        void reconnect() {
            epoch++;
            saved = null;
        }

        boolean fill(Ticket t, long now) {
            if (t.epoch() != epoch || t.version() < floor
                    || now < t.sourceSecond() || now - t.sourceSecond() >= 30)
                return false;
            if (saved != null && saved.version() == t.version()
                    && !saved.state().equals(t.state())) return false;
            floor = t.version();
            saved = t;
            return true;
        }

        String read(long now) {
            if (saved == null || now < saved.sourceSecond()
                    || now - saved.sourceSecond() >= 30) return "MISS";
            return saved.state();
        }
    }

    public static void main(String[] args) {
        var local = new Local();
        var before = new Ticket(local.epoch, 7, "AVAILABLE", 0);
        local.observe(8);
        boolean stale = local.fill(before, 1);
        var inflight = new Ticket(local.epoch, 8, "HELD", 2);
        local.reconnect();
        boolean oldEpoch = local.fill(inflight, 3);
        var current = new Ticket(local.epoch, 8, "HELD", 2);
        boolean accepted = local.fill(current, 29);
        if (stale || oldEpoch || !accepted || !"HELD".equals(local.read(31))
                || !"MISS".equals(local.read(32))) throw new AssertionError();
        System.out.println("stale=false oldEpoch=false at31=HELD at32=MISS");
    }
}
