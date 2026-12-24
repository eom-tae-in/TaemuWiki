package barista;

import java.util.List;
import java.util.Map;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 후기의 원본은 review 표예요. 벡터는 찾기 위한 색인일 뿐이라 언제든 버리고 다시 만들 수 있어요. */
@Component
class Reviews {
    private static final int BATCH = 50;
    private final JdbcClient jdbc;
    private final VectorStore index;

    Reviews(JdbcClient jdbc, VectorStore index) {
        this.jdbc = jdbc;
        this.index = index;
    }

    /** 적기만 해요. 임베딩 모델이 꺼져 있어도 후기는 받아요. */
    void write(long memberId, String menuName, String text) {
        jdbc.sql("insert into review (member_id, menu_name, text) values (?, ?, ?)").params(memberId, menuName, text).update();
    }

    @Scheduled(fixedDelayString = "${barista.index-interval}")
    @Transactional
    void indexNew() {
        List<Review> fresh = jdbc.sql("select id, menu_name, text from review where indexed_at is null order by id limit ? for update skip locked")
                .param(BATCH).query(Review.class).list();
        if (fresh.isEmpty()) {
            return;
        }
        index.add(fresh.stream().map(Review::document).toList());
        jdbc.sql("update review set indexed_at = now() where id in (:ids)").param("ids", fresh.stream().map(Review::id).toList()).update();
    }

    List<Found> search(String query, int count) {
        return index.similaritySearch(SearchRequest.builder().query(query).topK(count).build()).stream()
                .map(d -> new Found((String) d.getMetadata().get("menu"), (String) d.getMetadata().get("text"))).toList();
    }

    record Review(long id, String menuName, String text) {
        /** 메뉴 이름을 앞에 붙여 색인해요. "진하고 달아요"만으로는 무엇이 단지 알 수 없어요. */
        Document document() {
            return new Document(menuName + ": " + text, Map.of("menu", menuName, "text", text, "reviewId", id));
        }
    }

    record Found(String menu, String text) {
    }
}
