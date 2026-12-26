# 09장: 같은 소스가 다른 컴퓨터에서 깨지는 까닭들. JRE만 있는 곳, 낮은 자바, 로캘과 시간대
. "$(dirname "$0")/../common.sh"; cp -r "$LAB08/demo/pom.xml" "$LAB08/demo/src" "$TMP/"; cp -r ~/.m2/repository "$TMP/m2"; cp ~/.m2/settings.xml "$TMP/" 2> /dev/null || echo "<settings/>" > "$TMP/settings.xml"; cd "$TMP"
MVN=$(dirname "$(dirname "$(readlink -f "$(command -v mvn)")")")
in_() { local img=$1; shift; docker run --rm --network none -v "$TMP:/w" -v "$MVN:/mvn:ro" -w /w -e HOME=/tmp "$img" "$@" 2>&1; }
( say "[자바 21 JRE: 실행 도구만 있어요]"; in_ eclipse-temurin:21-jre sh -c 'java -version 2>&1 | sed -n 2p; command -v javac || echo "javac 없음"; cp -r pom.xml src /tmp; cd /tmp; /mvn/bin/mvn -s /w/settings.xml -o -B -ntp -Dmaven.repo.local=/w/m2 compile | grep -m1 -oE "No compiler is provided.*"' | sed 's/^/  /' ) > 1.txt &
( mkdir j17; app_java -version > /dev/null 2>&1; echo 'class Hi { public static void main(String[] a) { System.out.println("안녕 " + Runtime.version().feature()); } }' > j17/Hi.java
  env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS javac -d j17/new j17/Hi.java; env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS javac --release 17 -d j17/old j17/Hi.java
  say "[자바 17에서 실행]"; say "  21로 컴파일:           $(in_ eclipse-temurin:17-jre java -cp j17/new Hi | grep -m1 -oE 'UnsupportedClassVersionError|class file version [0-9.]+|안녕.*' | head -1), $(in_ eclipse-temurin:17-jre java -cp j17/new Hi | grep -oE 'class file version [0-9.]+|up to [0-9.]+' | paste -sd' ')"
  say "  --release 17로 컴파일: $(in_ eclipse-temurin:17-jre env LC_ALL=C.UTF-8 java -cp j17/old Hi)" ) > 2.txt &
#region env
cat > Env.java <<'J'
import java.nio.charset.Charset; import java.nio.file.*; import java.time.*;
class Env {
    public static void main(String[] a) throws Exception {
        String file;
        try { file = Files.exists(Path.of("지역.txt")) ? "찾음" : "없음"; } catch (InvalidPathException e) { file = "InvalidPathException"; }
        var out = new java.io.PrintStream(System.out, true, "UTF-8");      // 이 줄 자체가 깨지지 않게
        out.printf("%s\t%s\t%s\t%s\t%s%n", Charset.defaultCharset(), System.getProperty("stdout.encoding"), file,
            LocalDate.ofInstant(Instant.parse("2026-12-24T22:30:00Z"), ZoneId.systemDefault()), "I".toLowerCase());
    }
}
J
#endregion env
env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS javac Env.java; touch 지역.txt
e() { printf '%s\t%s\n' "$1" "$(docker run --rm --network none -v "$TMP:/w:ro" -w /w "${@:2}")"; }
( say "[같은 클래스, 다른 환경]"; { printf '환경\t기본 문자 집합\tstdout\t한글 이름 파일\t오늘 날짜\t"I"를 소문자로\n'
  e "LC_ALL=C.UTF-8, 서울" -e LC_ALL=C.UTF-8 -e TZ=Asia/Seoul eclipse-temurin:21-jre java Env
  e "LC_ALL=POSIX, UTC" -e LC_ALL=POSIX -e LANG= -e TZ=UTC eclipse-temurin:21-jre java Env
  e "터키어 로캘" -e LC_ALL=C.UTF-8 -e TZ=UTC eclipse-temurin:21-jre java -Duser.language=tr Env; } | table ) > 3.txt &
wait; cat 1.txt; say; cat 2.txt; say; cat 3.txt
