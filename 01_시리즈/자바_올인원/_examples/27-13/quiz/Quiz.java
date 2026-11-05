import module java.base;

class Base {
    Base() { IO.print("init " + describe() + ";"); }
    String describe() { return "base"; }
}

class Sized extends Base {
    final int size;
    Sized(int s) {
        if (s < 0) s = 0;
        size = s;
        super();
    }
    @Override String describe() { return "size=" + size; }
}

static final ScopedValue<String> USER = ScopedValue.newInstance();

void main() {
    new Sized(-3);
    new Sized(5);
    IO.println();

    var log = new ArrayList<String>();
    ScopedValue.where(USER, "kim").run(() -> {
        log.add(USER.get());
        ScopedValue.where(USER, "lee").run(() -> log.add(USER.get()));
        log.add(USER.get());
    });
    IO.println(log + " " + USER.isBound() + " " + USER.orElse("guest"));

    IO.println(List.of(3, 1, 2).stream().sorted().toList() + " " + getClass().getSimpleName() + " "
            + Modifier.isFinal(getClass().getModifiers()));
}
