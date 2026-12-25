package ch56;

import static kit.Kit.*;

import java.nio.file.*;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** 기준 코드(lab09)에서 모듈 그림과 모듈 한 장 설명을 뽑아요. */
public class DrawIt {
    public static void main(String[] args) throws Exception {
        var dir = Files.createTempDirectory("sa56");
        //#region draw
        var modules = ApplicationModules.of("ride");
        new Documenter(modules, Documenter.Options.defaults()
                .withOutputFolder(dir.toString()))
                .writeModulesAsPlantUml()
                .writeModuleCanvases();
        //#endregion
        try (var all = Files.walk(dir)) {
            say("만들어진 파일: %s", String.join(", ", all.filter(Files::isRegularFile).map(p -> p.getFileName().toString()).sorted().toList()));
        }
        say("");
        say("[components.puml에서 화살표만]");
        for (var line : Files.readAllLines(dir.resolve("components.puml"))) if (line.startsWith("Rel")) say("%s", line.replaceAll("Ride\\w*\\.|Ride\\w*_", ""));
        say("");
        say("[module-rental.adoc]");
        for (var line : Files.readAllLines(dir.resolve("module-rental.adoc"))) if (!line.isBlank()) say("%s", line);
    }
}
