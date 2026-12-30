package lab;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 12-06에서 써요. 같은 자료를 여러 모양으로 주고받아요. */
@RestController
class Bodies {
    record Station(long id, String name, int bikes) {}
    static final List<Station> ALL = List.of(new Station(1, "서울역", 12), new Station(2, "시청", 3));

    /** Accept에 따라 JSON이나 CSV로 답해요 */
    @GetMapping(path = "/stations", produces = MediaType.APPLICATION_JSON_VALUE)
    List<Station> json() { return ALL; }

    @GetMapping(path = "/stations", produces = "text/csv;charset=UTF-8")
    String csv() {
        var out = new StringBuilder("id,name,bikes\n");
        ALL.forEach(s -> out.append(s.id()).append(',').append(s.name()).append(',').append(s.bikes()).append('\n'));
        return out.toString();
    }

    /** 폼으로 온 신고 */
    @PostMapping(path = "/reports", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    Map<String, Object> form(@RequestParam int bike, @RequestParam String note) {
        return Map.of("got", "form", "bike", bike, "note", note);
    }

    /** JSON으로 온 신고 */
    record Report(int bike, String note) {}
    @PostMapping(path = "/reports", consumes = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> jsonReport(@RequestBody Report r) {
        return Map.of("got", "json", "bike", r.bike(), "note", r.note());
    }

    /** 사진이 붙은 신고. 파일 이름은 보여 주기만 하고 저장에는 쓰지 않아요 */
    @PostMapping(path = "/reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Map<String, Object> multi(@RequestPart("bike") String bike, @RequestPart("photo") MultipartFile photo) {
        return Map.of("got", "multipart", "bike", bike, "name", String.valueOf(photo.getOriginalFilename()),
                "type", String.valueOf(photo.getContentType()), "bytes", photo.getSize());
    }

    /** 받은 본문을 글자 그대로 */
    @PostMapping(path = "/raw", produces = "text/plain;charset=UTF-8")
    String raw(HttpServletRequest q, @RequestBody(required = false) byte[] body) {
        return q.getContentType() + "\n" + (body == null ? 0 : body.length) + "바이트\n"
                + new String(body == null ? new byte[0] : body, StandardCharsets.UTF_8) + "\n";
    }

    /** 자바의 큰 번호를 숫자와 글자로 */
    record Big(long asNumber, @JsonFormat(shape = JsonFormat.Shape.STRING) long asText) {}
    @GetMapping("/big")
    Big big() { return new Big(9007199254740993L, 9007199254740993L); }
}
