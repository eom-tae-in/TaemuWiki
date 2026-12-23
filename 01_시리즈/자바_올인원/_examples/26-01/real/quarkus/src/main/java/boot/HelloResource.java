package boot;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;

@Path("/hello")
public class HelloResource {
    public record Hello(String message, String thread) {}

    @GET public Hello hello(@QueryParam("name") String name) { return new Hello("안녕 " + (name == null ? "자바" : name), Thread.currentThread().toString()); }
}
