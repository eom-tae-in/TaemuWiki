// AutoCloseable이 아닌 것은 자원이 될 수 없어요
class R1 { void t() { try (String s = "hi") { } } }
