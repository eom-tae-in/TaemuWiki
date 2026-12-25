package ch40;

import static kit.Kit.*;

import kit.Proc;

/** 경계(흐림, 또렷)와 배포(하나, 둘)를 짝지어 네 가지로 돌려요. 프로세스는 진짜로 띄우고 진짜로 죽여요. */
public class FourCorners {
    static String returned(String edge, String count, String failure) throws Exception { return Proc.lines(Corner.class, edge, count, failure).stream().filter("반납됨"::equals).count() + "건"; }
    public static void main(String[] args) throws Exception {
        int[] w = {18, 17, 19, 20}; row(w, "경계와 배포", "반납 때 건넌 망", "보상이 오류를 냄", "보상의 프로세스가 죽음");
        for (String[] c : new String[][]{{"blurred", "one", "흐림, 배포 하나"}, {"blurred", "two", "흐림, 배포 둘"}, {"clear", "one", "또렷, 배포 하나"}, {"clear", "two", "또렷, 배포 둘"}}) {
            String crossed = Proc.lines(Corner.class, c[0], c[1], "none").stream().filter(l -> l.startsWith("망 ")).findFirst().orElseThrow().substring(2) + "번";
            row(w, c[2], crossed, returned(c[0], c[1], "error"), returned(c[0], c[1], "kill"));
        }
        say(""); say("반납 다섯 건 가운데 성공한 수. 보상은 세 번째 반납 때 고장 나요.");
    }
}
