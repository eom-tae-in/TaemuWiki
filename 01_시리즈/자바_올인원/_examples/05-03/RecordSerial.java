import java.io.*;

/**
 * 05-03 🔬 — record는 역직렬화할 때도 표준 생성자를 거친다 (일반 클래스는 생성자를 건너뜀)
 *   java RecordSerial.java
 */
public class RecordSerial {
    record Temp(int celsius) implements Serializable {
        Temp {
            System.out.println("    record 표준 생성자 실행: " + celsius);
            if (celsius < -273) throw new IllegalArgumentException("절대영도 미만");
        }
    }
    static class OldTemp implements Serializable {
        final int celsius;
        OldTemp(int c) {
            System.out.println("    일반 클래스 생성자 실행: " + c);
            if (c < -273) throw new IllegalArgumentException("절대영도 미만");
            celsius = c;
        }
    }

    static Object roundTrip(Object o) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bos)) { out.writeObject(o); }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bos.toByteArray()))) { return in.readObject(); }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("record 만들기:");
        Temp t = new Temp(25);
        System.out.println("record 역직렬화:");
        System.out.println("  → " + roundTrip(t));
        System.out.println("일반 클래스 만들기:");
        OldTemp o = new OldTemp(25);
        System.out.println("일반 클래스 역직렬화:");
        System.out.println("  → celsius=" + ((OldTemp) roundTrip(o)).celsius + "   ← 생성자(검증)가 안 불림");
    }
}
