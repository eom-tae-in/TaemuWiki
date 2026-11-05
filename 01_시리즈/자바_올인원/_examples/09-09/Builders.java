import java.util.*;

/** 재귀적 바운드로 "자기 타입" 흉내 내기: 계층형 빌더 (Effective Java 아이템 2의 피자 예제를 줄인 것) */
public class Builders {
    enum Topping { HAM, MUSHROOM, ONION }

    static abstract class Pizza {
        final Set<Topping> toppings;
        // B는 "나를 상속한 진짜 빌더 타입" — 부모 메서드가 B를 돌려주게 한다
        static abstract class Builder<B extends Builder<B>> {
            final EnumSet<Topping> toppings = EnumSet.noneOf(Topping.class);
            B addTopping(Topping t) { toppings.add(t); return self(); }
            abstract Pizza build();
            protected abstract B self();               // 하위 빌더가 return this;로 구현
        }
        Pizza(Builder<?> b) { toppings = b.toppings.clone(); }
    }

    static class Calzone extends Pizza {
        final boolean sauceInside;
        static class Builder extends Pizza.Builder<Builder> {
            private boolean sauceInside;
            Builder sauceInside() { sauceInside = true; return this; }
            @Override Calzone build() { return new Calzone(this); }
            @Override protected Builder self() { return this; }
        }
        private Calzone(Builder b) { super(b); sauceInside = b.sauceInside; }
        @Override public String toString() { return "칼초네" + toppings + (sauceInside ? " 소스 안에" : ""); }
    }

    // 비교용: 재귀적 바운드 없이 Pizza 빌더가 자기 타입(PlainBuilder)을 돌려주면?
    static class PlainBuilder {
        final List<Topping> toppings = new ArrayList<>();
        PlainBuilder addTopping(Topping t) { toppings.add(t); return this; }
    }
    static class PlainCalzoneBuilder extends PlainBuilder {
        boolean sauceInside;
        PlainCalzoneBuilder sauceInside() { sauceInside = true; return this; }
    }

    public static void main(String[] args) {
        Calzone c = new Calzone.Builder()
                .addTopping(Topping.HAM)      // 부모 메서드인데 Calzone.Builder를 돌려준다
                .sauceInside()                // 그래서 하위 빌더 메서드를 이어 부를 수 있다
                .addTopping(Topping.ONION)
                .build();                     // 반환 타입도 Calzone(공변 반환)
        System.out.println("① " + c);

        PlainBuilder p = new PlainCalzoneBuilder().addTopping(Topping.HAM);   // 반환 타입이 PlainBuilder로 '좁아짐'
        System.out.println("② PlainCalzoneBuilder.addTopping(...)의 정적 타입 = PlainBuilder, 실제 객체 = " + p.getClass().getSimpleName()
                + " → .sauceInside()를 이어 부를 수 없어요(AdvErrors (c))");
    }
}
