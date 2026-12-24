package bike.answers;

import bike.MySqlConfig;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.net.http.*;

/** 연습문제 19. 2MB 사진을 MockMvc와 실제 포트로 올려요. 기본 한도는 1MB예요. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT) @AutoConfigureMockMvc @AutoConfigureRestTestClient
@Import({MySqlConfig.class, UploadTests.Photos.class})
class UploadTests {
    @RestController static class Photos {
        @PostMapping("/tenants/A/photos") String upload(@RequestParam MultipartFile photo) { return "받음 " + photo.getSize(); }
    }
    @Autowired MockMvcTester mvc;
    @org.springframework.boot.test.web.server.LocalServerPort int port;
    static final byte[] TWO_MB = new byte[2 * 1024 * 1024];

    @Test void 두_길() throws Exception {
        var mock = mvc.post().uri("/tenants/A/photos").multipart().file(new MockMultipartFile("photo", "a.jpg", "image/jpeg", TWO_MB)).header("Authorization", "Bearer test-U1").exchange();
        System.out.println("  MockMvc " + mock.getResponse().getStatus());
        var bytes = new java.io.ByteArrayOutputStream();
        bytes.writeBytes("--x\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"a.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".getBytes());
        bytes.writeBytes(TWO_MB);
        bytes.writeBytes("\r\n--x--\r\n".getBytes());
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tenants/A/photos")).header("Authorization", "Bearer test-U1")
                .header("Content-Type", "multipart/form-data; boundary=x").POST(HttpRequest.BodyPublishers.ofByteArray(bytes.toByteArray())).build();
        var real = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println("  실제 포트 " + real.statusCode() + " " + real.body());
    }
}
