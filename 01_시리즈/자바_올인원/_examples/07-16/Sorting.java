import java.text.Collator;
import java.util.*;
import java.util.stream.*;

/** 한글·다국어 정렬: 코드포인트 순 vs Collator */
public class Sorting {
    public static void main(String[] args) {
        List<String> words = new ArrayList<>(List.of("바나나", "apple", "가지", "Cherry", "딸기", "Z", "abc"));
        System.out.println("① 원본          : " + words);
        System.out.println("② 기본 정렬(코드포인트): " + words.stream().sorted().toList());
        System.out.println("③ 한국어 Collator : " + words.stream().sorted(Collator.getInstance(Locale.KOREA)).toList());

        // 한글만 가나다순
        List<String> names = new ArrayList<>(List.of("홍길동", "김철수", "이영희", "박민수", "강감찬"));
        names.sort(Collator.getInstance(Locale.KOREA));
        System.out.println("④ 이름 가나다순  : " + names);

        // 대소문자 섞인 정렬: 코드포인트는 모든 대문자가 소문자보다 앞
        List<String> mixed = List.of("banana", "Apple", "cherry", "Banana");
        System.out.println("⑤ 코드포인트    : " + mixed.stream().sorted().toList());
        Collator ci = Collator.getInstance(Locale.ENGLISH); ci.setStrength(Collator.SECONDARY);  // 대소문자 무시
        System.out.println("⑥ Collator(대소문자 무시): " + mixed.stream().sorted(ci).toList());

        // 숫자가 섞인 '자연 정렬'은 Collator도 기본으론 안 됨
        List<String> files = List.of("file2", "file10", "file1");
        System.out.println("⑦ file 정렬(코드포인트): " + files.stream().sorted().toList() + "  ← file10이 file2보다 앞");
    }
}
