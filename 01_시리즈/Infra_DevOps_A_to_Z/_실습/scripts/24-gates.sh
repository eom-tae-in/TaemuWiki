# 24장: API 서버의 문 네 개. 누구인가, 해도 되나, 규칙에 맞나, 모양이 맞나
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=gate-$$; new_ns $ns
k create serviceaccount reader > /dev/null; k create role look --verb=get,list --resource=pods > /dev/null; k create rolebinding look --role=look --serviceaccount=$ns:reader > /dev/null
k label ns $ns pod-security.kubernetes.io/enforce=restricted > /dev/null; k create quota small --hard=pods=1 > /dev/null
api=$(k config view --minify -o jsonpath='{.clusters[0].cluster.server}'); k config view --raw --minify -o jsonpath='{.clusters[0].cluster.certificate-authority-data}' | base64 -d > "$TMP/ca.crt"
token=$(k create token reader --duration=10m)
for f in certificate key; do k config view --raw --minify -o jsonpath="{.users[0].user.client-$f-data}" | base64 -d > "$TMP/$f"; done   # 관리자의 인증서
#region call
call() { curl -s --noproxy '*' --cacert "$TMP/ca.crt" -o "$TMP/out" -w '%{http_code}' "$@"; }
why()  { $PY -c 'import json,sys; print(json.load(open(sys.argv[1])).get("message","")[:int(sys.argv[2])])' "$TMP/out" ${1:-70}; }
P=$api/api/v1/namespaces/$ns/pods
#endregion call
row() { printf '%s\t%s\t%s\n' "$1" "$2" "$(sed "s/$ns/lab/g; s/\"//g" <<< "$3")"; }
pod() { echo "{\"apiVersion\":\"v1\",\"kind\":\"Pod\",\"metadata\":{\"name\":\"$1\"},\"spec\":{\"containers\":[{\"name\":\"a\",\"image\":\"busybox:1.37\"$2}]}}"; }
safe=',"securityContext":{"runAsNonRoot":true,"runAsUser":1000,"allowPrivilegeEscalation":false,"capabilities":{"drop":["ALL"]},"seccompProfile":{"type":"RuntimeDefault"}}'
admin() { call --cert "$TMP/certificate" --key "$TMP/key" -H 'Content-Type: application/json' -d "$1" "$P?fieldValidation=Strict"; }
rest() { why 300 | sed -E 's/^pods "[^"]+" is forbidden: //' | grep -oE "$1" | head -1; }
{ printf '보낸 것\t답\t까닭\n'
  row "틀린 토큰으로 조회" "$(call -H 'Authorization: Bearer nope' $P)" "$(why)"
  row "이름표 없이 조회" "$(call $P)" "$(why 60 | grep -oE 'User "[^"]+"')"
  row "읽기 권한만 있는 계정으로 조회" "$(call -H "Authorization: Bearer $token" $P)" "(목록을 줬어요)"
  row "같은 계정으로 만들기" "$(call -H "Authorization: Bearer $token" -H 'Content-Type: application/json' -d "$(pod a "$safe")" $P)" "$(rest 'cannot create resource "[a-z]+"')"
  k create -f - <<< "$(pod a "$safe")" > /dev/null
  row "관리자가 root로 도는 Pod" "$(admin "$(pod b)")" "$(rest 'violates PodSecurity "[^"]+"')"
  row "관리자가 규칙에 맞는 둘째 Pod" "$(admin "$(pod c "$safe")")" "$(rest 'exceeded quota.*')"
  row "containers를 containerz로 잘못 적음" "$(admin "$(pod d "$safe" | sed 's/containers/containerz/')")" "$(rest 'unknown field "[^"]+"')"; } | table
