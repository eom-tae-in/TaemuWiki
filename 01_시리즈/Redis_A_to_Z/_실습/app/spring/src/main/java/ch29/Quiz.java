package ch29;

import boot.Boot;
import lab.Lab;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cache.annotation.*;
import org.springframework.context.annotation.Import;

import static lab.Lab.*;

/** 연습문제 29: 메뉴 캐시의 세 가지 실수. 답을 예상한 다음 돌려 봐요. */
@SpringBootConfiguration
@EnableAutoConfiguration
@EnableCaching
@Import(Quiz.Menu.class)
public class Quiz {
    static int db;
    // #region menu
    public static class Menu {
        @Cacheable(cacheNames = "menu", key = "#shop")
        public String menu(String shop, String language) {
            db++;
            return language.equals("ko") ? "비빔밥" : "Bibimbap";
        }
        @Cacheable(cacheNames = "menu", key = "#shop + ':' + #language")
        public String byLanguage(String shop, String language) {
            db++;
            return language.equals("ko") ? "비빔밥" : "Bibimbap";
        }
        public String today(String shop) { return "오늘은 " + byLanguage(shop, "ko"); }
    }
    // #endregion
    public static void main(String[] args) {
        try (var lab = Lab.redis(); var app = Boot.start(lab.port, null, Quiz.class)) {
            var m = app.getBean(Menu.class);
            String ko = m.menu("S1", "ko"); pause(200);
            say("한국어 %s, 이어서 영어 %s", ko, m.menu("S1", "en"));
            db = 0; m.today("S2"); pause(200); m.today("S2"); say("today를 두 번: 원본 %d번", db);
            db = 0; m.byLanguage("S3", "ko"); pause(200); m.byLanguage("S3", "ko"); say("byLanguage를 두 번: 원본 %d번", db);
            say("남은 시간 %s", lab.cli("TTL", "menu::S3:ko"));
        }
    }
}
