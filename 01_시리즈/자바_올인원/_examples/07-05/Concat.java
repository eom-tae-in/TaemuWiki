/** javap으로 보기: 이 메서드가 어떤 바이트코드가 되는지 */
public class Concat {
    static String describe(int id, String name, double score) {
        return "id=" + id + ", name=" + name + ", score=" + score;
    }

    public static void main(String[] args) {
        System.out.println(describe(7, "태인", 98.5));
        String n = null;
        System.out.println("null도 붙어요: " + n + ", char+int: " + ('a' + 1) + ", 앞에 문자열: " + 'a' + 1);
    }
}
