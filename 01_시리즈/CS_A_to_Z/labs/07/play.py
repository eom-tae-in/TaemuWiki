#!/usr/bin/env python3
"""두 세션의 대본을 순서대로 실행해요.
사용법: python3 play.py 대본.txt
대본의 줄: 'A> SQL' 'B> SQL' '# 설명'. 앞의 문장이 잠금을 기다리면 "기다리는 중"이라고 적고 다음 줄로 넘어가요."""
import queue, subprocess, sys, threading, time

PSQL = ["docker", "exec", "-i", "cs-pg", "psql", "-X", "-q", "-U", "postgres", "-d", "lab",
        "-v", "VERBOSITY=terse", "-P", "footer=off", "-P", "null=(null)"]

class Session:
    def __init__(self, name):
        self.name, self.n, self.waiting = name, 0, None
        self.p = subprocess.Popen(PSQL, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, bufsize=1)
        self.q = queue.Queue()
        threading.Thread(target=lambda: [self.q.put(l.rstrip("\n")) for l in self.p.stdout], daemon=True).start()
        self.send("set search_path = pebble;", quiet=True)

    def send(self, sql, quiet=False):
        self.n += 1
        self.p.stdin.write(f"{sql}\n\\echo __{self.n}__ :ROW_COUNT\n"); self.p.stdin.flush()
        self.waiting = sql
        self.collect(1.0, quiet)

    def collect(self, timeout, quiet=False, again=False):
        """끝 표시가 올 때까지 모아요. 시간 안에 안 오면 잠금을 기다리는 거예요."""
        out, end = [], time.time() + timeout
        while time.time() < end:
            try: line = self.q.get(timeout=max(0.01, end - time.time()))
            except queue.Empty: break
            if line.startswith(f"__{self.n}__"):
                rows, sql = line.split()[-1], self.waiting.lower().lstrip()
                self.waiting = None
                time.sleep(0.1)                          # 오류 글은 다른 통로로 와서 조금 늦을 수 있어요
                while not self.q.empty(): out.append(self.q.get())
                if again: print(f"  {self.name}  (기다리던 문장의 결과)")
                if not quiet:
                    if out: print("\n".join(f"      {l}" for l in out if l.strip()))
                    elif sql.startswith(("update", "insert", "delete")): print(f"      바뀐 행 {rows}개")
                return True
            out.append(line)
        if not quiet and not again: print("      … 잠금을 기다리는 중")
        for l in out: self.q.put(l)
        return False

def main(path):
    s = {}
    for raw in open(path, encoding="utf-8"):
        line = raw.strip()
        if not line: continue
        if line.startswith("#"): print(f"\n{line}"); continue
        who, sql = line[0], line[2:].strip()
        if who not in s: s[who] = Session(who)
        print(f"  {who}> {sql}")
        s[who].send(sql)
        for other in s.values():                         # 방금 한 일로 풀려난 세션이 있나요?
            if other.waiting and other.name != who:
                other.collect(1.3, again=True)
    for x in s.values(): x.p.stdin.close(); x.p.wait(5)

main(sys.argv[1])
