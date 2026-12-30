/** 붙어 있는 손님에게 보내는 글의 회선, 한 달의 양, 서울 리전의 전송 요금을 셈해요.   java Bill.java 손님수 글_바이트 1초에_몇_번 */
class Bill {
    public static void main(String[] a) {
        double guests = Double.parseDouble(a[0]), size = Double.parseDouble(a[1]), times = Double.parseDouble(a[2]);
        double socket = size < 126 ? 2 : size < 65536 ? 4 : 10, tls = 22, ip = 52, wire = 14;       // 글 하나에 덧붙는 바이트(IPv4, TLS 1.3)
        double packets = Math.ceil((size + socket + tls) / 1448), sent = guests * times, body = size + socket + tls + ip * packets;
        double gb = sent * body * 86400 * 30 / 1e9, left = gb, bill = 0;
        double[][] price = {{10_000, .126}, {40_000, .122}, {100_000, .117}, {1e18, .108}};          // 서울, 2026년 12월(27-17). 무료 100GB는 안 뺐어요
        for (var p : price) { double part = Math.min(left, p[0]); bill += part * p[1]; left -= part; }
        System.out.printf("1초에 %,.0f개, 글 하나가 선에서 %,.0f바이트%n", sent, body + wire * packets);
        System.out.printf("회선 %,.0fMbps, 한 달(30일)에 %,.0fTB, 전송 요금 %,.0f달러%n", sent * (body + wire * packets) * 8 / 1e6, gb / 1e3, bill);
    }
}
