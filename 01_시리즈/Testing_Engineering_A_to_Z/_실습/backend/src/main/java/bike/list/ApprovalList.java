package bike.list;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 승인 목록 화면. 자전거의 지금 상태도 함께 보여줘요. */
@Service
public class ApprovalList {
    public record Line(String approval, String rider, String bikeState) {}

    private final ApprovalRows rows;
    public ApprovalList(ApprovalRows rows) { this.rows = rows; }

    // #region lines
    @Transactional(readOnly = true)
    public List<Line> lines(String tenant) {
        return rows.withBike(tenant).stream().map(ApprovalList::line).toList();
    }
    public static Line line(ApprovalRow a) {
        return new Line(a.number(), a.rider(), a.bike().state().name());    // 여기서 자전거를 읽어요
    }
    // #endregion
}
