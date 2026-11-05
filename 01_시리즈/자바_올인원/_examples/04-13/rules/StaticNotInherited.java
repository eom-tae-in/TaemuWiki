interface A { static String make() { return "A"; } }
class C implements A { String f() { return make(); } }
class D { String g(C c) { return c.make(); } }
