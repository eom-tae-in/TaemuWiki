# mysqlbinlog만 쓰려고 만드는 작은 이미지예요.
# MySQL 공식 이미지(mysql:8.4)에는 mysqlbinlog가 들어 있지 않아요.
FROM ubuntu:26.04
RUN apt-get update && apt-get install -y --no-install-recommends mysql-server-core
