/** 참조를 넘긴 뒤 객체를 바꾸는 경우와, 지역 변수만 다시 대입하는 경우예요. */
public class Passing {
    // region code
    static class Bike { String status = "AVAILABLE"; int version = 7; }

    static void change(Bike b)   { b.status = "HELD"; b.version = b.version + 1; }

    static void reassign(Bike b) { b = new Bike(); b.status = "HELD"; }

    static void number(int n)    { n = n + 1; }
    // endregion

    // region main
    public static void main(String[] args) {
        Bike b17 = new Bike();
        number(b17.version);
        System.out.println("number 뒤    " + b17.status + ", " + b17.version);
        reassign(b17);
        System.out.println("reassign 뒤  " + b17.status + ", " + b17.version);
        change(b17);
        System.out.println("change 뒤    " + b17.status + ", " + b17.version);
        Bike same = b17;
        same.version = 100;
        System.out.println("별명으로 바꾼 뒤 " + b17.version + ", 같은 객체인가? " + (same == b17));
    }
    // endregion
}
