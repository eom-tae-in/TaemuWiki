# 1초마다 소식 하나를 내보내고, 손님에게 닿은 때를 적어요. 상자 안에서 bash arrive.sh 주소
S=$(date +%s%N); at() { echo $((($(date +%s%N) - S) / 100000000)) | sed 's/\(.\)$/.\1초/; s/^\./0./'; }
(timeout 7 curl -sN --compressed "$1" | while IFS= read -r line; do case "$line" in data*) echo "$(at) 닿음 ${line#data:}";; esac; done) &
for i in 1 2 3 4 5; do sleep 1; curl -s -o /dev/null -X POST "localhost:8080/news?text=n$i"; echo "$(at) 보냄 n$i"; done; wait
