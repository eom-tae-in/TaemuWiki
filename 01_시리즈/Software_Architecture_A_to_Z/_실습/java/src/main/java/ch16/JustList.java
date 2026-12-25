package ch16;

import static kit.Kit.*;

import java.util.ArrayList;

/** 이용 내역 화면. 도메인 객체를 모두 꺼내 만들기와, 화면에 필요한 것만 조회하기. */
public class JustList {
    record Station(String id, String name) { }
    record Ride(String id, String rider, String pass, int fee, String stationId, String memo) { }
    record Line(String id, int fee, String station) { }
    static int asked = 0;

    public static void main(String[] args) throws Exception {
        try (var db = h2("ch16list")) {
            sql(db, "CREATE TABLE station(id INT PRIMARY KEY, name VARCHAR(20))", "INSERT INTO station SELECT x, '대여소 ' || x FROM SYSTEM_RANGE(1,50)",
                    "CREATE TABLE ride(id INT PRIMARY KEY, rider VARCHAR(9), pass VARCHAR(9), fee INT, station INT, memo VARCHAR(200))", "INSERT INTO ride SELECT x, 'U1', 'NONE', 100, MOD(x,50)+1, REPEAT('가',200) FROM SYSTEM_RANGE(1,200)");
            var lines = new ArrayList<Line>(); int cells = 0;
            for (var r : ask(db, "SELECT * FROM ride WHERE rider='U1' ORDER BY id LIMIT 50")) {
                var c = r.split(" \\| "); cells += c.length; var s = ask(db, "SELECT * FROM station WHERE id=" + c[4]).getFirst().split(" \\| "); cells += s.length;
                var ride = new Ride(c[0], c[1], c[2], Integer.parseInt(c[3]), c[4], c[5]); lines.add(new Line(ride.id(), ride.fee(), new Station(s[0], s[1]).name()));
            }
            int[] w = {28, 16, 20}; row(w, "이용 내역 50줄", "물어본 횟수", "가져온 칸", "첫 줄");
            row(w, "도메인 객체를 꺼내 조립", asked + "번", cells + "칸", show(lines.getFirst()));
            asked = 0; cells = 0; lines.clear();
            //#region query
            String listSql = """
                    SELECT r.id, r.fee, s.name
                      FROM ride r JOIN station s ON s.id = r.station
                     WHERE r.rider = 'U1' ORDER BY r.id LIMIT 50""";
            //#endregion
            for (var r : ask(db, listSql)) { var c = r.split(" \\| "); cells += c.length; lines.add(new Line(c[0], Integer.parseInt(c[1]), c[2])); }
            row(w, "화면에 필요한 것만 조회", asked + "번", cells + "칸", show(lines.getFirst()));
        }
    }
    static String show(Line l) { return l.id() + "번 " + l.fee() + "원 " + l.station(); }
    static java.util.List<String> ask(java.sql.Connection db, String q) { asked++; return rows(db, q); }
}
