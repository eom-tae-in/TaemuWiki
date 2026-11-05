import java.util.Arrays;
import jdk.incubator.vector.*;

public class Quiz {
    public static void main(String[] args) {
        VectorSpecies<Integer> S = IntVector.SPECIES_128;           // 128비트 = int 4칸
        int[] a = { 1, 2, 3, 4 }, out = new int[4];
        IntVector v = IntVector.fromArray(S, a, 0);
        VectorMask<Integer> big = v.compare(VectorOperators.GT, 2);  // 2보다 큰 칸
        v.add(10, big).intoArray(out, 0);                            // 그 칸에만 10을 더함
        System.out.println(S.length() + " " + Arrays.toString(out) + " " + v.reduceLanes(VectorOperators.ADD) + " " + big.trueCount());
    }
}
