package pebble.enhanced;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** 정비 기록이에요. 어떤 안내서를 보고 고쳤는지 가리켜요. */
@Entity
public class Repair {

    @Id
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    private Manual manual;

    protected Repair() {}

    public Repair(Long id, Manual manual) { this.id = id; this.manual = manual; }

    public Manual getManual() { return manual; }
}
