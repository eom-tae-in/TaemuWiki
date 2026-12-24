import java.nio.charset.Charset;
import java.util.*;

/** 테스트 결과를 바꿀 수 있는 환경을 적어요. 내 컴퓨터와 CI에서 돌려 견줘 봐요. */
public class EnvPrint {
    public static void main(String[] args) {
        System.out.println("자바 " + Runtime.version());
        System.out.println("운영체제 " + System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        System.out.println("시간대 " + TimeZone.getDefault().getID());
        System.out.println("지역 " + Locale.getDefault() + ", 천이백 원은 " + String.format("%,d", 1_200));
        System.out.println("파일 이름의 글자 " + System.getProperty("sun.jnu.encoding") + ", 파일 내용의 글자 " + Charset.defaultCharset());
        System.out.println("코어 " + Runtime.getRuntime().availableProcessors() + ", 자바가 쓸 메모리 " + Runtime.getRuntime().maxMemory() / (1 << 20) + "MB");
    }
}
