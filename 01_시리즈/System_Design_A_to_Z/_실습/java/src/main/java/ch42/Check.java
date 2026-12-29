package ch42;

import static lab.Lab.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** 올라온 파일의 속을 보고, 새로 그려서 저장해요. */
public class Check {
    record Made(int width, int height, byte[] body) {}
    // #region check
    static Made clean(byte[] raw, int longSide) throws IOException {
        if (!(raw.length > 3 && (raw[0] & 0xff) == 0xff && (raw[1] & 0xff) == 0xd8)
            && !(raw.length > 8 && raw[1] == 'P' && raw[2] == 'N' && raw[3] == 'G'))
            throw new IOException("사진이 아니에요");             // 이름이 아니라 첫 글자들을 봐요
        try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(raw))) {
            var reader = ImageIO.getImageReaders(in).next(); reader.setInput(in);
            long pixels = (long) reader.getWidth(0) * reader.getHeight(0);   // 머리말만 읽어요
            if (pixels > 50_000_000)
                throw new IOException(
                    "펼치면 너무 커요: %,d만 화소".formatted(pixels / 10_000));
            return draw(reader.read(0), longSide);                 // 이제 펼쳐서 새로 그려요
        }
    }
    // #endregion
    static Made draw(BufferedImage from, int longSide) throws IOException {
        double k = Math.min(1, (double) longSide / Math.max(from.getWidth(), from.getHeight())); int w = Math.max(1, (int) (from.getWidth() * k)), h = Math.max(1, (int) (from.getHeight() * k));
        var to = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); var g = to.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); g.drawImage(from, 0, 0, w, h, null); g.dispose();
        var out = new ByteArrayOutputStream(); ImageIO.write(to, "jpg", out); return new Made(w, h, out.toByteArray());
    }
    static byte[] photo(int w, int h) throws IOException {                      // 무늬가 있는 가짜 사진
        var i = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); var r = new Random(42);
        for (int y = 0; y < h; y += 8) for (int x = 0; x < w; x += 8) { int c = Color.HSBtoRGB((x + y) / 3000f, .5f, .6f + r.nextFloat() * .4f); for (int j = 0; j < 8 && y + j < h; j++) for (int k = 0; k < 8 && x + k < w; k++) i.setRGB(x + k, y + j, c); }
        var out = new ByteArrayOutputStream(); ImageIO.write(i, "jpg", out); return out.toByteArray();
    }
    static byte[] withNote(byte[] jpg, String note) {                             // 사진 앞머리에 촬영 위치를 끼워 넣어요(EXIF 자리)
        byte[] n = ("Exif\0\0" + note).getBytes(StandardCharsets.UTF_8); var o = new ByteArrayOutputStream(); o.write(jpg, 0, 2); o.write(0xff); o.write(0xe1); o.write((n.length + 2) >> 8); o.write(n.length + 2); o.writeBytes(n); o.write(jpg, 2, jpg.length - 2); return o.toByteArray();
    }
    static byte[] bomb() throws IOException { var i = new BufferedImage(20000, 20000, BufferedImage.TYPE_BYTE_BINARY); var o = new ByteArrayOutputStream(); ImageIO.write(i, "png", o); return o.toByteArray(); }
    static boolean has(byte[] b, String s) { return new String(b, StandardCharsets.ISO_8859_1).contains(s); }
    static byte[] join(byte[] x, String tail) { var o = new ByteArrayOutputStream(); o.writeBytes(x); o.writeBytes(tail.getBytes()); return o.toByteArray(); }
    static String size(long n) { return n < 1000 ? n + "B" : n < 1_000_000 ? "%,dKB".formatted(n / 1000) : "%.1fMB".formatted(n / 1e6); }

    public static void main(String[] a) throws Exception {
        ImageIO.setUseCache(false); var good = withNote(photo(4000, 3000), "GPS 37.5665,126.9780");
        var files = new LinkedHashMap<String, byte[]>(); files.put("보통 사진", good); files.put("이름만 .jpg인 HTML", "<script>alert(1)</script>".getBytes()); files.put("하얀 화면 PNG", bomb()); files.put("뒤에 스크립트를 붙인 사진", join(good, "<script>alert(1)</script>"));
        clean(good, 320);
        say("올라온 것                    크기      결과");
        for (var f : files.entrySet()) {
            byte[] raw = f.getValue(); String head = pad(f.getKey(), 28) + pad(size(raw.length), 10);
            try {
                long t = System.nanoTime(); var view = clean(raw, 1600); var thumb = clean(raw, 320); double ms = (System.nanoTime() - t) / 1e6;
                say("%s보기용 %d×%d %s, 썸네일 %s (%.0fms)", head, view.width, view.height, size(view.body.length), size(thumb.body.length), ms);
                say("%s위치 %s → %s, 스크립트 %s → %s", " ".repeat(38), has(raw, "GPS") ? "있음" : "없음", has(view.body, "GPS") ? "있음" : "없음", has(raw, "<script") ? "있음" : "없음", has(view.body, "<script") ? "있음" : "없음");
            } catch (IOException e) { say("%s거절: %s", head, e.getMessage()); }
        }
        say(""); say("하얀 화면을 그대로 펼치면 %s (20,000 × 20,000 × 3바이트)", size(20000L * 20000 * 3));
    }
}
