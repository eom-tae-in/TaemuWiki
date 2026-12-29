from collections import deque

def trial(separate):
    work = [("A",0)] * 80 + [("B",0)] * 5
    fifo = deque(work)
    a = deque(w for w in work if w[0]=="A")
    b = deque(w for w in work if w[0]=="B")
    done = {"A":[], "B":[]}
    for tick in range(1,10):
        for slot in range(10):
            if separate:
                queue = b if slot < 2 and b else a if a else b
            else:
                queue = fifo
            if queue:
                region, arrival = queue.popleft()
                done[region].append(tick-arrival)
    assert len(done["A"]) == 80 and len(done["B"]) == 5
    return done["A"][-1],done["B"][-1]

fifo, share = trial(False),trial(True)
assert fifo == (8,9) and share == (9,3)
print(f"last_slot (A,B) fifo={fifo} shared={share}")

def queue_trace(capacity):
    q, rejected = 0, 0
    series = []
    for incoming in [150]*4 + [50]*4:
        count = q + incoming
        q = max(count - 100,0)
        rejected += max(0,q-capacity)
        q = min(q,capacity)
        series.append(q)
    return series, rejected

sizes, lost = queue_trace(120)
assert sizes == [50,100,120,120,70,20,0,0] and lost == 80
print(f"backlog={sizes} rejected={lost}")
assert 3**3 == 27
print("attempts three_layers=27 one_layer=3")
