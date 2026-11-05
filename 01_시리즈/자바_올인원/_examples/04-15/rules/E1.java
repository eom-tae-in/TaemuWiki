class A { void f() { int n = 0; n++; Runnable r = () -> System.out.println(n); } }
