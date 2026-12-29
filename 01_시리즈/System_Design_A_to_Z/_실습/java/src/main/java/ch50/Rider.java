package ch50;

import static lab.Lab.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** 한 지역의 대여를 0.02초마다 저장하고, 가끔 지난 대여를 반납으로 바꿔요. 어디에 쓸지는 파일 한 줄로 받아요.
 *  쓰는 법: Rider 지역 주소파일 멈춤파일 */
public class Rider {
    public static void main(String[] a) throws Exception {
        Path where = Path.of(a[1]), stop = Path.of(a[2]); var ids = new ArrayList<Long>(); String now = ""; Connection c = null; int failed = 0; double worst = 0; long last = 0;
        while (!Files.exists(stop)) {
            String to = Files.readString(where).strip();
            if (!to.equals(now)) { if (c != null) c.close(); c = null; now = to; }
            if (to.equals("멈춤")) { Thread.sleep(2); continue; }                      // 새 요청은 문 앞에서 기다려요
            try {
                if (c == null) c = DriverManager.getConnection(to);
                ids.add(one(c, "INSERT INTO rides(tenant, bike) VALUES (?, 'B7') RETURNING id", a[0]));
                if (ids.size() % 3 == 0) write(c, "UPDATE rides SET state = 'RETURNED' WHERE tenant = ? AND id = ?", a[0], ids.get(ids.size() / 2));
                long t = System.nanoTime(); if (last > 0) worst = Math.max(worst, (t - last) / 1e6); last = t;
            } catch (SQLException e) { failed++; }
            Thread.sleep(20);
        }
        long there = 0; try (var end = DriverManager.getConnection(now)) { for (long id : ids) if (one(end, "SELECT 1 FROM rides WHERE tenant = ? AND id = ?", a[0], id) != null) there++; }
        say("  %s지역: 답한 대여 %d건, DB에 있는 것 %d건, 실패 %d건, 가장 긴 멈춤 %.2f초", a[0], ids.size(), there, failed, worst / 1000);
        System.exit(0);
    }
}
