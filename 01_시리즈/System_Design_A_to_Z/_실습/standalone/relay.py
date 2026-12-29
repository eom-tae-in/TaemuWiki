import sqlite3
from contextlib import closing, ExitStack
from pathlib import Path
from tempfile import TemporaryDirectory

with TemporaryDirectory() as d, ExitStack() as scope:
    def db(name):
        return scope.enter_context(closing(sqlite3.connect(Path(d)/name)))
    rides, queue, rewards = db("rides"), db("queue"), db("rewards")
    rides.executescript("""
        CREATE TABLE returns(t TEXT,r TEXT,PRIMARY KEY(t,r));
        CREATE TABLE outbox(t TEXT,e TEXT,r TEXT,sent INT,PRIMARY KEY(t,e));
    """)
    queue.execute("CREATE TABLE log(pos INTEGER PRIMARY KEY,t TEXT,e TEXT,r TEXT,points INT)")
    rewards.executescript("""
        CREATE TABLE seen(t TEXT,e TEXT,r TEXT,points INT,PRIMARY KEY(t,e));
        CREATE TABLE grants(t TEXT,r TEXT,rule TEXT,points INT,PRIMARY KEY(t,r,rule));
        CREATE TABLE conflict(pos INTEGER PRIMARY KEY,e TEXT);
    """)
    with rides:
        rides.execute("INSERT INTO returns VALUES('A','R1')")
        rides.execute("INSERT INTO outbox VALUES('A','E1','R1',0)")
    def publish(mark):
        t,e,r = rides.execute("SELECT t,e,r FROM outbox WHERE sent=0").fetchone()
        with queue:
            queue.execute("INSERT INTO log(t,e,r,points) VALUES(?,?,?,200)",(t,e,r))
        if mark:
            with rides:
                rides.execute("UPDATE outbox SET sent=1 WHERE t=? AND e=?",(t,e))
    publish(False)
    publish(True)
    with queue:
        queue.execute("INSERT INTO log(t,e,r,points) VALUES('A','E2','R1',200)")
        queue.execute("INSERT INTO log(t,e,r,points) VALUES('A','E1','R1',900)")
    def apply(row):
        pos,t,e,r,p = row
        with rewards:
            old = rewards.execute(
                "SELECT r,points FROM seen WHERE t=? AND e=?",(t,e)).fetchone()
            if old == (r,p):
                return "REPLAY"
            if old or p != 200:
                rewards.execute("INSERT INTO conflict VALUES(?,?) ON CONFLICT(pos) DO NOTHING",
                                (pos,e))
                return "CONFLICT"
            rewards.execute("INSERT INTO seen VALUES(?,?,?,?)",(t,e,r,p))
            n = rewards.execute("""INSERT INTO grants VALUES(?,?,'RETURN',?)
                                 ON CONFLICT(t,r,rule) DO NOTHING""",(t,r,p)).rowcount
            return "PAID" if n else "SAME_GRANT"
    records = queue.execute("SELECT * FROM log ORDER BY pos").fetchall()
    decisions = [apply(row) for row in [records[0],*records]]
    assert decisions == ["PAID","REPLAY","REPLAY","SAME_GRANT","CONFLICT"]
    assert rides.execute("SELECT sent FROM outbox").fetchone() == (1,)
    observed = db("rewards")
    counts = [observed.execute("SELECT count(*) FROM "+t).fetchone()[0]
              for t in ("seen","grants","conflict")]
    balance = 1000 + observed.execute("SELECT sum(points) FROM grants").fetchone()[0]
    assert len(records)==4 and counts==[2,1,1] and balance==1200
    print(f"records={len(records)} calls={len(decisions)} results={counts} balance={balance}")
    print(" ".join(decisions))
