# 공격자가 받은 번호를 mina의 브라우저에 심고, mina가 로그인한 뒤 그 번호로 불러 봐요.  sh fix.sh
S=http://shop:8080
X=$(curl -si $S/me | grep -o 'JSESSIONID=[0-9A-F]*');              echo "심은 번호    $X"
N=$(curl -si -H "Cookie: $X" -d username=mina -d password=mina-pw $S/login | grep -o 'JSESSIONID=[0-9A-F]*')
echo "로그인 뒤    ${N:-$X}"
curl -s -w '  %{http_code}\n' -H "Cookie: $X" $S/me                 # 공격자가 옛 번호로 불러요
