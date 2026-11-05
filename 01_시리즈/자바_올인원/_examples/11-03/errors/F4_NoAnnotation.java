interface Shout { String up(String s); }        // @FunctionalInterface 없어도
class F4_NoAnnotation { Shout s = x -> x.toUpperCase(); }   // 람다로 쓸 수 있어요
