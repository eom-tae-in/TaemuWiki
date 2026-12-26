# 43장: git은 2개, HPA는 3개를 원해요. 개수의 주인이 둘일 때 60초 동안 몇 번 바뀌나
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/argo-lab.sh"; use_cluster lab; ns=own-$$; new_ns $ns; use_argo; repo cfg-$$; A=ride-$$
sed -i 's/minReplicas: 2/minReplicas: 3/' "$CFG/deploy/overlays/scale/hpa.yaml"      # 바쁜 때를 흉내 내요. HPA는 적어도 3개를 원해요
cp -r "$CFG/deploy/overlays/scale" "$CFG/deploy/overlays/both"; sed -i '/^patches:/,$d' "$CFG/deploy/overlays/both/kustomization.yaml"; push "개수의 주인이 둘인 것과 하나인 것"
cat > "$TMP/seen.py" <<'EOF'
import subprocess, sys, threading      # 개수가 바뀔 때마다 한 줄씩 받아, 바뀐 차례만 남겨요
w = subprocess.Popen(["kubectl", "get", "deploy", "ride-api", "-w", "-o", 'jsonpath={.spec.replicas}{"\\n"}'], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)
threading.Timer(float(sys.argv[1]), w.terminate).start(); seen = []
for n in map(str.strip, w.stdout):
    if n and seen[-1:] != [n]: seen.append(n)
print(" → ".join(seen))
EOF
seen() { $PY "$TMP/seen.py" "$1"; }; times() { $PY -c 'import sys; print(sys.argv[1].count("→"))' "$1"; }
app $A deploy/overlays/both '{ automated: { prune: true, selfHeal: true } }'; until_ok 300 '[ -n "$(kubectl get hpa ride-api -o jsonpath={.status.desiredReplicas})" ]'; sleep 15
both=$(seen 60); state=$(st $A)
app $A deploy/overlays/scale '{ automated: { prune: true, selfHeal: true } }'; refresh $A; move=$(seen 25); one=$(seen 60)
{ printf '개수를 적은 곳\t60초 동안 바뀐 횟수\t마지막 개수\tArgo CD\n'
  printf 'git에 2, HPA에 3부터\t%s번\t%s개\t%s\n' "$(times "$both")" "${both##* }" "$state"
  printf 'HPA에만\t%s번\t%s개\t%s\n' "$(times "$one")" "${one##* }" "$(st $A)"; } | table
say; say "git에서 그 줄을 지운 순간의 개수: $move"
