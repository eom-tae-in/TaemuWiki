package study.answers;

import java.util.*;

/** 연습문제 31. 재고 10개, 버전 3에서 시작해요. 증분이 5, 4, 5, 7의 순서로 와요. */
public class StockOrder {
    record Change(int version, int delta) {}
    public static void main(String[] args) {
        var arrived = List.of(new Change(5, -2), new Change(4, +10), new Change(5, -2), new Change(7, -1));
        int stock = 10, version = 3;
        for (Change c : arrived) if (c.version() > version) { stock += c.delta(); version = c.version(); }
        System.out.printf("큰 번호만 받기: %d개, 버전 %d%n", stock, version);
        stock = 10; version = 3;
        for (Change c : arrived) stock += c.delta();
        System.out.printf("온 대로 모두 더하기: %d개%n", stock);
        stock = 10;
        var waiting = new TreeMap<Integer, Integer>();
        for (Change c : arrived) {
            if (c.version() > version) waiting.put(c.version(), c.delta());
            while (waiting.containsKey(version + 1)) stock += waiting.remove(++version);
        }
        System.out.printf("번호 순서대로: %d개, 버전 %d, 기다리는 것 %s, 빈 번호 %d%n", stock, version, waiting.keySet(), version + 1);
    }
}
