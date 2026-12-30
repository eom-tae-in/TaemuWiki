package lab;

import com.google.protobuf.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import tools.jackson.databind.json.JsonMapper;

/** 같은 자료를 JSON과 프로토콜 버퍼로 적어 견줘요. 사용: Wire bytes | track | time | change */
public class Wire {
    record Bike(long id, String place, int battery) { }
    record Point(double lat, double lon, long at) { }
    record Ride(List<Point> places) { }
    static final JsonMapper json = new JsonMapper();

    static String hex(byte[] b) { return HexFormat.ofDelimiter(" ").formatHex(b); }
    static byte[] gzip(byte[] b) throws IOException { var o = new ByteArrayOutputStream(); try (var g = new GZIPOutputStream(o)) { g.write(b); } return o.toByteArray(); }

    static Ride ride() {                                     // 1초마다 하나씩, 주행 기록 1,000개
        var r = new Random(7); double lat = 37.5563, lon = 126.9101; long at = 1798113600L; var l = new ArrayList<Point>();
        for (int i = 0; i < 1000; i++) { lat += (r.nextInt(9) - 4) / 1e5; lon += (r.nextInt(9) - 2) / 1e5; l.add(new Point(Math.round(lat * 1e6) / 1e6, Math.round(lon * 1e6) / 1e6, at + i)); }
        return new Ride(l);
    }
    static lab.old.Ride proto(Ride r) {
        var b = lab.old.Ride.newBuilder();
        for (var p : r.places) b.addPlaces(lab.old.Place.newBuilder().setLat(p.lat).setLon(p.lon).setAt(p.at));
        return b.build();
    }

    static lab.old.Track track(Ride r) {                      // 앞의 점과의 차이만
        var b = lab.old.Track.newBuilder().setStart(r.places.getFirst().at); long lat = 0, lon = 0, at = r.places.getFirst().at;
        for (var p : r.places) {
            long y = Math.round(p.lat * 1e6), x = Math.round(p.lon * 1e6);
            b.addLat((int) (y - lat)).addLon((int) (x - lon)).addSec((int) (p.at - at)); lat = y; lon = x; at = p.at;
        }
        return b.build();
    }

    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "bytes" -> {
                var j = json.writeValueAsBytes(new Bike(123, "마포", 80));
                var p = lab.old.Bike.newBuilder().setId(123).setPlace("마포").setBattery(80).build().toByteArray();
                System.out.println("JSON     " + j.length + "바이트  " + new String(j, "UTF-8"));
                System.out.println("protobuf " + p.length + "바이트  " + hex(p));
                for (int v : new int[] {1, 127, 128, 300, -1}) System.out.printf("battery %4d  %s%n", v, hex(lab.old.Bike.newBuilder().setBattery(v).build().toByteArray()));
                System.out.println("battery    0  (" + lab.old.Bike.newBuilder().setBattery(0).build().toByteArray().length + "바이트)");
            }
            case "track" -> {
                var r = ride(); byte[] j = json.writeValueAsBytes(r), p = proto(r).toByteArray();
                System.out.printf("주행 기록 1,000개   JSON %,d   protobuf %,d%n", j.length, p.length);
                System.out.printf("gzip으로 줄이면     JSON %,d   protobuf %,d%n", gzip(j).length, gzip(p).length);
                byte[] t = track(r).toByteArray(); System.out.printf("차이만 정수로       protobuf %,d   gzip까지 %,d%n", t.length, gzip(t).length);
            }
            case "time" -> {
                var r = ride(); var m = proto(r); byte[] j = json.writeValueAsBytes(r), p = m.toByteArray();
                for (int round = 0; round < 6; round++) {
                    long t0 = System.nanoTime(); int n = 2000; long keep = 0;
                    for (int i = 0; i < n; i++) keep += json.writeValueAsBytes(r).length;                    long t1 = System.nanoTime();
                    for (int i = 0; i < n; i++) keep += proto(r).toByteArray().length;                        long t2 = System.nanoTime();
                    for (int i = 0; i < n; i++) keep += json.readValue(j, Ride.class).places().size();        long t3 = System.nanoTime();
                    for (int i = 0; i < n; i++) keep += lab.old.Ride.parseFrom(p).getPlacesCount();           long t4 = System.nanoTime();
                    if (round == 5) System.out.printf("쓰기 JSON %.0fµs  protobuf %.0fµs   읽기 JSON %.0fµs  protobuf %.0fµs%s%n",
                            (t1 - t0) / 1e3 / n, (t2 - t1) / 1e3 / n, (t3 - t2) / 1e3 / n, (t4 - t3) / 1e3 / n, keep == 0 ? "!" : "");
                }
            }
            case "change" -> {
                var fresh = lab.good.Bike.newBuilder().setId(123).setPlace("마포").setPrice(1500).build();
                var reused = lab.bad.Bike.newBuilder().setId(123).setPlace("마포").setPrice(1500).build();
                System.out.println("새 번호로 보냄    옛 앱이 본 battery " + lab.old.Bike.parseFrom(fresh.toByteArray()).getBattery());
                System.out.println("번호를 다시 씀    옛 앱이 본 battery " + lab.old.Bike.parseFrom(reused.toByteArray()).getBattery());
                var again = lab.good.Bike.parseFrom(lab.old.Bike.parseFrom(fresh.toByteArray()).toByteArray());
                System.out.println("옛 앱을 거쳐 옴   price " + again.getPrice());
                System.out.println("할인을 안 적음    hasDiscount " + fresh.hasDiscount() + ", 값 " + fresh.getDiscount());
                System.out.println("할인을 0으로      hasDiscount " + fresh.toBuilder().setDiscount(0).build().hasDiscount());
            }
        }
    }
}
