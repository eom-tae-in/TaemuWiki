public class Quiz {
    static int shared = 0;

    public static void main(String[] args) throws Exception {
        Runnable r = () -> {
            int local = 0;
            for (int i = 0; i < 3; i++) local++;
            synchronized (Quiz.class) { shared += local; }
        };
        Thread a = new Thread(r), b = new Thread(r);
        a.start(); b.start(); a.join(); b.join();
        System.out.println(shared + " " + String.class.getClassLoader() + " "
                + Quiz.class.getClassLoader().getName() + " " + ClassLoader.getPlatformClassLoader().getParent());
    }
}
