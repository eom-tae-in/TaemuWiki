package moduta;

/** 6부 실습의 도구: 같은 실험을 두 DB에서 차례로 해요. */
class Each {
    interface Body { void run(Service s) throws Exception; }
    static void db(Body body, String... options) throws Exception {
        for (var db : Service.DBS.entrySet()) {
            System.out.println("[" + db.getValue() + "]");
            try (var s = new Service(db.getKey(), "conditional", options)) { body.run(s); }
        }
        System.exit(0);
    }
    /** 이력만 보는 흐름과 먼저 예약하는 흐름에서 같은 실험을 해요. */
    static void flow(Body body) throws Exception {
        for (var db : Service.DBS.entrySet()) for (String flow : new String[]{"history", "reserve"}) {
            System.out.println("[" + db.getValue() + " · " + (flow.equals("history") ? "성공 이력만" : "먼저 예약") + "]");
            try (var s = new Service(db.getKey(), "conditional", "--moduta.flow=" + flow, "--moduta.lease-seconds=2")) { body.run(s); }
        }
        System.exit(0);
    }
    static void say(String format, Object... args) { System.out.printf("  " + format + "%n", args); }
    static void must(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
}
