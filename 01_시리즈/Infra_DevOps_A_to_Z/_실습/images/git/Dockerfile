# 실습용 git 서버(if-git). 주소는 http://if-git/이름.git 이고, 누구나 받고 올려요. 실습에서만 이렇게 열어 둬요
FROM ubuntu:24.04
RUN apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y -qq --no-install-recommends git python3 > /dev/null && rm -rf /var/lib/apt/lists/* && git config --system safe.directory '*'
COPY serve.py /serve.py
CMD ["python3", "-u", "/serve.py"]
