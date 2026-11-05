import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class Quiz {
    public static void main(String[] args) {
        String[] arr = {"a", "b", "c"};
        List<String> view = Arrays.asList(arr);
        view.set(0, "X");
        List<String> ro = Collections.unmodifiableList(view);
        arr[1] = "Y";
        System.out.println(arr[0] + " " + ro);

        try {
            view.add("d");
        } catch (UnsupportedOperationException e) {
            System.out.println("UOE " + view.size());
        }

        List<String> copy = List.copyOf(view);
        arr[2] = "Z";
        System.out.println(copy + " " + ro.get(2));
    }
}
