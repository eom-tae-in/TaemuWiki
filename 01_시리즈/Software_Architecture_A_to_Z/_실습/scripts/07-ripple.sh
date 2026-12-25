# 공통 라이브러리 하나를 바꾸면 누가 함께 배포해야 하는지 jdeps로 세요. 네 모듈을 저마다 jar로 만들어요
cd "$(dirname "$0")/../shared-lab" || exit 2
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
javac -encoding UTF-8 -d "$work/all" */*.java 2>&1 | grep -v '^Picked'
for m in common rental reward map stats; do jar --create --file "$work/$m.jar" -C "$work/all" $m 2>/dev/null; done
who() { for m in rental reward map stats; do jdeps -verbose:class -cp "$work/common.jar" "$work/$m.jar" 2>/dev/null | grep -q "common.$1" && printf '%s ' $m; done; }
echo "공통 라이브러리를 쓰는 모듈     $(for m in rental reward map stats; do jdeps -summary -cp "$work/common.jar" "$work/$m.jar" 2>/dev/null | grep -q common.jar && printf '%s ' $m; done)"
echo "AreaId를 정말 쓰는 모듈         $(who AreaId)"
echo "Money를 정말 쓰는 모듈          $(who Money)"
cp -r . "$work/src"; sed -i 's/MAX = 1/MAX = 4/' "$work/src/common/AreaId.java"
(cd "$work/src" && javac -encoding UTF-8 -d "$work/new" common/*.java) 2>&1 | grep -v '^Picked'
cat > "$work/Look.java" <<'J'
public class Look { public static void main(String[] a) { System.out.println(new map.Maps().label("A")); } }
J
javac -d "$work" -cp "$work/map.jar" "$work/Look.java" 2>&1 | grep -v '^Picked'
echo "공통 jar만 새것으로 바꾼 뒤     map은 \"$(java -Dstdout.encoding=UTF-8 -cp "$work:$work/new:$work/map.jar" Look 2>/dev/null)\"이라고 말해요 (새 값은 4)"
