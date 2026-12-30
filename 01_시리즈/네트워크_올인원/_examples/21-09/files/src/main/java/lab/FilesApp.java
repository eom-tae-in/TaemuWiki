package lab;

import jakarta.servlet.http.HttpServletRequest;
import java.io.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.core.io.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** 큰 파일을 주고받는 여러 방법이에요. 자바에 메모리를 조금만 주고(-Xmx64m) 켜서 견줘요. */
@SpringBootApplication
public class FilesApp {
    public static void main(String[] args) { SpringApplication.run(FilesApp.class, args); }
}

/** 손님이 준 이름으로 다른 폴더를 열지 못하게, 정한 글자만 받아요. */
record Box(Path dir) {
    Path at(String name) {
        if (!name.matches("[A-Za-z0-9_-][A-Za-z0-9._-]{0,99}")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return dir.resolve(name);
    }
}

@RestController
class Down {
    final Box box;
    Down(@Value("${lab.dir}") Path dir) throws IOException { this.box = new Box(Files.createDirectories(dir)); }

    /** 다 읽어서 주기: 파일만큼 메모리를 써요. */
    @GetMapping("/memory/{name}") byte[] memory(@PathVariable String name) throws IOException { return Files.readAllBytes(box.at(name)); }

    /** 흘려보내기: 조금씩 읽어 바로 내보내요. 스프링이 Range(이어받기)도 알아서 해 줘요. */
    @GetMapping("/files/{name}")
    ResponseEntity<Resource> file(@PathVariable String name) throws IOException {
        var f = new FileSystemResource(box.at(name));
        if (!f.exists()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return ResponseEntity.ok().eTag("\"" + f.lastModified() + "-" + f.contentLength() + "\"").contentType(MediaType.APPLICATION_OCTET_STREAM).body(f);
    }

    /** 기록 내보내기 두 가지: 다 모아서 주기와, 만드는 대로 한 줄씩 주기 */
    @GetMapping("/export/list") List<Map<String, Object>> list(@RequestParam int n) { var all = new ArrayList<Map<String, Object>>(); for (int i = 1; i <= n; i++) all.add(row(i)); return all; }
    @GetMapping("/export/stream")
    ResponseEntity<StreamingResponseBody> stream(@RequestParam int n, @RequestParam(defaultValue = "0") int dieAt) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/x-ndjson")).body(out -> {
            var w = new BufferedWriter(new OutputStreamWriter(out, "UTF-8"));
            for (int i = 1; i <= n; i++) { if (i == dieAt) throw new IOException("DB가 끊겼다고 쳐요"); var r = row(i); w.write("{\"id\":" + r.get("id") + ",\"place\":\"" + r.get("place") + "\",\"minutes\":" + r.get("minutes") + "}\n"); }
            w.flush();
        });
    }
    Map<String, Object> row(int i) { return Map.of("id", i, "place", "마포 " + i % 50 + "번 거치대", "minutes", 5 + i % 60); }
}

@RestController
class Up {
    final Box box;
    Up(@Value("${lab.dir}") Path dir) { this.box = new Box(dir); }

    /** 폼으로 올리기(multipart/form-data) */
    @PostMapping("/form") String form(@RequestParam MultipartFile file) throws IOException { file.transferTo(box.at("form.bin")); return file.getSize() + "바이트를 받음\n"; }

    /** 본문 그대로 올리기 */
    @PutMapping("/files/{name}") String put(@PathVariable String name, InputStream in) throws IOException { return Files.copy(in, box.at(name), StandardCopyOption.REPLACE_EXISTING) + "바이트를 받음\n"; }

    // ---- 이어 올리기. IETF 초안 "Resumable Uploads for HTTP"의 헤더 이름을 따른 간단한 흉내예요 ----
    final Map<String, Boolean> done = new ConcurrentHashMap<>();
    Path part(String id) { return box.at("upload-" + id); }

    @PostMapping("/uploads")
    ResponseEntity<Void> begin() throws IOException {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Files.createFile(part(id)); done.put(id, false);
        return ResponseEntity.status(201).header("Location", "/uploads/" + id).header("Upload-Offset", "0").header("Upload-Complete", "?0").build();
    }
    @RequestMapping(path = "/uploads/{id}", method = RequestMethod.HEAD)
    ResponseEntity<Void> where(@PathVariable String id) throws IOException { return state(id, 204); }

    @PatchMapping("/uploads/{id}")
    ResponseEntity<Void> more(@PathVariable String id, @RequestHeader("Upload-Offset") long at, @RequestHeader("Upload-Complete") String last, HttpServletRequest ask) throws IOException {
        if (!done.containsKey(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (Files.size(part(id)) != at) return state(id, 409);                       // 자리가 다르면 섞이지 않게 거절해요
        try (var out = Files.newOutputStream(part(id), StandardOpenOption.APPEND)) {
            byte[] some = new byte[64 * 1024]; int n; var in = ask.getInputStream();
            while ((n = in.read(some)) > 0) out.write(some, 0, n);                    // 도중에 끊겨도 여기까지는 남아요
        }
        if (last.equals("?1")) done.put(id, true);
        return state(id, 204);
    }
    ResponseEntity<Void> state(String id, int status) throws IOException {
        if (!done.containsKey(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return ResponseEntity.status(status).header("Upload-Offset", "" + Files.size(part(id))).header("Upload-Complete", done.get(id) ? "?1" : "?0").build();
    }
}

/** 저장소로 바로 가는 주소를 만들어요. 파일은 이 앱을 지나가지 않아요. */
@RestController
class Direct {
    // 실습용 열쇠예요. 실제로는 코드에 적지 않고 역할(IAM Role)로 받아요
    final S3Presigner signer = S3Presigner.builder().region(Region.US_EAST_1).endpointOverride(java.net.URI.create("http://storage.example.com:7070"))
        .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("lab-key", "lab-secret-for-study")))
        .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build()).build();

    @PostMapping("/upload-links")
    String upload(@RequestParam String name, @RequestParam(defaultValue = "60") int seconds) {
        return signer.presignPutObject(p -> p.signatureDuration(Duration.ofSeconds(seconds)).putObjectRequest(o -> o.bucket("photos").key(name))).url() + "\n";
    }
    @GetMapping("/download-links")
    String download(@RequestParam String name, @RequestParam(defaultValue = "60") int seconds) {
        return signer.presignGetObject(p -> p.signatureDuration(Duration.ofSeconds(seconds)).getObjectRequest(o -> o.bucket("photos").key(name))).url() + "\n";
    }
}
