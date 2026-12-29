package pebble.station;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

// #region station
@Entity
@Table(name = "station")
public class Station {

    @EmbeddedId
    private StationId id;

    @Column(name = "name_ko", length = 40, nullable = false)
    private String nameKo;

    protected Station() {}            // JPA가 써요. 우리 코드는 아래 생성자를 써요

    public Station(StationId id, String nameKo) {
        this.id = id;
        rename(nameKo);
    }
    // #endregion

    // #region rename
    /** 이름을 바꿔요. 여기에는 SQL도, 저장소 호출도 없어요. 필드 하나를 바꿀 뿐이에요. */
    public void rename(String newName) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("대여소 이름은 비워 둘 수 없어요");
        }
        this.nameKo = newName;
    }
    // #endregion

    public StationId getId() { return id; }
    public String getNameKo() { return nameKo; }
}
