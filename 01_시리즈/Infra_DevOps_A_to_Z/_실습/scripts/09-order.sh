# 09장: Maven의 생명주기와 Gradle의 작업 그래프. 같은 "빌드"가 도는 순서
. "$(dirname "$0")/../common.sh"; cd "$TMP"; cp -r "$LAB08/demo/pom.xml" "$LAB08/demo/src" .
goals() { mvn -B -ntp "$@" 2>&1 | grep -oE -- '--- [a-z-]+:[0-9.]+:[a-z-]+' | awk -F'[ :]' '{printf "%s%s:%s", n++?" → ":"", $2, $4} END{print ""}'; }
chain() { awk -F' → ' '{ l = "    " $1; for (i = 2; i <= NF; i++) if (length(l $i) > 72) { print l " →"; l = "      " $i } else l = l " → " $i; print l }'; }   # 긴 줄은 나눠요
say "[Maven: 이름을 대면 그 앞의 단계가 모두 돌아요]"; for p in compile test package; do mkdir $p; cp -r pom.xml src $p/; (cd $p; goals $p > ../$p.txt) & done; wait
for p in compile test package; do say "  mvn $p"; chain < $p.txt; done
say; say "[Gradle: 작업이 기대는 작업부터 돌아요]"; mkdir g; cd g; mkdir -p src/main/java src/test/java; echo 'rootProject.name = "fee"' > settings.gradle.kts; echo 'plugins { java }' > build.gradle.kts; echo 'class Fee {}' > src/main/java/Fee.java
g() { gradle --no-daemon --console=plain "$@" 2>/dev/null; }
say "  gradle build --dry-run"; g build --dry-run | grep -oE '^:[a-zA-Z]+' | tr -d : | paste -sd' ' | sed 's/ / → /g' | chain
g build > /dev/null; say "  gradle build (두 번째)"; g build | grep -E 'compileJava|:jar|actionable' | sed 's/^/    /'
