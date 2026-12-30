import java.util.*;

/** 앱마다 안에 캐시를 둔 가게에서 앱을 늘릴 때 DB가 받는 읽기를 흉내 내요.   java Cold.java 처음_앱_수 늘린_앱_수 1초의_요청 기억하는_초 [shared]
    상품 10,000개 가운데 앞쪽일수록 많이 봐요(지프 분포). 120초까지 돌리다가 늘려요. shared면 캐시 하나를 모두가 함께 써요 */
class Cold {
    public static void main(String[] a) {
        int before = Integer.parseInt(a[0]), after = Integer.parseInt(a[1]), rate = Integer.parseInt(a[2]), keep = Integer.parseInt(a[3]), goods = 10_000; boolean shared = a.length > 4;
        double[] upto = new double[goods]; double sum = 0; for (int k = 0; k < goods; k++) upto[k] = sum += 1.0 / (k + 1);
        var r = new Random(29); var fresh = new double[after][goods]; for (var f : fresh) Arrays.fill(f, -1e9); int[] reads = new int[300];
        for (int s = 0; s < 300; s++) for (int q = 0; q < rate; q++) {
            double now = s + (double) q / rate; int k = Arrays.binarySearch(upto, r.nextDouble() * sum); k = Math.min(goods - 1, k < 0 ? -k - 1 : k);
            int app = shared ? 0 : r.nextInt(s < 120 ? before : after); if (now - fresh[app][k] > keep) { fresh[app][k] = now; reads[s]++; }
        }
        System.out.printf("앱 %d개일 때 1초에 %.0f번 | 늘린 첫 1초 %d번, 첫 10초 평균 %.0f번 | 앱 %d개로 자리 잡은 뒤 %.0f번%n", before, Arrays.stream(reads, 60, 120).average().orElse(0), reads[120], Arrays.stream(reads, 120, 130).average().orElse(0), after, Arrays.stream(reads, 240, 300).average().orElse(0));
    }
}
