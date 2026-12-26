# 54장: 네임스페이스를 나눠도 길은 열려 있어요. NetworkPolicy로 하나씩 닫고, 필요한 길만 열어요
. "$(dirname "$0")/../common.sh"; use_cluster lab; kubectl delete -f "$LAB/k8s/guard.yaml" --ignore-not-found --wait > /dev/null; out=other-$$; new_ns $out; ns=net-$$; new_ns $ns; "$LAB/cluster" load busybox:1.37
serve() { k run $1 --image=busybox:1.37 --labels=app=$1 --port=$2 -- sh -c "while :; do echo hello | nc -l -p $2 -w 2; done" > /dev/null; k expose pod $1 --port=$2 > /dev/null; }
serve db 5432; for p in api web; do k run $p --image=busybox:1.37 --labels=app=$p -- sleep 3600 > /dev/null; done; k -n $out run stranger --image=busybox:1.37 -- sleep 3600 > /dev/null
k wait pod --all --for=condition=Ready --timeout=90s > /dev/null; k -n $out wait pod --all --for=condition=Ready --timeout=90s > /dev/null
try() { k -n "$1" exec "$2" -- timeout 3 nc -z -w 2 $3 $4 > /dev/null 2>&1 && echo "가요" || echo "막힘"; }; name() { k exec api -- timeout 4 nslookup db.$ns.svc.cluster.local > /dev/null 2>&1 && echo "알아요" || echo "몰라요"; }
api_ip=$(k get svc kubernetes -n default -o jsonpath='{.spec.clusterIP}')
row() { local ip; ip=$(k get svc db -o jsonpath='{.spec.clusterIP}'); printf '%s\t%s\t%s\t%s\t%s\t%s\n' "$1" "$(try $ns api $ip 5432)" "$(try $ns web $ip 5432)" "$(try $out stranger $ip 5432)" "$(name)" "$(try $ns api $api_ip 443)"; }
part() { sed -n "/^#region $1\$/,/^#endregion $1\$/p" "$LAB/k8s/net.yaml" | k apply -f - > /dev/null; sleep 3; }
for i in 1 2 3 4 5; do [ "$(try $ns api db 5432)" = 가요 ] && break; sleep 1; done
H='정책\tapi→db\tweb→db\t옆 이웃→db\tapi의 이름 묻기\tapi→쿠버네티스\n'
say "[정책만 적었을 때. 이 책의 컴퓨터에는 지킬 이가 없어요]"; { printf "$H"; row "없음"; part deny; row "모두 닫기"; } | table; k delete netpol --all > /dev/null
"$LAB/cluster" load cloudnativelabs/kube-router:v2.12.1; undo "kubectl delete -f $LAB/k8s/guard.yaml"; k apply -f "$LAB/k8s/guard.yaml" > /dev/null; k -n kube-system rollout status ds/guard --timeout=90s > /dev/null
head_ "정책을 지킬 프로그램(kube-router)을 얹은 뒤"; { printf "$H"; row "없음"; part deny; row "+ 모두 닫기"; part dns; row "+ 이름 묻기 열기"; part path; row "+ api와 db 사이 열기"; } | table
k delete netpol --all > /dev/null; sleep 4      # 규칙을 먼저 걷고 문지기를 내려요
