package lab;

// region java
public final class Clock {
    public static String partOfDay(int hour) { return hour < 18 ? "낮" : "저녁"; }

    static String host() { return new Guest("주인").getName(); }   // 자바에서 코틀린 클래스를 쓴다
}
// endregion
