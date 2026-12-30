# . ../12-04/codes.sh   (12-01/lib.sh와 12-03/bikes.sh 다음에)
DC="$DC -f ../12-04/codes.yaml"
# code 경로 [curl 옵션...]: 상태 코드와 그것을 만든 서버를 짐작할 본문을 보여 줘요
code() { p="$1"; shift; pc curl -s "$@" -w ' [%{http_code} %{content_type}]\n' "$U$p"; }
