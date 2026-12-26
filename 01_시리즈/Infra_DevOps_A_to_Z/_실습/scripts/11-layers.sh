# 11장: 일부러 넣은 고장 다섯 가지를 어느 시험이 잡나. 단위, 통합, 계약, 배포 뒤 스모크, 부하
. "$(dirname "$0")/../common.sh"; cd "$TMP"; jar > /dev/null; mkdir base; cp -r "$LAB08/demo/pom.xml" "$LAB08/demo/src" base/; cp "$LAB"/tests/ch11/*.java base/src/test/java/lab/
J=src/main/java/lab/RideApp.java; U=src/test/java/lab/MapControllerTest.java; R=src/main/resources/application.properties
#region faults
fault() {    # 복사한 소스에 고장 하나를 넣어요
  case $1 in
    1-logic)    sed -i 's/if (!enabled)/if (enabled)/' $J;;                                   # 조건을 거꾸로
    2-wiring)   sed -i 's/^lab.map-enabled=/lab.map-enable=/' $R;;                            # 설정 이름 오타
    3-format)   sed -i 's/ AVAILABLE v7/ free v7/' $J $U; sed -i 's/"AVAILABLE"/"free"/' src/test/java/lab/MapServerTest.java;;   # 응답과 우리 시험을 함께 고침
    4-deploy)   echo 'MAP_ENABLED=false' > deploy.env;;                                       # 배포 설정만 틀림
    5-lock)     sed -i 's/ResponseEntity<String> map() {/synchronized &\n        try { Thread.sleep(100); } catch (InterruptedException e) { }/' $J;;  # 한 번에 하나만 처리
  esac
}
#endregion faults
mark() { [ "$1" = 0 ] && echo "통과" || echo "잡음"; }
one() {
  local f=$1 d=$TMP/$1 u i c s l p a=; cp -r base "$d"; cd "$d"; touch deploy.env; fault "$f"
  mvn -B -ntp package -Dmaven.test.failure.ignore=true > mvn.txt 2>&1
  t() { $PY - "target/surefire-reports/TEST-lab.$1.xml" <<'P'
import sys, xml.etree.ElementTree as E
try: r = E.parse(sys.argv[1]).getroot(); print(int(r.get('failures')) + int(r.get('errors')))
except FileNotFoundError: print(1)
P
  }
  u=$(t MapControllerTest); i=$(t MapServerTest); c=$(t MapContractTest)
  (unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; set -a; . ./deploy.env; exec java -Xmx128m -jar target/ride-api.jar --server.port=0) > app.txt 2>&1 & p=$!
  for _ in $(seq 100); do a=$(grep -oE 'started on port [0-9]+' app.txt | grep -oE '[0-9]+$') && break; kill -0 $p 2>/dev/null || break; sleep 0.2; done
  [ -n "$a" ] && [ "$(curl -s -o /dev/null -w '%{http_code}' localhost:$a/api/bikes/B17)" = 200 ]; s=$?
  #region load
  l=$($PY - "${a:-1}" <<'P'
import sys, time, urllib.request, concurrent.futures as f
def one(_):
    t = time.time()
    try: urllib.request.urlopen(f'http://localhost:{sys.argv[1]}/api/bikes/B17', timeout=5).read(); return time.time() - t
    except Exception: return 9
one(0)
with f.ThreadPoolExecutor(20) as x: print(int(sorted(x.map(one, range(20)))[18] * 1000))      # 20명이 한꺼번에, 95번째 백분위
P
  )
  #endregion load
  kill $p 2>/dev/null; [ "$l" -ge 9000 ] && l="실패" || { [ "$l" -gt 500 ] && l="잡음(${l}ms)" || l="통과"; }
  printf '%s\t%s\t%s\t%s\t%s\t%s\n' "$2" "$(mark $u)" "$(mark $i)" "$(mark $c)" "$(mark $s)" "$l" > "$TMP/$f.row"
}
unset NO_PROXY_X; one 0-none "고장 없음" & one 1-logic "조건을 거꾸로 썼다" & one 2-wiring "설정 이름의 오타" & wait
one 3-format "응답 모양을 바꾸고 우리 시험도 고쳤다" & one 4-deploy "배포 설정이 틀렸다" & one 5-lock "한 번에 하나만 처리한다" & wait
say "[고장마다 어느 시험이 잡나]"; { printf '넣은 고장\t단위\t통합\t계약\t스모크\t부하(20명)\n'; cat "$TMP"/*.row; } | table
