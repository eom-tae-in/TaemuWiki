package bike.ch17;

import bike.approval.*;
import bike.web.ApprovalController;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 컨트롤러를 new로 만들어 부르면 @Valid가 일하지 않아요. */
class DirectCallTests {
    @Test void 빈_번호가_서비스까지_간다() throws Exception {
        ApprovalDesk desk = mock(ApprovalDesk.class);
        when(desk.approve(any())).thenReturn(new Approval("R1", new ApproveCommand("A", "U1", "k1", "B17"), 8));
        // #region direct
        var controller = new ApprovalController(desk);
        controller.approve("A", () -> "U1", "k1", new ApprovalController.Request(""));   // 빈 번호
        verify(desk).approve(new ApproveCommand("A", "U1", "k1", ""));                   // 그대로 넘어갔어요
        // #endregion
    }
}
