import java.lang.module.ModuleDescriptor;
import java.util.*;

public class Quiz {
    public static void main(String[] args) {
        Module base = String.class.getModule(), me = Quiz.class.getModule();
        System.out.println(base.getName() + " " + me.getName() + " " + me.isNamed());
        System.out.println(base.isExported("java.lang") + " " + base.isExported("jdk.internal.misc") + " " + base.isOpen("java.lang"));
        System.out.println(me.canRead(base) + " " + base.canRead(me) + " " + me.isExported("anything"));
        Optional<Module> sql = ModuleLayer.boot().findModule("java.sql");
        System.out.println(sql.isPresent() + " " + sql.map(m -> m.getDescriptor().requires().stream()
                .filter(r -> r.modifiers().contains(ModuleDescriptor.Requires.Modifier.TRANSITIVE))
                .map(ModuleDescriptor.Requires::name).sorted().toList()).orElse(List.of()));
    }
}
