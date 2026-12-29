#!/bin/sh
# 19장: Kubernetes 없이 컨테이너 세 개로 준비 확인과 정상 종료를 봐요.
# 실행: sh deploy/docker_demo.sh   (_실습 폴더에서, Docker 필요)
# 이 스크립트가 만든 garam-demo-* 컨테이너와 네트워크만 지워요.
set -eu
NET=garam-demo-net
TOKEN=local-demo-only
clean() { docker rm -f garam-demo-core garam-demo-agent garam-demo-model >/dev/null 2>&1 || true
          docker network rm $NET >/dev/null 2>&1 || true; }
trap clean EXIT
clean
docker build -q -f deploy/Dockerfile -t garam-lab:1 . >/dev/null
docker network create $NET >/dev/null
run() { name=$1; shift
        docker run -d --name "garam-demo-$name" --network $NET --network-alias "$name" \
          --read-only --cap-drop ALL -e GARAM_INTERNAL_TOKEN=$TOKEN "$@" >/dev/null; }
run model garam-lab:1 python3 -m steps.mock_openai_server --host 0.0.0.0 --port 8000 \
    --slots 2 --prefill-ms 1500 --load-seconds 6 --drain-seconds 1
run agent garam-lab:1 python3 -m garam.http_api agent --host 0.0.0.0 --port 8081 \
    --model-url http://model:8000/v1 --drain-seconds 1
run core -p 127.0.0.1:18080:8080 garam-lab:1 python3 -m garam.http_api core \
    --host 0.0.0.0 --port 8080 --agent-url http://agent:8081 --drain-seconds 1
ask() { curl -s -m 30 -w '\n  HTTP %{http_code}, %{time_total}초\n' -H 'Authorization: Bearer demo-a' \
          -H 'Content-Type: application/json' \
          -d '{"question": "가람역 2번 출구에서 걸어서 500m 안에, 지금 두 대를 빌릴 수 있는 가장 가까운 공공자전거 대여소를 찾아줘. 60분권으로 75분을 탈 때 예상 초과요금도 알려줘."}' \
          http://127.0.0.1:18080/questions | python3 -c \
          'import json, sys; b, t = sys.stdin.read().split("\n", 1); a = json.loads(b); print(t.rstrip() + ",", a["outcome"]); print("  " + a["sentence"])'; }
until curl -s -o /dev/null http://127.0.0.1:18080/health; do sleep 0.2; done
echo "[1] 모델이 아직 올라오는 중"; ask
ready() { until docker exec garam-demo-model python3 -c \
            "import urllib.request as u; u.urlopen('http://127.0.0.1:8000/ready')" 2>/dev/null
          do sleep 0.5; done; }
ready
echo "[2] 모델이 준비된 뒤"; ask
# 답하는 중(1초 뒤)에 고른 컨테이너에만 종료 신호를 보내요
ask_and_stop() { ask > "$OUT" & asked=$!
                 sleep 1
                 docker kill -s TERM "$@" >/dev/null
                 wait $asked; cat "$OUT"; }
OUT=$(mktemp)
echo "[3] 모델이 답하는 중에 모델 서버에 종료 신호(여분 없음)"
ask_and_stop garam-demo-model
docker wait garam-demo-model >/dev/null; docker start garam-demo-model >/dev/null; ready
echo "[4] 모델이 답하는 중에 Core와 Agent에 종료 신호"
ask_and_stop garam-demo-core garam-demo-agent
rm -f "$OUT"; sleep 1.5
docker inspect -f '{{.Name}} 종료 코드 {{.State.ExitCode}}' garam-demo-core garam-demo-agent
