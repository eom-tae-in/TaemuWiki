/** 04-16 🔬 — new Object() 하나의 크기: 실행 중 다른 터미널에서 jcmd <pid> GC.class_histogram | grep "java.lang.Object " */
public class ObjectSize { public static void main(String[] a) throws Exception { Object[] xs = new Object[1_000_000]; for (int i = 0; i < xs.length; i++) xs[i] = new Object(); System.out.println("ready"); Thread.sleep(6000); System.out.println(xs.length); } }
