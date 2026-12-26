# 10장: 같은 JAR, 여러 곳에 적은 설정 가운데 누가 이기나 (A03, A04)
. "$(dirname "$0")/../common.sh"; J=$(jar); cd "$TMP"; export NO_PROXY='*' no_proxy='*'
#region ask
ask() {    # ask 이름 "환경 변수" "-D 설정" "명령줄 인자" → 앱을 켜서 진짜 답을 물어요
  local log="$TMP/$1.log" p a; mkdir -p "$TMP/$1"; cd "$TMP/$1"
  ( unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; exec env $2 java -Xmx128m $3 -jar "${JAR:-$J}" --server.port=0 $4 ) > "$log" 2>&1 & p=$!
  for _ in $(seq 200); do a=$(grep -oE 'started on port [0-9]+' "$log" | grep -oE '[0-9]+$') && break; kill -0 $p 2> /dev/null || break; sleep 0.15; done
  if [ -n "$a" ]; then curl -s "localhost:$a/api/bikes/B17"; kill $p; else grep -m1 -E 'Invalid boolean value|Could not resolve placeholder|Failed to bind' "$log" | sed -E "s/.*(Invalid boolean value[^:]*|Could not resolve placeholder '[^']*').*/켜지지 않음: \1/"; fi
}
#endregion ask
mkdir -p files/config; echo 'lab.release=config-dir' > files/config/application.properties; echo 'lab.release=beside-jar' > files/application.properties
mkdir -p prof; echo 'lab.release=common' > prof/application.properties; echo 'lab.release=prod' > prof/application-prod.properties
row() { printf '%s\t%s\n' "$1" "$(ask "$2" "$3" "$4" "$5")" > "$TMP/row-$2"; }
row "아무것도 안 적음(JAR 안의 기본값)" n1 "" "" "" & row "실행 폴더의 config/ 파일" files "" "" "" & 
row "  + 환경 변수 LAB_RELEASE" n3 "LAB_RELEASE=환경변수" "" "" & row "  + -Dlab.release" n4 "LAB_RELEASE=환경변수" "-Dlab.release=자바속성" "" & wait
row "  + 명령줄 --lab.release" n5 "LAB_RELEASE=환경변수" "-Dlab.release=자바속성" "--lab.release=명령줄" & row "프로필 prod (JAR 밖의 파일)" prof "" "" "--spring.profiles.active=prod" &
row "MAP_ENABLED를 안 줌" m1 "" "" "" & row "MAP_ENABLED=false" m2 "MAP_ENABLED=false" "" "" & wait
row "MAP_ENABLE=false (이름을 틀림)" m3 "MAP_ENABLE=false" "" "" & row "MAP_ENABLED=flase (값을 틀림)" m4 "MAP_ENABLED=flase" "" "" &
row "LAB_MAPENABLED=false" m5 "LAB_MAPENABLED=false" "" "" & row "LAB_MAP_ENABLED=false" m6 "LAB_MAP_ENABLED=false" "" "" & wait
cp "$J" in.jar; mkdir -p BOOT-INF/classes in2; echo 'lab.release=prod-in-jar' > BOOT-INF/classes/application-prod.properties; echo 'lab.release=beside-jar' > in2/application.properties; jar_cmd=$(dirname "$(readlink -f "$(type -P javac)")")/jar
env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS "$jar_cmd" uf0 in.jar BOOT-INF/classes/application-prod.properties
JAR=$TMP/in.jar row "프로필 prod (JAR 안의 파일)" in1 "" "" "--spring.profiles.active=prod" & JAR=$TMP/in.jar row "  + JAR 밖의 공통 파일" in2 "" "" "--spring.profiles.active=prod" &
echo 'lab.map-enabled=${MAP_ENABLED}' > need.properties; row "기본값을 없애고, 안 줌" m7 "" "" "--spring.config.additional-location=file:$TMP/need.properties" & wait
show_() { for i in "$@"; do cat "$TMP/row-$i"; done | table; }
say "[lab.release는 누가 정하나]"; show_ n1 files n3 n4 n5; say; show_ in1 in2 prof
say; say "[지도 기능을 끄려고 했어요]"; show_ m1 m2 m3 m4 m5 m6 m7
say; say "[JAR는 내내 같은 파일이에요] $(sha256sum "$J" | cut -c1-12)"
