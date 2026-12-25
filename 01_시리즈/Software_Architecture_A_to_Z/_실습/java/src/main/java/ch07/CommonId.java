package ch07;

import static kit.Kit.*;

import java.util.LinkedHashMap;
import java.util.Map;

/** 대여와 보상의 지역 번호가 우연히 같은 모양이어서 하나로 합쳤어요. 대여만 모양을 바꾸면. */
public class CommonId {
    //#region common
    /** 두 모듈이 함께 쓰는 검사. 처음에는 둘 다 "영문 대문자 한 글자"였어요. */
    static class AreaId {
        static String check(String id, boolean zonesAllowed) {
            String shape = zonesAllowed ? "[A-Z](-\\d{2})?" : "[A-Z]";   // 대여가 A-01 같은 구역을 원했어요
            if (!id.matches(shape)) throw new IllegalArgumentException("지역 번호가 아니에요: " + id);
            return id;
        }
    }
    //#endregion

    //#region own
    /** 보상이 가진 자기 검사. 대여의 구역은 들어올 때 지역으로 옮겨요. */
    static String walletArea(String rentalArea) {
        String area = rentalArea.split("-")[0];
        if (!area.matches("[A-Z]"))
            throw new IllegalArgumentException("지갑이 없는 지역: " + rentalArea);
        return area;
    }
    //#endregion

    public static void main(String[] args) {
        say("[보상도 함께 쓰는 검사] 대여가 구역을 붙이기 전 A, 붙인 뒤 A-01");
        say("  바꾸기 전  A-01 → %s", attempt(() -> AreaId.check("A-01", false)));
        var shared = new LinkedHashMap<String, Integer>();
        pay(shared, AreaId.check("A", true) + ":R1"); pay(shared, AreaId.check("A-01", true) + ":R1");
        say("  바꾼 뒤    같은 R1을 두 번 지급: %s, 합계 %d점", shared, sum(shared));
        say("[보상이 자기 검사를 가짐]");
        var own = new LinkedHashMap<String, Integer>();
        pay(own, walletArea("A") + ":R1"); pay(own, walletArea("A-01") + ":R1");
        say("  바꾼 뒤    한 번만 지급: %s, 합계 %d점", own, sum(own));
    }

    static void pay(Map<String, Integer> ledger, String key) { ledger.putIfAbsent(key, 200); }
    static int sum(Map<String, Integer> ledger) { return ledger.values().stream().mapToInt(i -> i).sum(); }
}
