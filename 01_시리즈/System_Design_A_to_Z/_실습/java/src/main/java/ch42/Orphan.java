package ch42;

import static lab.Lab.*;
import java.sql.*;
import java.util.*;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.model.S3Object;

/** DB의 줄과 저장소의 파일이 어긋난 다섯 경우를 만들고, 정리 작업이 무엇을 고치고 무엇을 건드리지 않는지 봐요. */
public class Orphan {
    static final String OLD = "2026-12-23/", NEW = "2026-12-24/";
    static Connection c;
    static void row(String id, String state, String made) throws SQLException { write(c, "INSERT INTO photo VALUES (?, ?, ?::timestamptz)", id, state, made); }
    static void file(String key) { Store.s3.putObject(b -> b.bucket(Store.BUCKET).key(key), RequestBody.fromString("사진")); }
    static List<String> files(String day) { return Store.s3.listObjectsV2(b -> b.bucket(Store.BUCKET).prefix(day)).contents().stream().map(S3Object::key).toList(); }
    static void make() throws Exception {
        Store.fresh(); script(c, "DROP TABLE IF EXISTS photo; CREATE TABLE photo (id text PRIMARY KEY, state text NOT NULL, made timestamptz NOT NULL)");
        for (int i = 0; i < 107; i++) {
            String k = (i < 100 ? OLD : NEW) + "P%03d".formatted(i), day = i < 100 ? "2026-12-23 09:00+09" : "2026-12-24 08:55+09";
            if (i < 60) { row(k, "READY", day); file(k); }                          // 멀쩡함
            else if (i < 75) row(k, "WAITING", day);                                // 주소만 받고 안 올림
            else if (i < 85) { row(k, "WAITING", day); file(k); }                   // 올렸는데 "다 올렸어요"가 안 옴
            else if (i < 95) file(k);                                              // 신고를 지웠는데 파일이 남음
            else if (i < 100) row(k, "READY", day);                                 // 줄은 있는데 파일이 없음
            else { row(k, "WAITING", day); file(k); }                              // 5분 전에 올라옴. 아직 하는 중
        }
    }
    // #region sweep
    static void sweep(Map<String, Integer> did) throws SQLException {
        String now = "2026-12-24 09:00+09";
        for (String id : rows(c, "SELECT id FROM photo WHERE state = 'WAITING'"
                + " AND made < ?::timestamptz - interval '1 hour'", now)) {
            boolean there = Store.exists(id);                       // 알림이 안 왔을 뿐일 수 있어요
            write(c, "UPDATE photo SET state = ? WHERE id = ? AND state = 'WAITING'",
                there ? "CHECKING" : "EXPIRED", id);
            did.merge(there ? "검사로 보냄" : "안 올린 것으로 닫음", 1, Integer::sum);
        }
        for (String key : files(OLD))                                // 어제 것만 봐요
            if (rows(c, "SELECT 1 FROM photo WHERE id = ?", key).isEmpty()) {
                Store.s3.deleteObject(b -> b.bucket(Store.BUCKET).key(key));
                did.merge("주인 없는 파일 지움", 1, Integer::sum);
            }
        for (String id : rows(c, "SELECT id FROM photo WHERE state = 'READY'"))
            if (!Store.exists(id)) did.merge("파일을 잃은 줄, 사람에게", 1, Integer::sum);
    }
    // #endregion
    static void careless(Map<String, Integer> did) throws SQLException {                 // "READY가 아닌 파일은 쓰레기"라고 본 청소
        for (String day : List.of(OLD, NEW)) for (String key : files(day)) if (rows(c, "SELECT 1 FROM photo WHERE id = ? AND state = 'READY'", key).isEmpty()) {
            Store.s3.deleteObject(b -> b.bucket(Store.BUCKET).key(key)); int i = Integer.parseInt(key.substring(key.length() - 3));
            did.merge(i >= 100 ? "지금 올리는 중인 사진을 지움" : i < 85 ? "알림만 안 온 사진을 지움" : "주인 없는 파일 지움", 1, Integer::sum);
        }
    }
    public static void main(String[] a) throws Exception {
        c = open(); make(); var did = new LinkedHashMap<String, Integer>(); careless(did);
        say("[READY가 아니면 지우기]"); did.forEach((k, v) -> say("  %s%d", pad(k, 34), v));
        make(); did.clear(); sweep(did); say("[까닭을 나눠 정리하기]"); did.forEach((k, v) -> say("  %s%d", pad(k, 34), v)); did.clear(); sweep(did);
        say("  %s%s", pad("한 번 더 돌리면", 34), did); say("  %s%d", pad("5분 전에 올라온 사진", 34), files(NEW).size());
        var part = Store.s3.createMultipartUpload(b -> b.bucket(Store.BUCKET).key("2026-12-24/BIG")); Store.s3.uploadPart(b -> b.bucket(Store.BUCKET).key("2026-12-24/BIG").uploadId(part.uploadId()).partNumber(1), RequestBody.fromBytes(new byte[5_000_000]));
        say("[나눠 올리다 만 5MB]"); say("  %s%b", pad("파일 목록에 보이나", 34), files(NEW).contains("2026-12-24/BIG"));
        var left = Store.s3.listMultipartUploads(b -> b.bucket(Store.BUCKET)).uploads(); say("  %s%d", pad("올리다 만 것의 목록", 34), left.size());
        for (var u : left) Store.s3.abortMultipartUpload(b -> b.bucket(Store.BUCKET).key(u.key()).uploadId(u.uploadId())); say("  %s%d", pad("그만두기를 부른 뒤", 34), Store.s3.listMultipartUploads(b -> b.bucket(Store.BUCKET)).uploads().size()); c.close();
    }
}
