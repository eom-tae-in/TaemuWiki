# 13장: Dockerfile의 순서가 다시 빌드하는 시간을 정해요. 단계를 나누면 크기도 줄어요
. "$(dirname "$0")/../common.sh"; cd "$TMP"; jar > /dev/null; P=$(free_port); G=$(docker network inspect bridge -f '{{(index .IPAM.Config 0).Gateway}}')
# 라이브러리는 이 컴퓨터에 받아 둔 것을 내주는 작은 저장소에서 받아요. 인터넷의 빠르기에 결과가 흔들리지 않게
$PY "$LAB/mirror.py" $P > /dev/null 2>&1 & undo "kill $!"
mkdir src; cp -r "$LAB08/demo/pom.xml" "$LAB08/demo/src" src/; echo "<settings><mirrors><mirror><id>lab</id><mirrorOf>*</mirrorOf><url>http://$G:$P/</url></mirror></mirrors></settings>" > settings.xml
b() { docker build ${2:-} --progress=plain --build-context lab="$TMP" -t lab/if-13:$1 -f $1.df src > $1.log 2>&1 || { tail -20 $1.log >&2; return 1; }; }
for f in one two; do sed -E 's#^RUN mvn#RUN --mount=type=bind,from=lab,source=settings.xml,target=/root/.m2/settings.xml mvn#' "$LAB/images/ch13/$f.Dockerfile" > $f.df; done
undo "docker rmi lab/if-13:one lab/if-13:two"
#region again
sec() { local t=$(date +%s%N); "$@" || { echo 실패; return 1; }; echo $(( ($(date +%s%N) - t) / 1000000000 )); }
echo "// $RANDOM$RANDOM" >> src/pom.note; b two > /dev/null; # 저장소를 한 번 데워 둬요
first1=$(sec b one --no-cache); first2=$(sec b two --no-cache)                            # 처음
echo "// 한 줄" >> src/src/main/java/lab/RideApp.java                                   # 소스 한 줄만 고쳐요
again1=$(sec b one); a1=$(grep -c CACHED one.log); again2=$(sec b two); a2=$(grep -c CACHED two.log)
#endregion again
size() { docker save lab/if-13:$1 | wc -c | awk '{printf "%.0fMB", $1/1e6}'; }
{ printf 'Dockerfile\t처음\t소스 한 줄을 고친 뒤\t다시 쓴 층\t옮기는 크기\n'; printf '%s\t%s\t%s\t%s\t%s\n' "한 단계, 모두 복사" "${first1}초" "${again1}초" "$a1" "$(size one)" "두 단계, pom.xml 먼저" "${first2}초" "${again2}초" "$a2" "$(size two)"; } | table
say; say "[고친 뒤 두 단계 빌드의 기록]"; $PY - two.log <<'P'
import re, sys
t = open(sys.argv[1]).read(); steps = {}
for n, name in re.findall(r'^#(\d+) \[((?:build|stage-1) \d/\d\] .*)$', t, re.M): steps.setdefault(n, name)
for n, name in sorted(steps.items(), key=lambda x: x[1]):
    if '] FROM' in name: continue
    name = re.sub(r'--mount=\S+ |--chown=\S+ ', '', name.replace('stage-1', '실행').replace('build', '빌드'))
    print('  다시 씀  ' if f'#{n} CACHED' in t else '  새로 함  ', '[' + name[:72])
P
