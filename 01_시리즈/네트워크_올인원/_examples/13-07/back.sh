# pc 안에서 쓰는 짧은 이름들.  . /w7/back.sh   (13-07)
cd /tmp
PORT=443                                                   # 445로 바꾸면 길 가운데가 첫 묶음을 녹화했다가 다시 보내요
S="openssl s_client -connect 172.28.69.30:\$PORT -servername api.example.com -CAfile /certs/root.crt"
ask() { printf '%s HTTP/1.1\r\nHost: api.example.com\r\nX-Who: %s\r\nConnection: close\r\n\r\n' "$1" "$2"; }
# 걸린 시간과 함께 볼 줄만 남겨요
only() { local s=${EPOCHREALTIME/./} l; while IFS= read -r l; do l=${l%$'\r'}; case $l in
    New,*|Reused,*|"Early data was accepted"|"Early data was rejected"|HTTP/*|price*|포인트*) echo "$(( (${EPOCHREALTIME/./} - s) / 1000 ))ms ${l%%, Cipher*}";; esac; done; }
first() { (ask "GET $1" first; sleep .4) | eval "$S -sess_out ticket" 2>/dev/null | only; }                    # 처음: 티켓을 받아 파일에
again() { (ask "GET $1" again; sleep .4) | eval "$S -sess_in ticket" 2>/dev/null | only; }                     # 다시: 티켓을 내밀고
early() { ask "$1" early > e.txt; sleep .4 | eval "$S -sess_in ticket -early_data e.txt" 2>/dev/null | only; }  # 다시: 요청까지 함께
