# Argo CD 실험에 쓰는 짧은 함수들: use_argo, repo 이름, push "말", app 이름 경로 '정책', st 이름, ask 경로
use_argo() { "$LAB/cluster" argocd "$CLUSTER" > /dev/null || exit 1; image ride > /dev/null; "$LAB/cluster" load python:3.12-alpine; git_at; k run client --image=python:3.12-alpine -- sleep 7200 > /dev/null; k wait pod/client --for=condition=Ready > /dev/null; }
git_at() { GIT=http://127.0.0.1:$(docker port if-git 80 | cut -d: -f2); until_ok 60 "curl -s -o /dev/null --noproxy '*' $GIT/"; }
repo() { CFG=$TMP/$1; NAME=$1; curl -sf --noproxy '*' -X POST "$GIT/new/$1" > /dev/null; undo "docker exec if-git rm -rf /srv/$1.git"; mkdir "$CFG"; cp -r "$LAB08/deploy" "$CFG/"      # 배포 설정만 담은 저장소. 이름공간만 이 실험의 것으로 바꿔요
  sed -i "s/infra08-lab/$ns/" "$CFG"/deploy/overlays/*/kustomization.yaml; lgit -C "$CFG" init -q; lgit -C "$CFG" remote add origin "$GIT/$1.git"; push "r1 배포"; }
push() { lgit -C "$CFG" add -A; lgit -C "$CFG" commit -qm "$1"; lgit -C "$CFG" push -q origin HEAD:main 2>&1 | grep -v '^$'; REV=$(lgit -C "$CFG" rev-parse HEAD); }
back() { lgit -C "$CFG" revert --no-edit HEAD > /dev/null; lgit -C "$CFG" push -q origin HEAD:main; REV=$(lgit -C "$CFG" rev-parse HEAD); }
setting() { sed -i "s/RELEASE_ID=.*/RELEASE_ID=$1/; s/MAP_ENABLED=.*/MAP_ENABLED=$2/" "$CFG/deploy/overlays/lab/kustomization.yaml"; }
app() { undo "kubectl -n argocd delete application $1 --wait=false"; k apply -f - > /dev/null <<EOF
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata: { name: $1, namespace: argocd }
spec:
  project: ${4:-default}
  source: { repoURL: "http://if-git/${NAME}.git", targetRevision: main, path: $2 }
  destination: { server: https://kubernetes.default.svc, namespace: $ns }
  syncPolicy: ${3:-{\}}
EOF
}
get() { k -n argocd get application "$1" -o jsonpath="$2" 2> /dev/null; }
st() { get "$1" '{.status.sync.status}{" / "}{.status.health.status}'; }                                    # 두 신호: 같은가 / 건강한가
refresh() { k -n argocd annotate application "$1" argocd.argoproj.io/refresh=normal --overwrite > /dev/null; }   # 지금 다시 보라고 시켜요
at_rev() { until_ok "${3:-300}" "[ \"\$(kubectl -n argocd get application $1 -o jsonpath='{.status.sync.revision}')\" = $2 ]"; }
settled() { until_ok "${2:-300}" "[ \"\$(kubectl -n argocd get application $1 -o jsonpath='{.status.sync.status}{.status.health.status}')\" = SyncedHealthy ]"; }
ask() { k exec client -- python -c "
import sys, urllib.error, urllib.request
try: r = urllib.request.urlopen('http://ride-api$1', timeout=3); print(r.status, r.read().decode().strip()[:60])
except urllib.error.HTTPError as e: print(e.code, e.read().decode().strip()[:60])
except Exception as e: print('답이 없음')"; }
MAP=/api/bikes/B17
