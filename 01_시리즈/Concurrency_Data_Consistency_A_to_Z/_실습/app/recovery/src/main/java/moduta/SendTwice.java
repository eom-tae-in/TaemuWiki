package moduta;

import static moduta.Db.*;

/** 답이 없어서 같은 번호로 다시 보내요. 장치가 번호를 기억할 때와 아닐 때. */
class SendTwice {
    public static void main(String[] args) throws Exception {
        for (boolean remembers : new boolean[]{true, false}) try (var lock = new Outside("열림", remembers, remembers)) {
            var line = new Outside.Line(lock.url); lock.net = Outside.Net.LOSE_REPLY;
            try { line.send("C1", 8); throw new AssertionError(); } catch (java.net.http.HttpTimeoutException e) { /* 결과를 몰라요 */ }
            lock.effects.add("손님이 잠금"); lock.net = Outside.Net.OK;                      // 잠깐 세우고 가게에 들어갔어요
            String again = line.send("C1", 8);
            System.out.printf("번호를 %s 장치에 다시 보냄: 답 %s, 장치에 일어난 일 %s%n", remembers ? "기억하는" : "기억하지 않는", again, lock.effects);
            must((lock.effects.size() == 2) == remembers, "기억하면 한 번");
        }
    }
}
