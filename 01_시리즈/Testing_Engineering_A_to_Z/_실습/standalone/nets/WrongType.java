class WrongType {
    static long price(long over) { return over == 0 ? 0 : 200 * (1 + (over - 1) / 600); }
    static int total(long over) { return price(over); }      // long을 int에 담으려 해요
}
