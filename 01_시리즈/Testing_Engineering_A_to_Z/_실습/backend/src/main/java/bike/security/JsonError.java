package bike.security;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

final class JsonError {
    static void write(HttpServletResponse response, int status, String code) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":\"" + code + "\"}");
    }
}
