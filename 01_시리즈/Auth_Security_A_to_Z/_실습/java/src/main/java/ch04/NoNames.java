package ch04;

import static kit.Kit.*;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** 이름을 지운 이동 기록에서 무엇을 알아낼 수 있을까요? */
public class NoNames {
    // #region trail
    /** 이름은 지웠고 임시 번호만 남긴 대여 기록이에요. */
    record Trip(String who, String hour, String from, String to) { }
    static final List<Trip> TRIPS = List.of(
            new Trip("x7", "08", "S1", "S9"), new Trip("x7", "18", "S9", "S1"),
            new Trip("x7", "08", "S1", "S9"), new Trip("x7", "19", "S9", "S1"),
            new Trip("x7", "08", "S1", "S9"), new Trip("x7", "20", "S4", "S1"),
            new Trip("k2", "13", "S4", "S9"), new Trip("k2", "15", "S9", "S4"));

    static String guess(String who) {
        var morning = most(TRIPS.stream().filter(t -> t.who.equals(who))
                .filter(t -> t.hour.compareTo("10") < 0).map(Trip::from).toList());
        var evening = most(TRIPS.stream().filter(t -> t.who.equals(who))
                .filter(t -> t.hour.compareTo("17") > 0).map(Trip::to).toList());
        if (morning.equals("없음")) return "모르겠음";
        return morning.equals(evening) ? "집 근처로 보이는 곳 " + morning : "모르겠음";
    }
    // #endregion
    static String most(List<String> l) {
        return l.stream().collect(Collectors.groupingBy(s -> s, TreeMap::new, Collectors.counting())).entrySet().stream()
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("없음");
    }

    public static void main(String[] args) {
        for (String who : List.of("x7", "k2")) say("임시 번호 %s: %s", who, guess(who));
    }
}
