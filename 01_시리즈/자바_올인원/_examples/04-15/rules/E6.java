class A { void f() { for (int i = 0; i < 3; i++) { Runnable r = () -> System.out.println(i); } } }
