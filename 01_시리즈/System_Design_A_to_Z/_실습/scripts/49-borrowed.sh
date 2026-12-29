# 중간 풀 뒤에서 연결에 적어 둔 것이 누구에게 가는지 봐요. DB 연결을 하나로 줄였어요. 먼저 ./box up pg
BOUNCER_POOL=1 ./box up bouncer > /dev/null; RUN_BUILT=1 ./run ch49.Borrowed
