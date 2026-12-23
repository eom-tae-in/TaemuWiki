import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 옛 이름(javax)으로 쓴 서블릿 — 실습 프로그램이 서블릿 4.0 API로 컴파일해요 */
public class OldServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.getWriter().print("hello from " + HttpServlet.class.getName());
    }
}
