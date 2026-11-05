import java.io.*;

/** checked 예외는 "컴파일러의 규칙"일 뿐: JVM은 throws를 검사하지 않아요 */
public class Sneaky {
    @SuppressWarnings("unchecked")
    static <E extends Throwable> RuntimeException sneakyThrow(Throwable t) throws E {
        throw (E) t;                      // E가 RuntimeException으로 추론되면 컴파일러는 검사 안 함
    }

    static void looksSafe() {             // throws 선언이 없는데...
        throw Sneaky.<RuntimeException>sneakyThrow(new IOException("선언 없이 날아온 IOException"));
    }

    public static void main(String[] args) throws Exception {
        try {
            looksSafe();
        } catch (Exception e) {           // catch (IOException e)라고 쓰면 "never thrown" 컴파일 오류!
            System.out.println("잡힌 예외: " + e.getClass().getName() + " — checked인데 선언 없이 전파됨");
            System.out.println("e instanceof IOException? " + (e instanceof IOException));
        }

        // throws 절은 클래스 파일의 Exceptions 속성에 기록되는 "정보"일 뿐
        System.out.println("looksSafe의 throws 선언: "
            + java.util.Arrays.toString(Sneaky.class.getDeclaredMethod("looksSafe").getExceptionTypes()));
        System.out.println("sneakyThrow의 throws 선언: "
            + java.util.Arrays.toString(Sneaky.class.getDeclaredMethod("sneakyThrow", Throwable.class).getExceptionTypes()));
    }
}
