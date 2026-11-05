/**
 * 02-01 실습 1 — 지금 이 자바는 누구일까? (버전·만든 곳·JVM·OS·CPU)
 * 실행: java WhoAmI.java
 */
public class WhoAmI {
    public static void main(String[] args) {
        Runtime.Version v = Runtime.version();
        System.out.println("자바 버전          : " + v + "  (기능 번호 " + v.feature() + ")");
        System.out.println("명세(Java SE) 버전 : " + System.getProperty("java.specification.version"));
        System.out.println("만든 곳(vendor)    : " + System.getProperty("java.vendor"));
        System.out.println("JVM 이름           : " + System.getProperty("java.vm.name"));
        System.out.println("JVM 실행 방식      : " + System.getProperty("java.vm.info"));
        System.out.println("운영체제           : " + System.getProperty("os.name") + " " + System.getProperty("os.version"));
        System.out.println("CPU 종류           : " + System.getProperty("os.arch"));
        System.out.println("설치 위치          : " + System.getProperty("java.home"));
    }
}
