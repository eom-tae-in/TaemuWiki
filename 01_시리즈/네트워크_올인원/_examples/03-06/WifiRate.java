/** 한 기호에 싣는 비트 수를 기호 하나의 시간으로 나눠 Wi-Fi의 표준 속도(PHY rate)를 계산해요. */
public class WifiRate {
    /** 부반송파 수 x 부반송파당 비트 x 부호율 x 공간 스트림 / 기호 시간(마이크로초) = Mbit/s */
    static double rate(int subcarriers, int bits, double coding, int streams, double symbolUs) {
        return subcarriers * bits * coding * streams / symbolUs;
    }

    public static void main(String[] args) {
        double c = 5.0 / 6;
        print("Wi-Fi 4  40MHz  64QAM   3스트림", rate(108, 6, c, 3, 3.6));
        print("Wi-Fi 5  80MHz  256QAM  2스트림", rate(234, 8, c, 2, 3.6));
        print("Wi-Fi 6  80MHz  1024QAM 2스트림", rate(980, 10, c, 2, 13.6));
        print("Wi-Fi 6  160MHz 1024QAM 2스트림", rate(1960, 10, c, 2, 13.6));
        print("Wi-Fi 6  160MHz 1024QAM 8스트림", rate(1960, 10, c, 8, 13.6));
        print("Wi-Fi 7  160MHz 4096QAM 2스트림", rate(1960, 12, c, 2, 13.6));
        print("Wi-Fi 7  320MHz 4096QAM 2스트림", rate(3920, 12, c, 2, 13.6));
    }

    static void print(String name, double mbps) { System.out.printf("%s  %,8.1f Mbit/s%n", name, mbps); }
}
