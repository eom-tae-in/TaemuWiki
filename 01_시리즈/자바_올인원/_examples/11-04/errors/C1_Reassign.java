import java.util.function.*;
class C1_Reassign { void m() { int n = 1; Supplier<Integer> s = () -> n; n = 2; } }
