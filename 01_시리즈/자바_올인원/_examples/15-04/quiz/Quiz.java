public class Quiz {
    static int f(int x) { return x++ + ++x; }

    public static void main(String[] args) {
        int i = 0;
        i = i++;
        int j = 0;
        j = j++ + j++;
        System.out.println(f(5) + " " + i + " " + j);
    }
}
