package quality.answers;

/** 연습문제 34. 6살까지와 65살부터는 무료예요. */
public class BusFare {
    // #region fare
    public static int price(int age) {
        if (age <= 6) return 0;
        if (age >= 65) return 0;
        return 1_500;
    }
    // #endregion
}
