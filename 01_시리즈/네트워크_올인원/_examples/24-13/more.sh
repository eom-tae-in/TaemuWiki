# 24-13 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-13/more.sh
. "$T/../24-08/more.sh"                                 # tap, untap, look
# trouble 노트북만    작은 인터넷을 새로 켜고 그 신고의 고장을 내요. 원인은 trouble.sh에 있으니 다 푼 뒤에 열어 보세요
trouble() { up; town bash /ex/24-13/trouble.sh "$1"; }
# trouble 아무거나    무엇인지 모르는 채로 풀어요(본문에 없는 고장도 둘 있어요).  answer    답을 보여 줘요
answer() { town cat /run/town/answer; }
# ask laptop [주소]    그 컴퓨터에서 한 번 물어보고, 단계마다 언제 끝났는지 한 줄로 보여 줘요. -는 거기까지 못 간 것이에요
ask() { local w='%{time_namelookup} %{time_connect} %{time_appconnect} %{time_starttransfer} %{time_total} %{http_code} %{errormsg}\n'
  on "$1" curl -s -m 6 -o /dev/null -w "$w" "${2:-https://api.example.com/bikes/123}" | awk '
    function t(v) { return v == 0 ? "-" : v < 0.01 ? sprintf("%.1fms", v * 1000) : sprintf("%.0fms", v * 1000) }
    { m = ""; for (i = 7; i <= NF; i++) m = m " " $i
      print "이름 " t($1) "  연결 " t($2) "  TLS " t($3) "  첫 글자 " t($4) "  끝 " t($5) "  |  " ($6 == "000" ? "답 없음" : $6) m }'; }
