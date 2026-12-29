# 가상 사례를 실행하는 이미지예요. 표준 라이브러리만 쓰니 pip 설치가 없어요.
# 빌드: docker build -f deploy/Dockerfile -t garam-lab:1 .   (_실습 폴더에서)
FROM python:3.14-slim
WORKDIR /app
COPY garam/ garam/
COPY steps/ steps/
COPY data/ data/
RUN useradd --uid 10001 --no-create-home app
USER 10001
ENV PYTHONUNBUFFERED=1 PYTHONDONTWRITEBYTECODE=1
CMD ["python3", "-m", "garam.http_api", "core", "--host", "0.0.0.0", "--port", "8080"]
