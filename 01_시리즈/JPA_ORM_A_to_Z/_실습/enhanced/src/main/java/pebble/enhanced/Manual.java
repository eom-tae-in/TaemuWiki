package pebble.enhanced;

import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;

/** 자전거 정비 안내서예요. 본문이 길어서 목록에서는 읽고 싶지 않아요. */
@Entity
public class Manual {

    @Id
    private Long id;

    private String title;

    @Basic(fetch = FetchType.LAZY)       // 향상을 켜야 실제로 미뤄져요
    private String body;

    protected Manual() {}

    public Manual(Long id, String title, String body) { this.id = id; this.title = title; this.body = body; }

    public void retitle(String title) { this.title = title; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    boolean sameTitle(Manual other) { return title.equals(other.title); }     // 상대의 필드를 직접 읽어요
}
