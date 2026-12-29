/** 조건문 하나로 끝나는 버전이에요. 지역마다 다른 것이 "동시에 몇 대"뿐일 때예요. */
public class Rental {
    static int maxActive(String region) {
        return region.equals("B") ? 2 : 1;
    }

    static boolean canRent(String region, int active) {
        return active < maxActive(region);
    }
}
