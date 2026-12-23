package gr

import groovy.transform.CompileStatic

class Poly {
    static f(x) { x * x + 3 * x - 7 }
    static long sum(int n) { long s = 0; for (int i = 0; i < n; i++) s += f(i % 1000); s }
    static add(x) { x + 1 }

    @CompileStatic static int fs(int x) { x * x + 3 * x - 7 }
    @CompileStatic static long sumStatic(int n) { long s = 0; for (int i = 0; i < n; i++) s += fs(i % 1000); s }
}
