package lab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.resource.ResourceUrlProvider;

/** 스프링이 파일 내용으로 이름을 지어 줘요. 화면(HTML)은 늘 물어보게, 파일은 1년 두게 해요. */
@SpringBootApplication
@RestController
public class App {
    final ResourceUrlProvider files;
    App(ResourceUrlProvider files) { this.files = files; }
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @GetMapping(value = "/", produces = "text/html;charset=utf-8")
    ResponseEntity<String> home() {
        String app = files.getForLookupPath("/app.js");                    // /app-<내용의 지문>.js
        return ResponseEntity.ok().cacheControl(CacheControl.noCache()).body("<script src=" + app + "></script>\n");
    }
}
