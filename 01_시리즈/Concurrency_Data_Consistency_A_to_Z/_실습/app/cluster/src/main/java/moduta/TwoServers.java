package moduta;

import static moduta.Db.*;

import java.util.concurrent.*;

/** 서버 프로세스 둘에 요청을 나눠 보내요. DB에 맡긴 약속은 그대로일까요? */
class TwoServers {
    static final int ROUNDS = 50;
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            try (var first = new Pod(db.name); var second = new Pod(db.name); var clients = Executors.newFixedThreadPool(2)) {
                db.run("schema.sql"); db.run("command.sql"); int oneWinner = 0, sameId = 0;
                for (int i = 0; i < ROUNDS; i++) {
                    db.run("schema.sql");
                    var a = clients.submit(() -> first.post("U1", "k1", "B17")); var b = clients.submit(() -> second.post("U2", "k2", "B17"));
                    if ((a.get().status() == 201) != (b.get().status() == 201) && db.count("approval") == 1) oneWinner++;
                    db.run("schema.sql");
                    var c = clients.submit(() -> first.post("U1", "k1", "B17")); var d = clients.submit(() -> second.post("U1", "k1", "B17"));
                    if (c.get().status() == 201 && c.get().id().equals(d.get().id()) && db.count("approval") == 1) sameId++;
                }
                say("서버 둘로 나뉜 두 회원의 경쟁 %d번: 한 명만 승인 %d번", ROUNDS, oneWinner);
                say("서버 둘로 나뉜 같은 요청 %d번: 같은 승인 하나 %d번", ROUNDS, sameId);
                must(oneWinner == ROUNDS && sameId == ROUNDS, "약속이 지켜져야 해요");
            }
        });
    }
}
