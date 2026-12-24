package study.ch25;

import org.openapitools.openapidiff.core.OpenApiCompare;

/** 명세 두 개만 비교하면 누가 쓰는지는 몰라요. */
public class SpecDiff {
    public static void main(String[] args) throws Exception {
        String v1;
        try (var in = SpecDiff.class.getResourceAsStream("/openapi.yaml")) { v1 = new String(in.readAllBytes()); }
        for (Change c : Change.values()) {
            // #region diff
            var diff = OpenApiCompare.fromContents(v1, c.spec(v1));
            String told = diff.isUnchanged() ? "같음"
                    : diff.isCompatible() ? "호환됨" : "깨짐";
            // #endregion
            System.out.println(c + ": " + told);
        }
    }
}
