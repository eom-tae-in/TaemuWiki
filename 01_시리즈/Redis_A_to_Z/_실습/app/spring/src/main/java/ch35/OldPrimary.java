package ch35;

import lab.Sentinels;

import static lab.Lab.*;

/** 주 노드가 죽은 게 아니라 얼어 있었어요. 깨어난 뒤 옛 주소로 쓴 것은 어떻게 되나요? */
public class OldPrimary {
    static final String KEY = "lab05:{A:B17}:view";
    public static void main(String[] args) {
        for (String[] options : new String[][]{{}, {"--min-replicas-to-write", "1", "--min-replicas-max-lag", "1"}})
            try (var s = new Sentinels(2, options)) {
                int old = s.redis[0], next = s.redis[1];
                s.cli(old, "SET", KEY, "8:HELD"); pause(300);
                s.signal(old, "STOP"); Sentinels.waitFor(() -> s.primary(s.sentinel[0]) == next, "이어받아요");
                if (options.length == 0) s.cli(next, "SET", KEY, "9:AVAILABLE");
                say(options.length == 0 ? "그냥" : "min-replicas-to-write 1, 복제 늦음 1초까지");
                s.signal(old, "CONT");
                say("   깨어난 옛 주 노드에 쓰기: %s", s.cli(old, "SET", KEY, "9:HELD-BY-U9"));
                Sentinels.waitFor(() -> s.cli(old, "ROLE").startsWith("slave") && s.cli(old, "INFO", "replication").contains("master_link_status:up"), "복제본이 돼요");
                say("   옛 주 노드는 이제 복제본, 두 서버의 값: %s, %s", s.cli(old, "GET", KEY), s.cli(next, "GET", KEY));
            }
    }
}
