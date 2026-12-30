# 23-11의 짧은 이름들. 23-01/lib.sh와 23-09/more.sh를 먼저 읽어요
# busy_db [--설정 값]   DB가 CPU 두 개만 쓰게 켜고 연습용 표 둘을 만들어요. ride는 20만 줄, seat는 한 줄
busy_db() { box db mariadb:11.8 --cpus 2 -e MARIADB_ROOT_PASSWORD=pw -e MARIADB_DATABASE=shop -e MARIADB_USER=app -e MARIADB_PASSWORD=pw -- --bind-address=10.0.20.40 --skip-name-resolve "$@"
  until sql -e 'SELECT 1' >/dev/null 2>&1; do sleep 0.5; done
  sql -e "CREATE TABLE ride(id INT PRIMARY KEY, x INT); INSERT INTO ride SELECT seq, seq % 7 FROM seq_1_to_200000; CREATE TABLE seat(id INT PRIMARY KEY, x INT); INSERT INTO seat VALUES (1, 0); ANALYZE TABLE ride" >/dev/null; }
