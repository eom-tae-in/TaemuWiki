import java.util.*;

public class Quiz {
    record Team(String name, List<String> members) { }
    record SafeTeam(String name, List<String> members) {
        SafeTeam { members = List.copyOf(members); }
    }

    public static void main(String[] args) {
        List<String> src = new ArrayList<>(List.of("a"));
        List<String> view = Collections.unmodifiableList(src);
        List<String> copy = List.copyOf(src);
        Team t = new Team("x", src);
        SafeTeam s = new SafeTeam("y", src);
        src.add("b");
        System.out.println(view.size() + " " + copy.size() + " " + t.members().size() + " " + s.members().size());
        try { view.add("c"); System.out.println("added"); }
        catch (UnsupportedOperationException e) { System.out.println("UOE"); }
    }
}
