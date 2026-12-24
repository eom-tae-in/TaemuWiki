import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.ArchConfiguration;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** 25-09 ⑤~⑧ 진짜 ArchUnit으로 계층 규칙 검사: mvn -q compile exec:exec, JUnit으로는 mvn test */
public class ArchUnitLab {
    static final ArchRule LAYERS = layeredArchitecture().consideringOnlyDependenciesInLayers()
            .layer("Web").definedBy("..web..")
            .layer("App").definedBy("..app..")
            .layer("Domain").definedBy("..domain..")
            .layer("Infra").definedBy("..infra..")
            .whereLayer("Web").mayNotBeAccessedByAnyLayer()
            .whereLayer("App").mayOnlyBeAccessedByLayers("Web")
            .whereLayer("Domain").mayOnlyBeAccessedByLayers("App", "Infra", "Web")
            .whereLayer("Infra").mayNotBeAccessedByAnyLayer();
    static final ArchRule NO_JDBC = noClasses().that().resideInAPackage("..domain..").should().dependOnClassesThat().resideInAnyPackage("java.sql..", "org.springframework..")
            .because("도메인은 저장 기술과 프레임워크를 몰라야 해요");
    static final ArchRule NO_CYCLES = slices().matching("shop.*.(*)..").should().beFreeOfCycles();

    public static void main(String[] args) throws Exception {
        JavaClasses good = new ClassFileImporter().importPackages("shop.good"), bad = new ClassFileImporter().importPackages("shop.bad");
        System.out.println("⑤ 규칙 세 개를 두 앱에 — 클래스 " + good.size() + "개와 " + bad.size() + "개를 읽음");
        for (var r : List.of(LAYERS, NO_JDBC, NO_CYCLES)) show(r == LAYERS ? "계층" : r == NO_JDBC ? "도메인의 JDBC·스프링 금지" : "패키지 순환 금지", r, good, bad);

        System.out.println("\n⑥ 헥사고날(양파) 규칙도 한 덩어리로");
        ArchRule onion = onionArchitecture().domainModels("..domain..").domainServices("..domain..").applicationServices("..app..").adapter("web", "..web..").adapter("db", "..infra..");
        show("onionArchitecture", onion, good, bad);

        System.out.println("\n⑦ ArchUnit이 못 보는 것 — 나쁜 Order가 인프라를 쓰는 세 곳 중");
        var seen = bad.get("shop.bad.domain.Order").getDirectDependenciesFromSelf().stream().filter(d -> d.getTargetClass().getPackageName().endsWith("infra")).map(d -> d.getDescription().replaceAll("[<>]", "").replaceAll(" in \\(.*", "")).distinct().sorted().toList();
        seen.forEach(s -> System.out.println("  보임: " + s));
        System.out.println("  Tables를 쓴다는 기록이 있나? " + seen.stream().anyMatch(s -> s.contains("Tables")) + " | Class.forName으로 만든 의존 기록이 있나? " + seen.stream().anyMatch(s -> s.contains("lazy")));

        System.out.println("\n⑧ 이미 위반이 있는 옛 코드 — FreezingArchRule로 지금 위반은 얼려 두고 새 위반만 막기");
        Path store = Path.of("build/frozen");
        if (Files.exists(store)) try (var s = Files.walk(store)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        ArchConfiguration.get().setProperty("freeze.store.default.path", store.toString());
        ArchConfiguration.get().setProperty("freeze.store.default.allowStoreCreation", "true");
        ArchRule frozen = FreezingArchRule.freeze(noClasses().that().resideInAPackage("..domain..").should().dependOnClassesThat().resideInAPackage("..infra..").as("도메인은 인프라를 모른다"));
        System.out.println("  처음(지금 위반을 기록) → 위반 " + count(frozen, new ClassFileImporter().importClasses(shop.bad.domain.Order.class)) + "건");
        System.out.println("  같은 코드로 다시        → 위반 " + count(frozen, new ClassFileImporter().importClasses(shop.bad.domain.Order.class)) + "건");
        System.out.println("  새 위반 클래스를 추가   → 위반 " + count(frozen, new ClassFileImporter().importClasses(shop.bad.domain.Order.class, shop.bad.domain.Coupon.class)) + "건 — "
                + frozen.evaluate(new ClassFileImporter().importClasses(shop.bad.domain.Order.class, shop.bad.domain.Coupon.class)).getFailureReport().getDetails().getFirst().replaceAll(" in \\(.*", ""));
        try (var s = Files.list(store)) { System.out.println("  기록 파일 " + s.count() + "개(저장소에 함께 커밋)"); }
    }

    static int count(ArchRule r, JavaClasses c) { return r.evaluate(c).getFailureReport().getDetails().size(); }

    static void show(String name, ArchRule rule, JavaClasses good, JavaClasses bad) {
        System.out.println("  [" + name + "] 좋은 버전 위반 " + count(rule, good) + "건 | 나쁜 버전 위반 " + count(rule, bad) + "건");
        rule.evaluate(bad).getFailureReport().getDetails().stream().map(ArchUnitLab::brief).distinct().limit(4).forEach(s -> System.out.println("      " + s));
    }

    static String brief(String s) {                          // 순환은 고리만, 나머지는 첫 줄만
        if (s.startsWith("Cycle")) return "순환: " + String.join(" → ", java.util.regex.Pattern.compile("(?m)^(?:Cycle detected:)?\\s*Slice (\\w+)").matcher(s).results().map(m -> m.group(1)).toList());
        return s.lines().findFirst().orElse("").replaceAll("[<>]", "").replace("shop.bad.", "");
    }
}
