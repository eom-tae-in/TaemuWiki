// multi-catch 변수는 암묵적으로 final
class R2 {
    void t() {
        try { Integer.parseInt("x"); }
        catch (NumberFormatException | ArithmeticException e) { e = new ArithmeticException(); }
    }
}
