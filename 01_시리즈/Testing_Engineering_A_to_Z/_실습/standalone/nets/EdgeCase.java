class EdgeCase {
    static long price(long over) { return over == 0 ? 0 : 200 * (1 + over / 600); }

    public static void main(String[] args) {
        if (price(600) != 200) throw new AssertionError("over=600 expected=200 actual=" + price(600));
    }
}
