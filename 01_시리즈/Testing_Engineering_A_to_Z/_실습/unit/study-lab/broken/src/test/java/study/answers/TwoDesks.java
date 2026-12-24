package study.answers;

import java.util.*;

/** 연습문제 29. 호텔 예약 서버가 받은 키를 자기 메모리에만 적어 둬요. 서버가 둘이 되면 어떻게 될까요? */
public class TwoDesks {
    static class Server {
        final List<String> db; final Map<String, String> seen = new HashMap<>();
        Server(List<String> db) { this.db = db; }
        String book(String key) { return seen.computeIfAbsent(key, k -> { db.add("예약" + (db.size() + 1)); return db.getLast(); }); }
    }
    public static void main(String[] args) {
        for (boolean two : new boolean[]{false, true}) {
            var db = new ArrayList<String>();
            var first = new Server(db); var second = two ? new Server(db) : first;
            var told = List.of(first.book("k1"), second.book("k1"));
            System.out.printf("서버 %s: 답 %s, 성공한 답 %d개, 서로 다른 예약 %d개, 저장된 예약 %d개%n", two ? "둘" : "하나", told, told.size(), new HashSet<>(told).size(), db.size());
        }
    }
}
