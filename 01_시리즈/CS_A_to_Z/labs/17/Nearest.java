import java.util.*;
import java.util.regex.Pattern;

/** 가까운 자전거 찾기가 느려요. 어디에서 CPU를 쓰는지 짐작하기 전에 프로파일러에게 물어봐요. */
public class Nearest {
    record Bike(String id, double x, double y) {}
    static final Pattern ID = Pattern.compile("[AB]\\d+");
    // region slow
    static double distance(Bike b, double x, double y) { double dx = b.x - x, dy = b.y - y; return Math.sqrt(dx * dx + dy * dy); }
    static boolean validSlow(Bike b) { return b.id.matches("[AB]\\d+"); }              // 부를 때마다 정규식을 새로 만들어요
    static boolean validFast(Bike b) { return ID.matcher(b.id).matches(); }           // 한 번 만든 것을 써요
    // endregion
    static Bike nearest(List<Bike> bikes, double x, double y, boolean slow) {
        Bike best = null; double min = Double.MAX_VALUE;
        for (Bike b : bikes) { if (!(slow ? validSlow(b) : validFast(b))) continue; double d = distance(b, x, y); if (d < min) { min = d; best = b; } }
        return best;
    }
    public static void main(String[] args) {
        boolean slow = args[0].equals("slow"); Random r = new Random(1); List<Bike> bikes = new ArrayList<>(); for (int i = 0; i < 5_000; i++) bikes.add(new Bike("B" + i, r.nextDouble(), r.nextDouble()));
        long check = 0, end = System.nanoTime() + 5_000_000_000L; List<Long> times = new ArrayList<>();
        while (System.nanoTime() < end) { long t = System.nanoTime(); check += nearest(bikes, r.nextDouble(), r.nextDouble(), slow).hashCode(); times.add(System.nanoTime() - t); }
        int skip = times.size() / 5; List<Long> warm = new ArrayList<>(times.subList(skip, times.size())); Collections.sort(warm);
        System.out.printf("%s  첫 호출 %.1fms, 예열 뒤 중앙값 %.2fms, 5초에 %,d번%s%n", slow ? "matches()" : "Pattern  ", times.getFirst() / 1e6, warm.get(warm.size() / 2) / 1e6, times.size(), check == 42 ? " " : "");
    }
}
