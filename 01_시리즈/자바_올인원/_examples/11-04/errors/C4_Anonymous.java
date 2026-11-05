class C4_Anonymous { void m() { int n = 1; n++; Runnable r = new Runnable() { public void run() { System.out.println(n); } }; } }
