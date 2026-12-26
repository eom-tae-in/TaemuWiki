package ch57;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.Connection;
import java.util.*;
import javax.imageio.ImageIO;
import kit.*;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** 바깥에서 온 값 네 가지: 찾는 말, 숫자, 파일, 주소. 부르는 곳은 모두 이 컴퓨터 안이에요. */
public class Inputs {
    static Connection db;

    // ---- 1. 찾는 말 ----
    // #region glued
    /** 받은 글자를 SQL에 이어 붙여요. */
    static List<String> glued(String who, String bike) {
        return rows(db, "SELECT id FROM rental WHERE rider = '" + who
                + "' AND bike LIKE '" + bike + "%'");
    }
    // #endregion
    // #region bound
    /** 받은 글자는 값의 자리에만 들어가요. */
    static List<String> bound(String who, String bike) {
        return rows(db, "SELECT id FROM rental WHERE rider = ? "
                + "AND bike LIKE ? ESCAPE '!'", who, escape(bike) + "%");
    }
    static String escape(String s) {                 // %와 _도 그냥 글자로
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
    // #endregion
    // #region sort
    /** 열 이름은 ? 자리에 못 넣어요. 우리가 아는 이름으로 바꿔요. */
    static final Map<String, String> SORT = Map.of(
            "recent", "started_at DESC", "fee", "fee DESC");

    static List<String> sorted(String who, String by) {
        String order = SORT.get(by);
        if (order == null) throw new IllegalArgumentException("sort");
        return rows(db, "SELECT id FROM rental WHERE rider = ? ORDER BY "
                + order, who);
    }
    // #endregion

    // ---- 2. 숫자와 3. 파일 ----
    @Boot @org.springframework.context.annotation.Import(ride.ErrorDoor.class) static class App {
        @Bean SecurityFilterChain open(HttpSecurity http) throws Exception { return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }

        @RestController static class Extend {
            // #region extend
            /** 빌린 시간 늘리기. 모양이 틀리면 만들어지지도 않아요. */
            record Ask(int minutes) {
                Ask {
                    if (minutes < 10 || minutes > 240 || minutes % 10 != 0)
                        throw new IllegalArgumentException("10분부터 240분까지");
                }
            }
            @PostMapping("/rentals/{id}/extend")
            void extend(@PathVariable String id, @RequestBody Ask ask) {
                int n = write(db, "UPDATE rental SET minutes = minutes + ? "
                        + "WHERE id = ? AND returned = FALSE "       // 업무 규칙
                        + "AND minutes + ? <= 480", ask.minutes(), id,
                        ask.minutes());
                if (n == 0) throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
            @GetMapping("/bikes")
            int bikes(@RequestParam(defaultValue = "20") int size) {
                return Math.clamp(size, 1, 100);              // 많아야 100줄
            }
            // #endregion
        }

        @RestController static class Photo {
            static final Path KEEP = temp(), NAIVE = KEEP.resolve("a/b/in");
            // #region photo
            static final long MOST_PIXELS = 16_000_000;

            @PostMapping("/photo")
            String upload(@RequestParam("file") MultipartFile file)
                    throws IOException {
                BufferedImage image = read(file.getBytes());
                String name = UUID.randomUUID() + ".png";     // 보낸 이름은 안 씀
                try (var out = Files.newOutputStream(KEEP.resolve(name))) {
                    ImageIO.write(image, "png", out);         // 그림만 새로 그려 저장
                }
                return name;
            }
            /** 그림으로 읽히는 것만. 다 펼치기 전에 크기부터 봐요. */
            static BufferedImage read(byte[] bytes) throws IOException {
                try (var in = ImageIO.createImageInputStream(
                        new ByteArrayInputStream(bytes))) {
                    var readers = ImageIO.getImageReaders(in);
                    if (!readers.hasNext()) throw bad();      // 그림이 아님
                    var reader = readers.next();
                    reader.setInput(in);
                    if (!Set.of("png", "JPEG").contains(reader.getFormatName()))
                        throw bad();
                    long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                    if (pixels > MOST_PIXELS) throw bad();
                    return reader.read(0);
                }
            }
            @GetMapping("/photo/{name}")
            ResponseEntity<byte[]> show(@PathVariable UUID name)
                    throws IOException {
                return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG)
                        .header("Content-Disposition", "inline; filename=me.png")
                        .body(Files.readAllBytes(KEEP.resolve(name + ".png")));
            }
            // #endregion
            static ResponseStatusException bad() { return new ResponseStatusException(HttpStatus.BAD_REQUEST); }

            /** 일부러 깬 판: 보낸 이름으로, 보낸 그대로 저장해요. */
            @PostMapping("/naive") String naive(@RequestParam("file") MultipartFile file) throws IOException {
                Path to = NAIVE.resolve(file.getOriginalFilename()).normalize(); Files.createDirectories(to.getParent()); Files.write(to, file.getBytes());
                return to.startsWith(NAIVE) ? "폴더 안, " + Objects.requireNonNullElse(Files.probeContentType(to), "모름") : "폴더 밖에 저장됨";
            }
        }
    }
    static Path temp() { try { var d = Files.createTempDirectory("as-photo"); d.toFile().deleteOnExit(); return d; } catch (IOException e) { throw new UncheckedIOException(e); } }

    static byte[] png(int w, int h) throws IOException { var o = new ByteArrayOutputStream(); ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB), "png", o); return o.toByteArray(); }
    /** 머리 부분만 "2만 x 2만"이라고 적은 작은 파일. */
    static byte[] huge() throws IOException {
        byte[] b = png(1, 1); var crc = new java.util.zip.CRC32(); var n = java.nio.ByteBuffer.wrap(b); n.putInt(16, 20000); n.putInt(20, 20000); crc.update(b, 12, 17); n.putInt(29, (int) crc.getValue()); return b;
    }
    static byte[] join(byte[] a, String more) { var o = new ByteArrayOutputStream(); o.writeBytes(a); o.writeBytes(more.getBytes(StandardCharsets.UTF_8)); return o.toByteArray(); }
    static HttpResponse<String> send(String url, String name, byte[] file) throws Exception {
        String line = "lab" + UUID.randomUUID(); var body = new ByteArrayOutputStream();
        body.writeBytes(("--" + line + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + name + "\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8)); body.writeBytes(file); body.writeBytes(("\r\n--" + line + "--\r\n").getBytes());
        return HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build().send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "multipart/form-data; boundary=" + line).POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build(), HttpResponse.BodyHandlers.ofString());
    }

    // ---- 4. 주소 ----
    static final HttpClient FOLLOWS = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).followRedirects(HttpClient.Redirect.ALWAYS).build();
    static String fetch(HttpClient by, URI to) throws Exception { var r = by.send(HttpRequest.newBuilder(to).build(), HttpResponse.BodyHandlers.ofString()); return r.body().startsWith("내부") ? "내부 설정이 나옴" : r.statusCode() == 200 ? "그림" : "" + r.statusCode(); }

    // #region block
    /** 막을 이름을 적어요. 빠져나갈 길이 많아요. */
    static String blocked(String url) throws Exception {
        if (url.contains("127.0.0.1") || url.contains("localhost"))
            return "거절";
        return fetch(FOLLOWS, URI.create(url));
    }
    // #endregion
    // #region allow
    /** 갈 수 있는 곳을 적어요. 이동하라는 답도 따라가지 않아요. */
    static final HttpClient STAYS = HttpClient.newBuilder()
            .proxy(HttpClient.Builder.NO_PROXY)
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(java.time.Duration.ofSeconds(2)).build();

    static String allowed(String url, String host, int port) throws Exception {
        URI u = URI.create(url);
        if (!host.equals(u.getHost()) || u.getPort() != port     // 글자 그대로
                || u.getUserInfo() != null) return "거절";
        URI ours = new URI("http", null, host, port, u.getPath(),  // 다시 조립
                null, null);
        return fetch(STAYS, ours);
    }
    // #endregion
    // #region ip
    /** 인터넷의 주소인가. 자바의 메서드만으로는 빠지는 구역이 있어요. */
    static boolean outside(InetAddress a) {
        if (a.isLoopbackAddress() || a.isAnyLocalAddress() || a.isLinkLocalAddress()
                || a.isSiteLocalAddress() || a.isMulticastAddress()) return false;
        byte[] b = a.getAddress();
        if (b.length == 16) return (b[0] & 0xfe) != 0xfc;        // fc00::/7
        int first = b[0] & 0xff, second = b[1] & 0xff;
        return first != 0 && first < 240                         // 0.x, 240.x
                && !(first == 100 && (second & 0xc0) == 64);     // 100.64/10
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        Tls.hosts("localhost", "images.example.test", "cute-cat.example.test");
        db = h2("ch57"); sql(db, "DROP ALL OBJECTS", "CREATE TABLE rental (id VARCHAR(8) PRIMARY KEY, rider VARCHAR(8), bike VARCHAR(8), started_at INT, fee INT, minutes INT, returned BOOLEAN)",
                "INSERT INTO rental VALUES ('R1','u1','B17',1,1000,60,FALSE), ('R2','u2','B28',2,0,60,FALSE), ('R3','u1','B30',3,500,60,TRUE), ('R4','u3','B93',4,700,60,FALSE)");
        int[] w = {34, 26, 20}; row(w, "u1이 자전거를 찾는 말", "이어 붙임", "값의 자리에 넣음");
        for (String[] q : new String[][]{{"B1", "B1"}, {"' OR 1=1 --", "' OR 1=1 --"}, {"'  (따옴표 하나)", "'"}, {"%", "%"}}) row(w, q[0], attempt(() -> glued("u1", q[1])).replaceAll("^실패: Syntax.*", "SQL 문법 오류"), attempt(() -> bound("u1", q[1])));
        row(new int[]{34, 26}, "정렬: fee", sorted("u1", "fee")); row(new int[]{34, 26}, "정렬: (SELECT ...)", attempt(() -> sorted("u1", "(SELECT 1)")).contains("sort") ? "거절" : "실행됨");

        try (var s = Web.start(App.class)) {
            var c = s.caller(); int[] v = {38, 8}; say(""); row(v, "R1을 늘려 주세요", "답");
            for (String[] q : new String[][]{{"30분", "30", "R1"}, {"\"서른\"", "\"서른\"", "R1"}, {"-30분", "-30", "R1"}, {"3만 분", "30000", "R1"}, {"이미 반납한 R3를 30분", "30", "R3"}}) row(v, q[0], c.json("POST", "/rentals/" + q[2] + "/extend", "{\"minutes\":" + q[1] + "}").status());
            row(v, "자전거 목록을 1,000,000줄 달라고 함", c.get("/bikes?size=1000000").body() + "줄");

            String script = "<script>alert(1)</script>"; byte[] ok = png(200, 200); int[] f = {36, 24, 30}; say(""); row(f, "올린 파일(모두 image/png라고 적음)", "보낸 그대로 저장", "그림만 다시 그려 저장");
            Object[][] files = {{"200x200 그림, me.png", "me.png", ok}, {"HTML, me.html", "me.html", script.getBytes()}, {"그림, 이름이 ../../app.properties", "../../app.properties", ok}, {"그림 뒤에 스크립트를 붙임", "tail.png", join(ok, script)}, {"크기를 2만x2만으로 적은 작은 파일", "big.png", huge()}, {"2MB 파일", "2mb.png", new byte[2_000_000]}};
            for (var x : files) {
                var naive = send(s.url("/naive"), (String) x[1], (byte[]) x[2]); var safe = send(s.url("/photo"), (String) x[1], (byte[]) x[2]); String after = "" + safe.statusCode();
                if (safe.statusCode() == 200) { String kept = new String(Files.readAllBytes(App.Photo.KEEP.resolve(safe.body())), StandardCharsets.ISO_8859_1); after = "새 이름, " + (kept.contains("script") ? "스크립트 남음" : "그림만 남음"); }
                row(f, x[0], naive.statusCode() == 200 ? naive.body() : naive.statusCode(), after);
            }
            String saved = send(s.url("/photo"), "me.png", ok).body(); var r = c.get("/photo/" + saved.replace(".png", "")); say("보여 줄 때: %s, %s", r.header("Content-Type"), r.header("X-Content-Type-Options"));
        }

        var inside = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); answer(inside, "/", 200, "내부 설정"); inside.start(); int in = inside.getAddress().getPort();
        var images = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); answer(images, "/cat.png", 200, "PNG"); images.createContext("/go", ex -> { ex.getResponseHeaders().add("Location", "http://127.0.0.1:" + in + "/"); ex.sendResponseHeaders(302, -1); ex.close(); }); images.start(); int im = images.getAddress().getPort();
        int[] g = {40, 18, 18, 10}; say(""); row(g, "프로필 사진의 주소", "아무 데나", "막을 이름", "갈 곳만");
        String[][] urls = {{"images.example.test/cat.png", "http://images.example.test:" + im + "/cat.png"}, {"127.0.0.1", "http://127.0.0.1:" + in + "/"}, {"2130706433 (숫자로 적은 127.0.0.1)", "http://2130706433:" + in + "/"}, {"cute-cat.example.test (안쪽을 가리킴)", "http://cute-cat.example.test:" + in + "/"}, {"images.example.test/go (안쪽으로 이동)", "http://images.example.test:" + im + "/go"}};
        for (String[] u : urls) row(g, u[0], fetch(FOLLOWS, URI.create(u[1])).replace("내부 설정이 나옴", "내부가 나옴"), blocked(u[1]).replace("내부 설정이 나옴", "내부가 나옴"), allowed(u[1], "images.example.test", im));
        inside.stop(0); images.stop(0);

        say(""); int[] h = {26, 26, 12}; row(h, "이름이 가리킨 주소", "자바의 메서드만", "더한 판정");
        for (String ip : new String[]{"127.0.0.1", "10.0.0.5", "169.254.169.254", "::ffff:127.0.0.1", "100.64.0.1", "fc00::1", "8.8.8.8"}) {
            var a = InetAddress.getByName(ip); boolean jdk = a.isLoopbackAddress() || a.isAnyLocalAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress() || a.isMulticastAddress();
            row(h, ip, jdk ? "막음" : "통과", outside(a) ? "통과" : "막음");
        }
    }
    static void answer(HttpServer s, String path, int status, String body) { s.createContext(path, ex -> { byte[] b = body.getBytes(StandardCharsets.UTF_8); ex.sendResponseHeaders(status, b.length); ex.getResponseBody().write(b); ex.close(); }); }
}
