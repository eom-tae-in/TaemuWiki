public class Quiz {
    static void where(String tag, StackWalker sw) {
        System.out.println(tag + " " + sw.walk(s -> s.map(StackWalker.StackFrame::getMethodName).toList()));
    }
    static void viaReflection() { where("리플렉션", StackWalker.getInstance()); }

    public static void main(String[] args) throws Exception {
        Runnable r = () -> where("기본", StackWalker.getInstance());
        r.run();
        Runnable h = () -> where("숨김포함", StackWalker.getInstance(StackWalker.Option.SHOW_HIDDEN_FRAMES));
        h.run();
        Quiz.class.getDeclaredMethod("viaReflection").invoke(null);
    }
}
