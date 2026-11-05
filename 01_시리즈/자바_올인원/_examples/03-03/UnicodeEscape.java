/**
 * 03-03 🔬 — 유니코드 이스케이프(역슬래시 + u + 16진수 4자리)는 "컴파일 맨 처음"에 바뀌어요
 *   java UnicodeEscape.java
 * (이 설명 주석에 그 이스케이프를 그대로 쓰면 이 주석부터 깨져요. 이 노트를 쓰다가 실제로 겪었어요!)
 */
public class UnicodeEscape {
    public static void main(String[] args) {
        // 아래 줄은 주석처럼 보이지만, 줄바꿈 문자(000a)로 바뀌는 순간 뒤의 코드가 주석 밖으로 나와요
        // \u000a System.out.println("😱 주석인 줄 알았는데 실행됐어요");
        System.out.println("끝");
    }
}
