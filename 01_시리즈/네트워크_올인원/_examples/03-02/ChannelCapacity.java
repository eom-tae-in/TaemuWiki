/** 섀넌의 식 C = W * log2(1 + S/N)으로 회선의 한계를 계산해요. */
public class ChannelCapacity {
    public static void main(String[] args) {
        System.out.println("데시벨과 배수");
        for (double db : new double[]{0, 3, 10, 20, 30, 40})
            System.out.printf("  %4.0f dB = %,.1f배%n", db, ratio(db));

        System.out.println("\n주파수 대역폭과 SNR에 따른 한계 (Mbit/s)");
        double[] widths = {20, 40, 80, 160, 320};
        System.out.print("   SNR   ");
        for (double w : widths) System.out.printf("%8.0fMHz", w);
        System.out.println();
        for (double db : new double[]{0, 10, 20, 30, 40}) {
            System.out.printf("  %3.0f dB  ", db);
            for (double w : widths) System.out.printf("%11.0f", capacity(w * 1e6, db) / 1e6);
            System.out.println();
        }

        System.out.println("\n전화선 (3,100Hz, 35dB)");
        System.out.printf("  한계 %.1f kbit/s%n", capacity(3100, 35) / 1000);
    }

    static double ratio(double db) { return Math.pow(10, db / 10); }

    static double capacity(double hertz, double snrDb) {
        return hertz * Math.log(1 + ratio(snrDb)) / Math.log(2);
    }
}
