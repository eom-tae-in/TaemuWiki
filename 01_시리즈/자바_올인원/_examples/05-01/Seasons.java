import java.util.Arrays;

/**
 * 05-01 실습 — enum 기초: values · valueOf · ordinal · name · ==, switch
 *   java Seasons.java
 */
public class Seasons {
    enum Season { SPRING, SUMMER, FALL, WINTER }
    enum Fruit { APPLE, ORANGE }

    static String clothes(Season s) {
        return switch (s) {                                  // default 없이도 모든 상수를 다뤄야 컴파일됨
            case SPRING, FALL -> "가벼운 겉옷";
            case SUMMER -> "반팔";
            case WINTER -> "패딩";
        };
    }

    public static void main(String[] args) {
        Season s = Season.FALL;
        System.out.println("s = " + s + ", name() = " + s.name() + ", ordinal() = " + s.ordinal());
        System.out.println("values() = " + Arrays.toString(Season.values()));
        System.out.println("valueOf(\"WINTER\") = " + Season.valueOf("WINTER") + ", == 비교: " + (Season.valueOf("WINTER") == Season.WINTER));
        try { Season.valueOf("winter"); }
        catch (IllegalArgumentException e) { System.out.println("valueOf(\"winter\") → " + e.getMessage()); }
        System.out.println("SPRING.compareTo(WINTER) = " + Season.SPRING.compareTo(Season.WINTER) + "   ← 선언 순서로 비교");
        System.out.println("clothes(FALL) = " + clothes(s));
        System.out.println("values() == values() ? " + (Season.values() == Season.values()) + "   ← 부를 때마다 새 배열");
        System.out.println("Season.class.getSuperclass() = " + Season.class.getSuperclass() + ", isEnum = " + Season.class.isEnum());
        // Fruit f = Season.SPRING;                          // 컴파일 오류: 타입이 다름
    }
}
