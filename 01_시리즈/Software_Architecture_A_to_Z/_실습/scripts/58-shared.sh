# 공용 라이브러리의 메서드에 칸 하나를 더했을 때, 세 팀의 빌드가 어떻게 되는지 진짜로 컴파일해 봐요. 새 칸이 필요한 것은 지도팀뿐이에요
cd "$(dirname "$0")/../teamlib" || exit 2
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
jc() { javac -encoding UTF-8 -Xlint:deprecation "$@" 2>&1 | grep -v '^Picked'; }
for v in v1 v2 bridge; do jc -d "$work/lib-$v" $v/shared/*.java; done
build() {   # 라이브러리 판을 주고 세 팀을 저마다 빌드
  local v=$1 app log; for app in rental rewards map; do
    log=$(jc -cp "$work/lib-$v" -d "$work/$v-$app" apps/$app/*.java)
    case $log in *error:*) echo "  $app: 빌드 실패";; *warning:*) echo "  $app: 됨, \"옛 부름\" 경고 1개";; *) echo "  $app: 됨";; esac
  done; }
echo "[지금 판]"; build v1
echo "[메서드를 그 자리에서 바꾼 판]"; build v2
echo "[옛 부름을 남기고 새것을 더한 판]"; build bridge
# 지도팀만 새 판으로 고쳐 빌드해요
mkdir -p "$work/src/map"; sed 's/show(300)/show(300, "en")/' apps/map/Popup.java > "$work/src/map/Popup.java"
jc -cp "$work/lib-v2" -d "$work/new-map" "$work/src/map/Popup.java"
cat > "$work/Together.java" <<'J'
public class Together {
    static void go(String team, java.util.function.Supplier<String> s) {
        try { System.out.println("  " + team + ": " + s.get()); } catch (NoSuchMethodError e) { System.out.println("  " + team + ": NoSuchMethodError"); }
    }
    public static void main(String[] a) { go("rental", () -> new rental.Receipt().text()); go("rewards", () -> new rewards.History().text()); go("map", () -> new map.Popup().text()); }
}
J
apps="$work/v1-rental:$work/v1-rewards:$work/new-map"
javac -d "$work" -cp "$apps:$work/lib-v1" "$work/Together.java" 2>&1 | grep -v '^Picked'
run() { java -Dstdout.encoding=UTF-8 -cp "$work:$apps:$work/lib-$1" Together 2>/dev/null; }
echo "[저마다 고른 판으로 빌드하고, 한 프로그램에 넣어 켬: 옛 판의 jar]"; run v1
echo "[같은 것, 새 판의 jar]"; run v2
echo "[같은 것, 옛 부름을 남긴 판의 jar]"; run bridge
