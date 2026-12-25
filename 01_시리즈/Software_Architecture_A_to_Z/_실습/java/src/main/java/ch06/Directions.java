package ch06;

import static kit.Kit.*;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.ArrayList;
import java.util.HashSet;

/** 네 판의 화살표를 두 가지로 봐요. 코드가 누구 이름을 아나, 실행할 때 누가 누구를 부르나. */
public class Directions {
    public static void main(String[] args) {
        int[] w = {24, 18, 14, 12};
        row(w, "판", "코드가 아는 방향", "부르는 방향", "DB 없이 시험");
        String[][] all = {{"inside", "안에서 만들기"}, {"injected", "H2를 주입받기"}, {"misplaced", "인터페이스가 DB 쪽에"}, {"port", "인터페이스가 규칙 쪽에"}};
        for (var v : all) row(w, v[1], arrows(v[0]), calls(v[0]), v[0].equals("inside") || v[0].equals("injected") ? "못 해요" : "돼요");
        var closed = new HashSet<String>();
        //#region lambda
        var useCase = new ch06.port.app.CloseReturn((rental, at) -> closed.add(rental));
        boolean first = useCase.close("R1", 1), second = useCase.close("R1", 2);
        say("DB 없이: 첫 반납 %s, 두 번째 %s", first, second);
        //#endregion
    }

    static String arrows(String v) {
        var out = new ArrayList<String>();
        for (String[] p : new String[][]{{"app", "db"}, {"db", "app"}})
            for (var c : new ClassFileImporter().importPackages("ch06." + v + "." + p[0]))
                if (c.getDirectDependenciesFromSelf().stream().anyMatch(d -> d.getTargetClass().getPackageName().equals("ch06." + v + "." + p[1])) && !out.contains(name(p[0]) + " → " + name(p[1]))) out.add(name(p[0]) + " → " + name(p[1]));
        return String.join(", ", out);
    }

    static String name(String p) { return p.equals("app") ? "규칙" : "H2"; }

    /** 너무 긴 번호를 넣어 DB에서 오류를 내고, 오류에 남은 호출 순서를 읽어요. */
    static String calls(String v) {
        String url = "jdbc:h2:mem:ch06" + v + ";DB_CLOSE_DELAY=-1", tooLong = "R123456789";
        try {
            switch (v) {
                case "inside" -> new ch06.inside.app.CloseReturn().close(tooLong, 1);
                case "injected" -> new ch06.injected.app.CloseReturn(new ch06.injected.db.H2Returns(url)).close(tooLong, 1);
                case "misplaced" -> new ch06.misplaced.app.CloseReturn(new ch06.misplaced.db.H2Returns(url)).close(tooLong, 1);
                default -> new ch06.port.app.CloseReturn(new ch06.port.db.H2Returns(url)).close(tooLong, 1);
            }
            return "?";
        } catch (IllegalStateException e) {
            int rule = 99, db = 99;                    // 앞에 있을수록 나중에 불린 것
            for (int i = 0; i < e.getStackTrace().length; i++) {
                if (e.getStackTrace()[i].getMethodName().equals("close")) rule = Math.min(rule, i);
                if (e.getStackTrace()[i].getMethodName().equals("closeOnce")) db = Math.min(db, i);
            }
            return db < rule ? "규칙 → H2" : "H2 → 규칙";
        }
    }
}
