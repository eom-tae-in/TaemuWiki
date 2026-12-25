#!/usr/bin/env bash
# Gradle의 api와 implementation, 그리고 한 줄을 고쳤을 때 다시 컴파일되는 모듈을 봐요. 임시 복사본에서만 고쳐요.
cd "$(dirname "$0")/.." || exit 2
export LC_ALL=C.UTF-8; w=$(mktemp -d); trap 'rm -rf "$w"' EXIT; j=src/main/java/ride
g() { (cd "$1/multi-gradle" && gradle ${GRADLE_INIT:+-I "$GRADLE_INIT"} --offline --console=plain compileJava 2>&1); }
[ -n "${GRADLE_INIT:-}" ] || g() { (cd "$1/multi-gradle" && gradle --console=plain compileJava 2>&1); }
copy() { mkdir "$w/$1"; cp -r multi-maven multi-gradle "$w/$1"; echo "$w/$1"; }
again() { grep -E '^> Task :[a-z]+:compileJava$' | sed 's/.*Task :\(.*\):compileJava/\1/' | paste -sd' ' | sed 's/^$/없음/'; }
a=$(copy a); g "$a" > /dev/null
echo "[한 줄을 고치고 다시 빌드하면 컴파일되는 모듈]"
sed -i 's/"v2", 300/"v2", 350/' "$a/multi-maven/rewards/$j/rewards/domain/ReturnPolicy.java"; echo "  보상의 산식 300 → 350: $(g "$a" | again)"
sed -i 's/"conflicting return time"/"other return time"/' "$a/multi-maven/rental/$j/rental/domain/Rental.java"; echo "  대여의 속 메서드 안쪽: $(g "$a" | again)"
sed -i '$ s/^}$/    public long atMs() { return returnedAt.toEpochMilli(); }\n}/' "$a/multi-maven/rental/$j/rental/RentalReturned.java"; echo "  대여의 공개 이벤트에 메서드 추가: $(g "$a" | again)"
echo; echo "[전달이 대여를 의존에서 뺌. 코드에서는 계속 씀]"
for kind in api implementation; do
  b=$(copy "b-$kind"); sed -i "/':rental'/d" "$b/multi-gradle/delivery/build.gradle"; sed -i "s/api project(':rental')/$kind project(':rental')/" "$b/multi-gradle/rewards/build.gradle"
  out=$(g "$b"); if grep -q 'BUILD SUCCESSFUL' <<< "$out"; then echo "  보상의 build.gradle에 $kind: 컴파일됨"; else echo "  보상의 build.gradle에 $kind: 컴파일 안 됨"; grep -m1 -oE 'package ride.rental does not exist' <<< "$out" | sed 's/^/    /'; fi
done
c=$(copy c); sed -i "s/^dependencies {/dependencies {\n    implementation project(':rewards')/" "$c/multi-gradle/rental/build.gradle"
echo; echo "[대여가 보상에도 의존하게 함]"; g "$c" | grep -m1 -A3 'Circular dependency' | sed 's/^/  /; s/ (\*)//'
