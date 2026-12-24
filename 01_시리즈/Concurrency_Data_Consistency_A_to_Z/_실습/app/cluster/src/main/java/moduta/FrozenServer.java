package moduta;

import static moduta.Db.*;

import java.time.Duration;

/** 서버를 멈춘 경우와 죽인 경우를 밖에서 구분할 수 있을까요? */
class FrozenServer {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("schema.sql"); db.run("command.sql");
            try (var first = new Pod(db.name); var second = new Pod(db.name)) {
                first.post("U1", "warm-up", "B18"); db.run("schema.sql");                 // 첫 요청의 준비 시간을 빼요
                first.freeze();
                say("첫째 서버를 멈춤");
                say("  첫째에 보낸 k1: %s", first.post("U1", "k1", "B17", Duration.ofSeconds(1)));
                say("  둘째에게 물어본 k1: %s, 자전거 %s", second.find("U1", "k1"), db.bike("B17"));
                first.thaw(); Thread.sleep(1500);
                say("  첫째가 깨어난 뒤, 둘째에게 물어본 k1: %s, 자전거 %s", second.find("U1", "k1"), db.bike("B17"));
                must(db.bike("B17").equals("HELD·8"), "깨어나서 끝내야 해요");
                db.run("schema.sql"); first.kill();
                say("첫째 서버를 죽임");
                say("  첫째에 보낸 k1: %s", first.post("U1", "k1", "B17", Duration.ofSeconds(1)));
                say("  둘째에게 물어본 k1: %s, 자전거 %s", second.find("U1", "k1"), db.bike("B17"));
                Thread.sleep(1500);
                say("  한참 뒤, 둘째에게 물어본 k1: %s, 자전거 %s", second.find("U1", "k1"), db.bike("B17"));
            }
        });
    }
}
