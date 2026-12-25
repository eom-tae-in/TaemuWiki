package proof;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;

import com.tngtech.archunit.core.domain.*;
import com.tngtech.archunit.core.importer.*;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import ride.RideApp;

/** 코드의 화살표가 약속한 방향인가. */
class ArchitectureTest {
    static final JavaClasses CODE = new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests()).importPackages("ride");

    @Test void 모듈은_남의_속을_쓰지_않고_고리도_없어요() { ApplicationModules.of(RideApp.class).verify(); }

    //#region rules
    @Test void 업무_규칙은_스프링도_DB도_몰라요() {
        noClasses().that().resideInAPackage("ride..domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..", "java.sql..", "javax.sql..")
                .check(CODE);
    }
    @Test void 대여는_보상을_몰라요() {
        noClasses().that().resideInAPackage("ride.rental..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("ride.rewards..", "ride.delivery..")
                .check(CODE);
    }
    @Test void 지역의_대여와_보상은_통합_지갑을_몰라요() {
        noClasses().that().resideInAnyPackage("ride.rental..", "ride.rewards..")
                .should().dependOnClassesThat().resideInAPackage("ride.wallet..")
                .check(CODE);
    }
    @Test void 보상이_대여에서_아는_것은_반납_사실뿐이에요() {
        classes().that().resideInAPackage("ride.rewards..")
                .should().onlyDependOnClassesThat(JavaClass.Predicates
                        .resideOutsideOfPackage("ride.rental..")
                        .or(JavaClass.Predicates.simpleName("RentalReturned")))
                .check(CODE);
    }
    //#endregion
}
