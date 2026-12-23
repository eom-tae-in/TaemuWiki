import java.util.List;
import java.util.Map;
import javax.script.Bindings;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

/** 27-17: Nashorn이 사라진 자리에 GraalJS를 넣어 옛 javax.script 코드가 그대로 도는지 봐요. 실행: mvn -q compile exec:exec            (호환 모드: -Dcompat=true) */
public class JsLab {
    public static void main(String[] args) throws Exception {
        var manager = new ScriptEngineManager();
        System.out.println("Nashorn 호환 모드: " + System.getProperty("polyglot.js.nashorn-compat"));
        System.out.println("찾은 엔진: " + manager.getEngineFactories().stream().map(f -> f.getEngineName() + " " + f.getEngineVersion()).toList());
        ScriptEngine js = manager.getEngineByName("js");
        System.out.println("getEngineByName(\"nashorn\") → " + manager.getEngineByName("nashorn"));
        String rule = "amount >= 10000 && grade === 'VIP' ? amount * 0.1 : 0";
        for (int i = 0; i < 3; i++) {
            Bindings b = js.createBindings();
            b.putAll(Map.of("amount", 20000 + i, "grade", "VIP"));
            long t = System.nanoTime();
            Object r = js.eval(rule, b);
            System.out.println((i + 1) + "번째 할인 규칙 → " + r + " (" + r.getClass().getSimpleName() + ", " + (System.nanoTime() - t) / 1_000_000 + "ms)");
        }
        Bindings b = js.createBindings();
        b.put("items", List.of(3, 1, 2));
        for (String code : List.of("[3, 1, 2].map(x => x * 2).join('-')", "items.size()", "Java.type('java.lang.System').getProperty('user.name') != null")) {
            try { System.out.println(code + " → " + js.eval(code, b)); }
            catch (ScriptException e) { System.out.println(code + " → " + e.getMessage().lines().findFirst().orElse("")); }
        }
    }
}
