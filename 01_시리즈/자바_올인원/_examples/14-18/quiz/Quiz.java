public class Quiz {
    static final ScopedValue<String> USER = ScopedValue.newInstance();
    static final ScopedValue<Integer> LEVEL = ScopedValue.newInstance();

    public static void main(String[] args) throws Exception {
        String r = ScopedValue.where(USER, "alice").where(LEVEL, 1).call(() -> {
            String inner = ScopedValue.where(LEVEL, 2).call(() -> USER.get() + LEVEL.get());
            return inner + " " + USER.get() + LEVEL.get();
        });
        String npe;
        try { USER.orElse(null); npe = "ok"; } catch (NullPointerException e) { npe = "NPE"; }
        System.out.println(r + " " + USER.isBound() + " " + LEVEL.orElse(0) + " " + npe);
    }
}
