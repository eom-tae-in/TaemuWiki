package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 07장. 화면에서 온 오래된 값을 merge하면 남의 수정이 사라진다 */
class Ch07StaleMergeTest {

    @Entity(name = "Guide") static class Guide {
        @Id Long id;
        String title;
        String phone;
        Guide() {}
        Guide(Long id, String title, String phone) { this.id = id; this.title = title; this.phone = phone; }
        void changeTitle(String title) { this.title = title; }
    }

    // #region dto
    record GuideForm(Long id, String title, String phone) {}      // 화면에서 돌아온 입력
    record TitleForm(Long id, String title) {}                    // 바꾸려는 것만 담은 입력
    // #endregion

    @Test @DisplayName("오래된 값과 빠진 값이 merge로 그대로 덮인다")
    void staleAndMissing() {
        Observation log = Observation.start("07-stale");
        try (Variant v = Variant.of(Guide.class)) {
            v.run(em -> em.persist(new Guide(1L, "도서관 안내", "02-100-0001")));

            // #region stale
            // 민수가 수정 화면을 열어요
            GuideForm opened = new GuideForm(1L, "도서관 안내", "02-100-0001");
            // 그 사이 지우가 전화번호를 바꿔요
            v.run(em -> em.find(Guide.class, 1L).phone = "02-999-9999");
            // 민수는 제목만 고쳐서 제출해요
            GuideForm submitted = new GuideForm(opened.id(), "중앙도서관 안내",
                    opened.phone());
            v.run(em -> em.merge(new Guide(submitted.id(), submitted.title(),
                    submitted.phone())));
            // #endregion
            log.line("화면 값을 통째로 merge:   %s", row(v));

            v.jdbc.update("update Guide set title = '도서관 안내', phone = '02-999-9999'");
            v.run(em -> em.merge(new Guide(1L, "중앙도서관 안내", null)));
            log.line("전화번호를 빠뜨리고 merge: %s", row(v));

            v.jdbc.update("update Guide set title = '도서관 안내', phone = '02-999-9999'");
            // #region fixed
            TitleForm form = new TitleForm(1L, "중앙도서관 안내");
            // 바꾸려는 것만 바꿔요
            v.run(em -> em.find(Guide.class, form.id()).changeTitle(form.title()));
            // #endregion
            log.line("찾아서 제목만 변경:       %s", row(v));
            assertThat(row(v)).containsEntry("phone", "02-999-9999");
        }
        log.save();
    }

    private Map<String, Object> row(Variant v) { return SqlTrace.verify(() -> v.jdbc.queryForMap("select title, phone from Guide")); }
}
