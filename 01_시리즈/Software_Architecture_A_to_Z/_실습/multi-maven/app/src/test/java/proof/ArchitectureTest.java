package proof;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import ride.RideApp;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ArchitectureTest {
    private static final com.tngtech.archunit.core.domain.JavaClasses CODE =
            new ClassFileImporter().importPackages("ride");

    @Test
    void modulesUseOnlyPublicContracts() {
        var modules = ApplicationModules.of(RideApp.class);
        assertEquals(3, modules.stream().count());
        modules.verify();
    }

    @Test
    void domainUsesSelectedJdkPackages() {
        noClasses().that().resideInAPackage("..domain..")
            .should().dependOnClassesThat()
            .resideOutsideOfPackages("java.lang..", "java.time..", "java.util..", "..domain..")
            .check(CODE);
    }

    @Test
    void applicationDoesNotReachAdapters() {
        noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..adapter..", "org.springframework..", "java.sql..", "javax.sql..")
            .check(CODE);
    }

    @Test
    void rentalHasNoDownstreamKnowledge() {
        noClasses().that().resideInAPackage("ride.rental..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("ride.rewards..", "ride.delivery..")
            .check(CODE);
    }
}
