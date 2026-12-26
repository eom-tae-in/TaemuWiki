# 15장: 돌고 있는데 DB가 잠깐 사라지면. 통합 프로젝트의 앱에 0.2초마다 물어요
. "$(dirname "$0")/../common.sh"; image moduta > /dev/null; export EDGE_PORT=$(free_port) COMPOSE_PROJECT_NAME=if-15o-$$; C=$LAB/capstone/cap
sed "s#^R=.*#R=$TMP/cap; mkdir -p \"\$R/secret\" \"\$R/release\"; export SECRET_DIR=\$R/secret RELEASE_DIR=\$R/release NO_PROXY='*' no_proxy='*'#" "$C" > "$LAB/capstone/.cap-$$"; chmod +x "$LAB/capstone/.cap-$$"; C=$LAB/capstone/.cap-$$; undo "rm -f $C"; undo "$C down"
$C up > /dev/null || exit 1
#region watch
$PY - $EDGE_PORT "$C" <<'P'
import subprocess, sys, time, urllib.request, urllib.error
u = f'http://127.0.0.1:{sys.argv[1]}/api/bikes/B17'; op = urllib.request.build_opener(urllib.request.ProxyHandler({}))
def ask():
    t = time.time()
    try: c = op.open(u, timeout=6).status
    except urllib.error.HTTPError as e: c = e.code
    except Exception: c = 0
    return c, time.time() - t
t0 = time.time(); seen = []; stop = mid = None
ready = [sys.argv[2], 'dc', 'exec', '-T', 'edge', 'curl', '-s', '-o', '/dev/null', '-w', '%{http_code}', 'http://api-r1:9090/actuator/health/readiness']
while time.time() - t0 < 24:
    s = time.time() - t0
    if s > 2 and stop is None: stop = subprocess.Popen([sys.argv[2], 'dc', 'stop', '-t', '1', 'db'], stderr=subprocess.DEVNULL)
    if s > 10 and stop: stop.wait(); subprocess.run([sys.argv[2], 'dc', 'start', 'db'], stderr=subprocess.DEVNULL); stop = False
    if s > 6 and not mid: mid = subprocess.Popen(ready, stdout=subprocess.PIPE, text=True)      # DB가 없는 동안의 준비 검사
    c, d = ask(); seen.append((s, c, d)); time.sleep(0.2)
bad = [x for x in seen if x[1] != 200]
print(f'  0초부터 물었어요. 2초에 DB를 멈추고 10초에 다시 켰어요')
print(f'  실패: {bad[0][0]:.0f}초부터 {bad[-1][0]:.0f}초까지, 코드 {sorted({b[1] for b in bad})}, 하나에 가장 오래 {max(b[2] for b in bad):.1f}초')
print(f'  DB가 없는 동안 준비 검사: {mid.communicate()[0]}')
print(f'  마지막 실패 뒤 성공: {sum(1 for x in seen if x[0] > bad[-1][0])}번. 앱은 다시 켜지 않았어요')
P
#endregion watch
say "  api의 다시 시작 횟수: $(docker inspect -f '{{.RestartCount}}' $COMPOSE_PROJECT_NAME-api-r1-1)"
