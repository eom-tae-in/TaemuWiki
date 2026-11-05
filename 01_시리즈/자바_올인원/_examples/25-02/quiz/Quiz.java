import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public class Quiz {
    record P(double x) { }

    public static void main(String[] args) {
        Set<Integer> set = new TreeSet<>();
        List<Integer> list = new ArrayList<>();
        for (int i = -3; i < 3; i++) {
            set.add(i);
            list.add(i);
        }
        for (int i = 0; i < 3; i++) {
            set.remove(i);
            list.remove(i);
        }
        System.out.println(set + " " + list);

        Comparator<Integer> naive = (a, b) -> a < b ? -1 : (a == b ? 0 : 1);
        System.out.println(naive.compare(127, 127) + " " + naive.compare(128, 128) + " " + Integer.compare(128, 128));

        System.out.println(new P(Double.NaN).equals(new P(Double.NaN)) + " " + (Double.NaN == Double.NaN) + " "
                + new P(0.0).equals(new P(-0.0)));
    }
}
