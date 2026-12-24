package moduta;

import static moduta.Db.*;

/** 열리고 답만 사라진 것과, 명령이 닿지도 않은 것. 부른 쪽에는 똑같이 보여요. */
class SameTimeout {
    public static void main(String[] args) throws Exception {
        for (var net : new Outside.Net[]{Outside.Net.LOSE_REPLY, Outside.Net.LOSE_COMMAND}) for (boolean answers : new boolean[]{true, false}) {
            try (var lock = new Outside("열림", true, answers)) {
                lock.net = net; var line = new Outside.Line(lock.url); String said;
                try { said = line.send("C1", 8); } catch (java.net.http.HttpTimeoutException e) { said = e.getClass().getSimpleName(); }
                lock.net = Outside.Net.OK; String asked = line.find("C1");
                System.out.printf("%s: 부른 쪽이 본 것 %s, 실제로 열린 횟수 %d, 물어보면 %s%n", net == Outside.Net.LOSE_REPLY ? "답만 사라짐" : "명령이 안 닿음", said, lock.effects.size(), asked);
                must(said.equals("HttpTimeoutException"), "같은 예외");
            }
        }
    }
}
