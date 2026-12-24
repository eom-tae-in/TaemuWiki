package moduta;

import static moduta.Db.*;

/** T15: 임대를 얻은 프로세스를 진짜로 멈췄다가, 다른 작업자가 저장한 뒤에 깨워요. */
class Fencing {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (String how : new String[]{"blind", "check", "fence"}) {
                db.run("job.sql"); var leases = new Leases(db);
                try (var a = new Child(Worker.class, db.name, "A", how)) {
                    String got = a.hear("받음"); if (how.equals("check")) a.hear("아직 내 임대");
                    a.freeze(); Thread.sleep(1300);                                   // A의 임대 1초가 끝나요
                    long token = leases.take("B", 5).orElseThrow();
                    int rows = how.equals("fence") ? leases.save(token, "B의 값") : leases.saveBlind("B의 값");
                    String after = leases.saved().split("·")[1];
                    a.thaw(); String late = a.hear("저장");
                    say("%s", switch (how) { case "blind" -> "번호 없이 쓰면"; case "check" -> "쓰기 직전에 임대를 확인하면"; default -> "저장하는 자리가 번호를 보면"; });
                    say("  A %s, 멈춤. B 받음 %d, 저장 %d행, 결과 %s", got, token, rows, after);
                    say("  깨어난 A: %s, 마지막 결과 %s", late, leases.saved().split("·")[1]);
                    if (how.equals("fence")) say("  B가 같은 번호로 다시: %d행", leases.save(token, "B의 값"));
                    must(leases.saved().endsWith(how.equals("fence") ? "B의 값" : "A의 값"), "예상과 달라요");
                }
            }
        });
    }
}
