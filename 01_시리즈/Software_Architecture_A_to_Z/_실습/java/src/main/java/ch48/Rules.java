package ch48;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.modulith.core.ApplicationModules;

/** 기준 코드의 네 규칙과, 빈틈을 메우려고 더한 두 규칙. 클래스 경로의 ride 꾸러미를 검사하고 걸린 규칙의 이름을 말해요. */
public class Rules {
    static final ArchRule DOMAIN = noClasses().that().resideInAPackage("..domain..").should().dependOnClassesThat().resideOutsideOfPackages("java.lang..", "java.time..", "java.util..", "..domain..");
    static final ArchRule APPLICATION = noClasses().that().resideInAPackage("..application..").should().dependOnClassesThat().resideInAnyPackage("..adapter..", "org.springframework..", "java.sql..", "javax.sql..");
    static final ArchRule DIRECTION = noClasses().that().resideInAPackage("ride.rental..").should().dependOnClassesThat().resideInAnyPackage("ride.rewards..", "ride.delivery..");

    //#region allow
    /** 보상은 대여의 공개 타입 가운데 이 하나만 알아도 돼요. */
    static final List<String> FOR_REWARDS = List.of("ride.rental.RentalReturned");
    static final ArchRule ALLOW = noClasses()
            .that().resideInAPackage("ride.rewards..")
            .should().dependOnClassesThat(
                    new DescribedPredicate<>("허락 목록에 없는 대여의 타입") {
                        @Override public boolean test(JavaClass c) {
                            return c.getPackageName().startsWith("ride.rental")
                                    && !FOR_REWARDS.contains(c.getName());
                        }
                    });
    //#endregion
    //#region reflect
    /** 이름으로 클래스를 찾는 길을 막아요. */
    static final ArchRule NO_NAME_LOOKUP = noClasses()
            .that().resideInAPackage("ride..")
            .should().callMethod(Class.class, "forName", String.class);
    //#endregion

    static boolean broken(ArchRule rule, JavaClasses code) { return rule.evaluate(code).hasViolation(); }
    public static void main(String[] args) {
        var code = new ClassFileImporter().importPackages("ride"); Map<String, Boolean> all = new LinkedHashMap<>();
        all.put("모듈", ApplicationModules.of("ride").detectViolations().hasViolations());
        all.put("도메인", broken(DOMAIN, code)); all.put("응용", broken(APPLICATION, code)); all.put("방향", broken(DIRECTION, code));
        all.put("+허락", broken(ALLOW, code)); all.put("+이름", broken(NO_NAME_LOOKUP, code));
        all.forEach((k, v) -> { if (v) System.out.println(k); });
    }
}
