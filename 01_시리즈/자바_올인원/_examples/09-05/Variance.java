import java.util.*;

/** 배열은 공변, 제네릭은 무공변 — 그리고 와일드카드 */
public class Variance {
    static class Animal { final String name; Animal(String n) { name = n; } public String toString() { return name; } }
    static class Dog extends Animal { Dog(String n) { super(n); } }
    static class Cat extends Animal { Cat(String n) { super(n); } }

    // ③ 꺼내기만 하는 쪽(생산자): ? extends
    static double sum(Collection<? extends Number> nums) {
        double s = 0;
        for (Number n : nums) s += n.doubleValue();      // 꺼낸 것은 Number로 보장
        return s;
    }
    // ④ 넣기만 하는 쪽(소비자): ? super
    static void addOneToThree(List<? super Integer> sink) {
        for (int i = 1; i <= 3; i++) sink.add(i);        // Integer를 넣는 건 언제나 안전
    }
    // ⑤ 둘 다: 생산자에서 꺼내 소비자에 넣기 (Collections.copy와 같은 모양)
    static <T> void copyAll(List<? super T> dest, List<? extends T> src) {
        for (T t : src) dest.add(t);
    }
    // ⑥ 아무 리스트나 읽기만
    static int countNulls(List<?> list) {
        int c = 0;
        for (Object o : list) if (o == null) c++;
        return c;
    }

    public static void main(String[] args) {
        // ① 배열은 공변: String[]은 Object[]이다 → 넣을 때 실행 중 검사
        Object[] objs = new String[2];
        try { objs[0] = 42; } catch (ArrayStoreException e) { System.out.println("① 배열: Object[] 변수에 Integer → " + e); }

        // ② 제네릭은 무공변: List<String>은 List<Object>가 아니다 (Invariance.java 대신 Errors.java에서 컴파일 오류)

        // ③ ? extends
        List<Integer> ints = List.of(1, 2, 3);
        List<Double> dbls = List.of(0.5, 1.5);
        System.out.println("③ sum(List<Integer>) = " + sum(ints) + ", sum(List<Double>) = " + sum(dbls));

        // ④ ? super
        List<Number> numbers = new ArrayList<>(List.of(9.9));
        List<Object> objects = new ArrayList<>(List.of("문자열"));
        addOneToThree(numbers); addOneToThree(objects);
        System.out.println("④ List<Number> → " + numbers + ", List<Object> → " + objects);

        // ⑤ PECS
        List<Animal> shelter = new ArrayList<>();
        copyAll(shelter, List.of(new Dog("콩이"), new Dog("보리")));
        copyAll(shelter, List.of(new Cat("나비")));
        System.out.println("⑤ copyAll(List<Animal> ← List<Dog>, List<Cat>) = " + shelter);

        // Comparator<? super T>: 강아지 목록을 '동물 비교자'로 정렬
        List<Dog> dogs = new ArrayList<>(List.of(new Dog("보리"), new Dog("콩이"), new Dog("감자")));
        Comparator<Animal> byName = Comparator.comparing(a -> a.name);
        dogs.sort(byName);                                // List<Dog>.sort(Comparator<? super Dog>)
        System.out.println("   List<Dog>.sort(Comparator<Animal>) = " + dogs);

        // ⑥ ? (비한정)
        System.out.println("⑥ countNulls(List<String>) = " + countNulls(Arrays.asList("a", null, "b"))
                + ", countNulls(List<Integer>) = " + countNulls(Arrays.asList(1, null, null)));

        // ⑦ ? extends 리스트에 null은 넣을 수 있다 (유일한 예외)
        List<? extends Number> ro = new ArrayList<>(List.of(1, 2));
        ro.add(null);
        System.out.println("⑦ List<? extends Number>.add(null) → " + ro);
    }
}
