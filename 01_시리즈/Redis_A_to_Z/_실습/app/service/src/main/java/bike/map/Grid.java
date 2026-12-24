package bike.map;

import java.util.ArrayList;
import java.util.List;

/** 지도를 같은 크기로 잘라요. cut이 50이면 1도를 50칸으로, 한 칸은 위도 0.02도(약 2.2km)예요. */
public record Grid(int cut) {
    // #region tiles
    public String of(double lat, double lon) {
        return (int) Math.floor(lat * cut) + "-" + (int) Math.floor(lon * cut);
    }
    /** 화면에 걸치는 조각을 모두 골라요. */
    public List<String> cover(double south, double west, double north, double east) {
        var out = new ArrayList<String>();
        for (int y = (int) Math.floor(south * cut); y <= (int) Math.floor(north * cut); y++)
            for (int x = (int) Math.floor(west * cut); x <= (int) Math.floor(east * cut); x++)
                out.add(y + "-" + x);
        return out;
    }
    // #endregion
}
