# 08장: 커밋 하나에서 나온 JAR. 다시 빌드하면 같은가, 태그는 움직이는가 (A01, A05)
. "$(dirname "$0")/../common.sh"; export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-}"; cd "$TMP"
git() { command git -c user.name=lab -c user.email=lab@example.invalid -c init.defaultBranch=main -c advice.detachedHead=false -c commit.gpgsign=false -c tag.gpgsign=false -c core.quotepath=off "$@"; }
sum() { sha256sum "$1/target/ride-api.jar" | cut -c1-12; }
build() { (cd "$1" && mvn -q -B -ntp clean package -DskipTests "${@:2}") 2>&1 | grep -v 'Picked up'; }
mkdir repo; cp -r "$LAB08/demo/pom.xml" "$LAB08/demo/src" repo/; echo target/ > repo/.gitignore; cd repo; git init -q; git add .; GIT_COMMITTER_DATE='2026-12-24T09:00:00+09:00' git commit -q -m "지도 API" --date '2026-12-24T09:00:00+09:00'
say "[도구]"; java -version 2>&1 | grep -i 'openjdk version'; javac -version 2>&1 | grep -v Picked; mvn -version 2>/dev/null | grep -oE '^Apache Maven [0-9.]+'
C=$(git rev-parse --short HEAD); git tag -a v1.0.0 -m "첫 배포"; cd ..
for d in a b c d; do git clone -q repo $d; done
say; say "[커밋 $C 하나를 네 곳에서 빌드]"
T=$(git -C repo show -s --format=%cI HEAD)
(cd a && mvn -B -ntp clean verify 2>&1 | grep -E 'Tests run: [0-9]+, F.*[0-9]$' | tail -1 | sed 's/\[.*\] /  a의 테스트: /') & 
(sleep 3; build b) & build c -Dproject.build.outputTimestamp="$T" & (sleep 3; build d -Dproject.build.outputTimestamp="$T") & wait
printf '%s\t%s\t%s\n' 폴더 "빌드 방법" "JAR의 SHA-256 앞 12자" a "그냥" "$(sum a)" b "그냥, 3초 뒤" "$(sum b)" c "시각을 커밋 시각으로 고정" "$(sum c)" d "시각을 고정, 3초 뒤" "$(sum d)" | table
#region diff
say; say "[a와 b는 무엇이 다른가]"
$PY - a/target/ride-api.jar b/target/ride-api.jar <<'P'
import sys, zipfile
x, y = (zipfile.ZipFile(f) for f in sys.argv[1:])
same = [n for n in x.namelist() if x.read(n) == y.read(n)]
late = [n for n in same if x.getinfo(n).date_time != y.getinfo(n).date_time]
print(f'  들어 있는 파일 {len(x.namelist())}개 가운데 내용이 같은 것 {len(same)}개')
print(f'  내용은 같은데 적힌 시각만 다른 것 {len(late)}개. 예: {late[-1]}')
P
#endregion diff
say; say "[커밋하지 않은 수정이 섞이면]"; cp -r repo e; sed -i 's/AVAILABLE v7/AVAILABLE v8/' e/src/main/java/lab/RideApp.java; build e -Dproject.build.outputTimestamp="$T"
say "  git이 말하는 커밋: $(git -C e rev-parse --short HEAD), JAR: $(sum e). c와 커밋은 같고 JAR는 달라요"; say "  git describe --dirty: $(git -C e describe --dirty)"
say; say "[이름표는 움직일 수 있어요]"; say "  v1.0.0이 가리키는 커밋: $(git -C repo rev-parse --short 'v1.0.0^{commit}')"
(cd repo; echo "# 고침" >> pom.xml.txt; git add .; GIT_COMMITTER_DATE='2026-12-24T10:00:00+09:00' git commit -q -m "고침" --date '2026-12-24T10:00:00+09:00'; git tag -f -a v1.0.0 -m "다시" > /dev/null 2>&1); say "  누군가 v1.0.0을 다시 붙인 뒤: $(git -C repo rev-parse --short 'v1.0.0^{commit}')"
say "  먼저 받아 간 폴더 a의 v1.0.0: $(git -C a rev-parse --short 'v1.0.0^{commit}')"
say; say "[JAR 안]"; unzip -l a/target/ride-api.jar | awk '{print $4}' | grep -E '^(META-INF/MANIFEST.MF|BOOT-INF/classes/(lab/RideApp.class|application.properties)|org/springframework/boot/loader/launch/JarLauncher.class)$' | sed 's/^/  /'; say "  BOOT-INF/lib/ 아래의 라이브러리 $(unzip -l a/target/ride-api.jar | grep -c 'BOOT-INF/lib/.*jar$')개"
ls -l a/target/*.jar a/target/*.original | awk '{n=split($9,p,"/"); printf "  %s %.0fKB\n", p[n], $5/1024}'
