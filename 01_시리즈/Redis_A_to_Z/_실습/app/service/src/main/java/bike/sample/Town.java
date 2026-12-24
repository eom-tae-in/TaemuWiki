package bike.sample;

import bike.map.Grid;

import java.util.Random;

/** 연습용 도시. 대여소 2,700곳이 동네 25곳에 모여 있고, 자전거가 한 곳에 평균 10대 서 있어요. 모두 지어낸 자료예요. */
public final class Town {
    public static final int STATIONS = 2_700, BIKES = 27_000;
    static final double SOUTH = 37.45, NORTH = 37.69, WEST = 126.80, EAST = 127.15;
    public final double[] lat = new double[STATIONS], lon = new double[STATIONS];

    public Town(long seed) {
        var r = new Random(seed); double[][] center = new double[25][];
        for (int i = 0; i < 25; i++) center[i] = new double[]{SOUTH + r.nextDouble() * (NORTH - SOUTH), WEST + r.nextDouble() * (EAST - WEST)};
        for (int i = 0; i < STATIONS; i++) {
            var c = center[r.nextInt(25)];
            lat[i] = clamp(c[0] + r.nextGaussian() * 0.018, SOUTH, NORTH); lon[i] = clamp(c[1] + r.nextGaussian() * 0.022, WEST, EAST);
        }
    }
    private static double clamp(double v, double lo, double hi) { return Math.round(Math.max(lo, Math.min(hi, v)) * 100_000) / 100_000.0; }
    public static String id(int i) { return String.format("S%04d", i + 1); }

    public static String bike(int i) { return String.format("B%05d", i + 1); }
    /** i번째 자전거가 서 있는 대여소. 아래 SQL의 CRC32와 같은 셈이에요. */
    public static int stationOf(int i) { var c = new java.util.zip.CRC32(); c.update(String.valueOf(i + 1).getBytes()); return (int) (c.getValue() % STATIONS); }

    /** 대여소와 자전거를 넣는 SQL. ;로 나뉘어 있어요. */
    public String sql(String tenant, Grid grid) {
        var s = new StringBuilder("INSERT INTO station VALUES ");
        for (int i = 0; i < STATIONS; i++)
            s.append(i == 0 ? "" : ",").append(String.format(java.util.Locale.ROOT, "('%s','%s','%d번 대여소 앞 광장',%.5f,%.5f,'%s')", tenant, id(i), i + 1, lat[i], lon[i], grid.of(lat[i], lon[i])));
        s.append(";\n");
        String n = "WITH RECURSIVE n AS (SELECT /*+ SET_VAR(cte_max_recursion_depth=100000) */ 1 i UNION ALL SELECT i + 1 FROM n WHERE i < " + BIKES + ") ";
        s.append("INSERT INTO bike ").append(n).append("SELECT '").append(tenant).append("', CONCAT('B', LPAD(i, 5, '0')), IF(i % 10 < 7, 'AVAILABLE', 'HELD'), 7 FROM n;\n");
        s.append("INSERT INTO bike_place ").append(n).append("SELECT '").append(tenant).append("', CONCAT('B', LPAD(i, 5, '0')), CONCAT('S', LPAD(1 + MOD(CRC32(i), ").append(STATIONS).append("), 4, '0')) FROM n;\n");
        return s.append("ANALYZE TABLE station, bike, bike_place").toString();
    }
}
