// 같은 실수에 @Override를 붙이면 컴파일러가 잡아 줘요
class OverrideCatch {
    final int x = 0;
    @Override public boolean equals(OverrideCatch o) { return o != null && x == o.x; }
}
