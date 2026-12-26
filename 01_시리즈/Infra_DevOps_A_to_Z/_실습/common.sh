# 실습 대본이 함께 쓰는 짧은 함수들이에요. 대본의 첫머리에서 `. "$(dirname "$0")/../common.sh"`로 불러와요.
LAB=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd); LAB08=$LAB/lab08; RUN=$LAB/.runtime
export LC_ALL=${LC_ALL:-C.UTF-8} PATH=$LAB/.tools:$PATH NO_PROXY=127.0.0.1,localhost no_proxy=127.0.0.1,localhost
export TZ=UTC DOCKER_CLI_HINTS=false PYTHONUNBUFFERED=1
PY=${PY:-python3}; TMP=$(mktemp -d "${TMPDIR:-/tmp}/if-XXXXXX"); mkdir -p "$RUN"
undo() { printf '%s\0' "$1" >> "$TMP/.undo"; }                         # 끝날 때 거꾸로 치울 일. 파이프 안에서 불러도 남게 파일에 적어요
_end() { local c=$? u l=(); [ -s "$TMP/.undo" ] && while IFS= read -r -d '' u; do l=("$u" "${l[@]}"); done < "$TMP/.undo"; for u in "${l[@]}"; do eval "$u" > /dev/null 2>&1; done; rm -rf "$TMP"; exit $c; }
trap _end EXIT
say()  { printf '%s\n' "$*"; }                                       # 한 줄 말하기
head_() { printf '\n[%s]\n' "$*"; }                                  # 토막의 제목
show() { printf '$ %s\n' "$*"; eval "$*" 2>&1 | sed 's/^/  /'; return "${PIPESTATUS[0]}"; }   # 명령과 결과를 함께
until_ok() { local n=$1; shift; for _ in $(seq "$n"); do eval "$*" > /dev/null 2>&1 && return 0; sleep 0.3; done; echo "기다렸지만 안 됐어요: $*"; return 1; }
free_port() { $PY -c 'import socket;s=socket.socket();s.bind(("127.0.0.1",0));print(s.getsockname()[1])'; }
app_java() { env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS java "$@"; }   # 빌드용 환경 변수가 실행에 섞이지 않게
jar() { [ -s "$LAB08/demo/target/ride-api.jar" ] || (cd "$LAB08/demo" && mvn -q -B -ntp clean verify) || exit 1; echo "$LAB08/demo/target/ride-api.jar"; }
# 쿠버네티스: use_cluster 이름 → 전용 설정 파일만 써요. 내 ~/.kube/config는 읽지도 고치지도 않아요
use_cluster() { export CLUSTER=$1; [ -s "$RUN/$1/config" ] || "$LAB/cluster" up "$1" || exit 1
  cp "$RUN/$1/config" "$TMP/kubeconfig"; export KUBECONFIG=$TMP/kubeconfig; }        # 대본마다 사본을 써서 네임스페이스가 섞이지 않게
k() { kubectl "$@"; }
new_ns() { until_ok 300 "! kubectl get ns --no-headers | grep -q Terminating"      # 앞 실험의 Pod가 다 사라진 뒤에 시작해요. 남아 있으면 자리와 CPU를 셀 때 틀려요
  k create namespace "$1" > /dev/null; undo "kubectl delete namespace $1 --wait=false"; k config set-context --current --namespace="$1" > /dev/null; }
