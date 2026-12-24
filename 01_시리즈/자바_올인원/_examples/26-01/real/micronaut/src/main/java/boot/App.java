package boot;

import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.QueryValue;
import io.micronaut.runtime.Micronaut;
import io.micronaut.serde.annotation.Serdeable;

public class App {
    public static void main(String[] args) { Micronaut.run(App.class, args); }
}

@Serdeable
record Hello(String message, String thread) {}

@Controller
class HelloController {
    @Get("/hello") Hello hello(@QueryValue(defaultValue = "자바") String name) { return new Hello("안녕 " + name, Thread.currentThread().toString()); }
}
