package ch55;

import static lab.Lab.*;

import com.zaxxer.hikari.HikariDataSource;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URI;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.imageio.ImageIO;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.core.checksums.*;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.*;
import software.amazon.awssdk.services.s3.model.*;

/**
 * 사진 90장이 올라와서 공개되기까지. 완료 통지가 사라지고, 작업자가 도중에 죽고, 느린 작업자의 일이 겹쳐요.
 * 저장소는 S3와 같은 약속을 지키는 로컬 서버, 상태는 PostgreSQL이에요.
 */
public class Photos {
    static final String BUCKET = "rides";
    static final S3Client s3 = S3Client.builder().endpointOverride(URI.create(s3Url())).region(Region.US_EAST_1)
        .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("lab", "labsecret")))
        .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build()).requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED).build();
    static final AtomicInteger made = new AtomicInteger(), died = new AtomicInteger(), stale = new AtomicInteger(), found = new AtomicInteger(), leaked = new AtomicInteger();
    static final class Died extends RuntimeException {}

    static boolean exists(String key) { try { s3.headObject(b -> b.bucket(BUCKET).key(key)); return true; } catch (NoSuchKeyException e) { return false; } }
    static byte[] photo(int n, int width) throws IOException {
        var image = new BufferedImage(width, width * 3 / 4, BufferedImage.TYPE_INT_RGB); var g = image.createGraphics();
        g.setPaint(new GradientPaint(0, 0, new Color(40 + n, 120, 200), width, width, new Color(240, 200 - n, 80))); g.fillRect(0, 0, width, width); g.dispose();
        var out = new ByteArrayOutputStream(); ImageIO.write(image, "jpg", out); return out.toByteArray();
    }

    // #region find
    /** 통지를 못 받은 사진을 찾아요. 오래 기다린 것은 저장소에 직접 물어봐요 */
    static void lookForLost(Connection c) throws SQLException {
        for (var id : rows(c, """
                SELECT id FROM photos
                 WHERE state = 'WAITING'
                   AND made_at < now() - interval '0.5 seconds'""")) {
            if (exists("raw/" + id)) { arrived(c, id); found.incrementAndGet(); }
            else write(c, """
                UPDATE photos SET state = 'EXPIRED' WHERE id = ? AND state = 'WAITING'
                   AND made_at < now() - interval '3 seconds'""", id);
        }
    }
    static void arrived(Connection c, String id) throws SQLException {
        write(c, """
            UPDATE photos SET state = 'UPLOADED'
             WHERE id = ? AND state = 'WAITING'""", id);         // 두 번 와도 돼요
    }
    // #endregion

    // #region take
    /** 일감 하나를 맡아요. 맡은 사람이 1초 안에 못 끝내면 다음 사람이 가져가요 */
    static final String TAKE = """
        UPDATE photos SET state = 'CHECKING', turn = turn + 1,
               until = now() + interval '1 second'
         WHERE id = (SELECT id FROM photos
                      WHERE state = 'UPLOADED' OR state = 'CHECKING' AND until < now()
                      LIMIT 1 FOR UPDATE SKIP LOCKED)
        RETURNING id || ' ' || turn""";
    // #endregion

    // #region work
    static void work(Connection c, String id, int turn, Random luck) throws Exception {
        var bytes = s3.getObjectAsBytes(b -> b.bucket(BUCKET).key("raw/" + id));
        var image = ImageIO.read(new ByteArrayInputStream(bytes.asByteArray()));
        String result = image == null ? "REJECTED" : "READY";   // 사진인지 열어 봐요
        if (image != null) for (int width : new int[] {640, 160}) {
            put("view/" + id + "-" + width + ".jpg", shrink(image, width));   // 같은 이름
            trouble(luck);                               // 가끔 여기서 죽거나 느려져요
        }
        int mine = write(c, """
            UPDATE photos SET state = ?
             WHERE id = ? AND turn = ? AND state = 'CHECKING'""",
            result, id, turn);                           // 내 차례가 지났으면 0줄
        if (mine == 0) stale.incrementAndGet();
    }
    // #endregion
    static void trouble(Random luck) throws InterruptedException {
        int n = luck.nextInt(100); if (n < 12) { died.incrementAndGet(); throw new Died(); } if (n < 20) Thread.sleep(1_300);
    }
    static byte[] shrink(BufferedImage from, int width) throws IOException {
        var to = new BufferedImage(width, from.getHeight() * width / from.getWidth(), BufferedImage.TYPE_INT_RGB); var g = to.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); g.drawImage(from, 0, 0, to.getWidth(), to.getHeight(), null); g.dispose();
        var out = new ByteArrayOutputStream(); ImageIO.write(to, "jpg", out); return out.toByteArray();
    }
    static void put(String key, byte[] body) { s3.putObject(b -> b.bucket(BUCKET).key(key), RequestBody.fromBytes(body)); made.incrementAndGet(); }

    static void upload(HikariDataSource db, int n) throws Exception {
        var id = "p%03d".formatted(n);
        try (var c = db.getConnection()) { write(c, "INSERT INTO photos (id, owner) VALUES (?, ?)", id, "U" + n % 7); }
        if (n % 18 == 0) return;                                                               // 주소만 받고 올리지 않음
        byte[] body = n % 9 == 1 ? "<script>alert(1)</script>".repeat(50).getBytes() : photo(n, 1_600);     // 사진인 척하는 글
        s3.putObject(b -> b.bucket(BUCKET).key("raw/" + id), RequestBody.fromBytes(body));
        if (n % 3 != 2) for (int i = 0; i <= n % 2; i++) try (var c = db.getConnection()) { arrived(c, id); }     // 셋 중 하나는 통지가 사라지고, 어떤 것은 두 번 와요
    }

    public static void main(String[] args) throws Exception {
        try { s3.createBucket(b -> b.bucket(BUCKET)); } catch (BucketAlreadyOwnedByYouException | BucketAlreadyExistsException e) {
            for (var o : s3.listObjectsV2(b -> b.bucket(BUCKET)).contents()) s3.deleteObject(b -> b.bucket(BUCKET).key(o.key())); }
        try (var c = open(); var db = pool(12)) {
            script(c, """
                DROP TABLE IF EXISTS photos;
                CREATE TABLE photos (id text PRIMARY KEY, owner text NOT NULL, state text NOT NULL DEFAULT 'WAITING', turn int NOT NULL DEFAULT 0, until timestamptz, made_at timestamptz NOT NULL DEFAULT now())""");
            var stop = new AtomicBoolean(); var beat = Executors.newScheduledThreadPool(1);
            beat.scheduleWithFixedDelay(() -> { try (var x = db.getConnection()) { lookForLost(x); } catch (Exception e) { e.printStackTrace(); } }, 300, 300, TimeUnit.MILLISECONDS);
            try (var crew = Executors.newFixedThreadPool(7)) {
                for (int w = 0; w < 4; w++) { var luck = new Random(55 + w); crew.submit(() -> {
                    while (!stop.get()) try (var x = db.getConnection()) {
                        String job = one(x, TAKE); if (job == null) { Thread.sleep(50); continue; }
                        var cell = job.split(" "); work(x, cell[0], Integer.parseInt(cell[1]), luck);
                    } catch (Died d) { /* 작업자가 죽음. 맡은 시간이 끝나면 다른 작업자가 가져가요 */ } catch (Exception e) { e.printStackTrace(); }
                }); }
                crew.submit(() -> { while (!stop.get()) try {                                   // 구경꾼. 공개된 사진은 늘 두 크기가 다 있어야 해요
                    for (var id : rows(c, "SELECT id FROM photos WHERE state = 'READY' ORDER BY random() LIMIT 5")) for (int w : new int[] {640, 160}) if (!exists("view/" + id + "-" + w + ".jpg")) leaked.incrementAndGet();
                    Thread.sleep(20); } catch (Exception e) { e.printStackTrace(); } });
                for (int n = 1; n <= 90; n++) { upload(db, n); Thread.sleep(20); }
                long until = System.currentTimeMillis() + 30_000;
                while (System.currentTimeMillis() < until) try (var x = db.getConnection()) {
                    if (((Long) one(x, "SELECT count(*) FROM photos WHERE state IN ('WAITING', 'UPLOADED', 'CHECKING')")) == 0) break; Thread.sleep(100); }
                Thread.sleep(1_500); stop.set(true);
            }
            beat.shutdownNow();
            say("[사진 90장. 통지는 셋에 하나꼴로 사라지고, 작업자는 가끔 죽거나 느려져요]");
            for (var line : rows(c, "SELECT state, count(*) FROM photos GROUP BY state ORDER BY state")) { var cell = line.split(" \\| "); say("  %s%s장", pad(cell[0], 12), cell[1]); }
            var views = s3.listObjectsV2(b -> b.bucket(BUCKET).prefix("view/")).contents().size(); long ready = one(c, "SELECT count(*) FROM photos WHERE state = 'READY'");
            say("  통지 없이 찾아낸 것 %d장, 도중에 죽은 작업 %d번, 늦어서 버려진 결과 %d번", found.get(), died.get(), stale.get());
            say("  만든 그림 %d개 -> 남은 그림 %d개 (공개 %d장 × 두 크기)", made.get(), views, ready);
            say("  공개됐는데 그림이 없던 순간 %d번", leaked.get());

            // #region sweep
            int trash = 0;                                       // 주인이 없는 원본을 치워요
            for (var o : s3.listObjectsV2(b -> b.bucket(BUCKET).prefix("raw/")).contents()) {
                String state = one(c, "SELECT state FROM photos WHERE id = ?",
                    o.key().substring(4));
                if (state == null || state.equals("REJECTED") || state.equals("EXPIRED")) {
                    s3.deleteObject(b -> b.bucket(BUCKET).key(o.key())); trash++;
                }
            }
            // #endregion
            say("  치운 원본 %d개, 남은 원본 %d개", trash, s3.listObjectsV2(b -> b.bucket(BUCKET).prefix("raw/")).contents().size());
            check(views == ready * 2 && leaked.get() == 0, "그림 수가 맞지 않아요");
        }
    }
}
