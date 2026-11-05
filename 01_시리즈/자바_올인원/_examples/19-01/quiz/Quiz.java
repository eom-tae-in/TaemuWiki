public class Quiz {
    static class Inner {}

    public static void main(String[] args) {
        class Local {}
        Object anon = new Object() {};
        Class<?>[] cs = { Inner.class, Local.class, anon.getClass(), Inner[].class, int[][].class };
        for (Class<?> c : cs)
            System.out.println(c.getName() + " | " + c.getSimpleName() + " | " + c.getCanonicalName());
    }
}
