// byte 패턴 뒤의 short 패턴: byte가 short보다 좁으니 순서 OK / 반대 순서는 지배
class R4 {
    String ok(int v)  { return switch (v) { case byte b -> "b"; case short s -> "s"; case int i -> "i"; }; }
    String bad(int v) { return switch (v) { case short s -> "s"; case byte b -> "b"; case int i -> "i"; }; }
}