# 문을 여는 데 쓰는 것: Envoy Gateway(없으면 얹어요)와 노드의 주소
use_gateway() { "$LAB/cluster" gateway "$CLUSTER" > /dev/null || exit 1; }
use_metrics() { "$LAB/cluster" metrics "$CLUSTER" > /dev/null || exit 1; until_ok 200 "kubectl top nodes"; }
node_ip() { docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "if-$CLUSTER-${1:-worker}"; }
door_port() { kubectl -n envoy-gateway-system get svc -l gateway.envoyproxy.io/owning-gateway-namespace="$1",gateway.envoyproxy.io/owning-gateway-name="$2" -o jsonpath="{.items[0].spec.ports[?(@.port==$3)].nodePort}" 2>/dev/null; }   # 게이트웨이의 포트가 노드의 몇 번인지
use_registry() { "$LAB/cluster" registry "$CLUSTER" > /dev/null || exit 1; REG=127.0.0.1:$(docker port if-registry 5000 | cut -d: -f2); until_ok 60 "curl -sf http://$REG/v2/"; }   # 내 컴퓨터에서는 $REG, 노드에서는 if-registry:5000
table() { $PY "$LAB/table.py"; }                                       # 탭으로 나눈 줄을 한글 너비까지 맞춰 줄 세워요
# 이 책의 이미지 셋. 없을 때만 만들어요
image() { case $1 in
  ride) docker image inspect lab/ride-api:build-001 > /dev/null 2>&1 || { jar > /dev/null; docker build -q -t lab/ride-api:build-001 "$LAB08/demo" > /dev/null; }; echo lab/ride-api:build-001;;
  labapp) docker image inspect lab/labapp:dev > /dev/null 2>&1 || { [ -s "$LAB/apps/labapp/target/labapp.jar" ] || (cd "$LAB/apps/labapp" && mvn -q -B -ntp clean package); docker build -q -t lab/labapp:dev "$LAB/apps/labapp" > /dev/null; }; echo lab/labapp:dev;;
  runner) docker image inspect lab/runner:dev > /dev/null 2>&1 || docker build -q -t lab/runner:dev "$LAB/images/runner" > /dev/null; echo lab/runner:dev;;
  moduta) docker image inspect lab/moduta:dev > /dev/null 2>&1 || "$LAB/capstone/cap" build > /dev/null; echo lab/moduta:dev;;
esac; }
# 가짜 AWS. API만 흉내 내요. 진짜 서버도 요금도 없어요. 값은 모두 실습용이에요
fake_aws() { docker run -d --name "$1" -e MOTO_IAM_LOAD_MANAGED_POLICIES=${MANAGED:-false} -p 127.0.0.1::5000 motoserver/moto:5.2.7 > /dev/null; undo "docker rm -fv $1"
  export AWS_ENDPOINT_URL=http://127.0.0.1:$(docker port "$1" 5000 | cut -d: -f2) AWS_ACCESS_KEY_ID=lab AWS_SECRET_ACCESS_KEY=lab AWS_REGION=ap-northeast-2; until_ok 60 "curl -sf $AWS_ENDPOINT_URL/moto-api/"; }
tf_env() { export CHECKPOINT_DISABLE=1 TF_IN_AUTOMATION=1 TF_DATA_DIR=${1:-$TMP/.terraform}; [ -s "$LAB/.tools/tfrc" ] && export TF_CLI_CONFIG_FILE=$LAB/.tools/tfrc; return 0; }
awsc() { docker run --rm --network host -e AWS_ENDPOINT_URL -e AWS_ACCESS_KEY_ID -e AWS_SECRET_ACCESS_KEY -e AWS_REGION amazon/aws-cli:2.31.0 "$@"; }   # 가짜 AWS에 치는 aws 명령
tfq() { local c=$1; shift; terraform "$c" -no-color "$@"; }
# 워크플로를 내 컴퓨터에서: act가 GitHub를 흉내 내요. 내 GitHub 토큰과 gh 설정은 넘기지 않아요
act_() { local d=$1; shift; image runner > /dev/null; mkdir -p "$TMP/cfg" ~/.m2/repository; [ -s ~/.m2/settings.xml ] && cp ~/.m2/settings.xml "$TMP/m2.xml" || echo '<settings/>' > "$TMP/m2.xml"
  (cd "$d" && env -u GITHUB_TOKEN -u GH_TOKEN GH_CONFIG_DIR="$TMP/cfg" XDG_CONFIG_HOME="$TMP/cfg" act "$@" --rm -P ubuntu-latest=lab/runner:dev --pull=false --json --action-offline-mode --action-cache-path "$RUN/actions" \
    --container-options "-v $HOME/.m2/repository:/root/.m2/repository -v $TMP/m2.xml:/usr/share/maven/conf/settings.xml:ro"); }
lgit() { git -c push.negotiate=false -c user.name=lab -c user.email=lab@example.invalid -c init.defaultBranch=main -c advice.detachedHead=false -c commit.gpgsign=false -c tag.gpgsign=false -c core.quotepath=off "$@"; }   # 내 이름과 메일을 안 쓰는 git
