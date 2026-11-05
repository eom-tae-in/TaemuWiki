// value가 아닌 요소는 이름을 생략할 수 없어요 / 같은 어노테이션을 두 번 (@Repeatable 없이)
@interface Tag { String name(); }
@interface Label { String value(); }
@Label("ok") @Tag("bad") class R5 {}
@Label("a") @Label("b") class R5b {}
