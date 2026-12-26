"""State transitions only. Labels are row identifiers, not credentials."""
import sqlite3
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from tempfile import TemporaryDirectory
from threading import Barrier


def require(value):
    if not value:
        raise AssertionError("refresh invariant")


def start(file):
    db = sqlite3.connect(file)
    db.executescript("""
        CREATE TABLE family (id TEXT PRIMARY KEY, closed INT NOT NULL);
        CREATE TABLE marker (label TEXT PRIMARY KEY, fid TEXT NOT NULL, used INT NOT NULL);
        CREATE UNIQUE INDEX one_live ON marker(fid) WHERE used=0;
        INSERT INTO family VALUES('phone',0),('tablet',0);
        INSERT INTO marker VALUES('P0','phone',0),('T0','tablet',0);
    """)
    db.close()


def rotate(file, old, candidate, gate=None):
    db = sqlite3.connect(file, timeout=5, isolation_level=None)
    try:
        if gate:
            gate.wait(timeout=5)
        db.execute("BEGIN IMMEDIATE")
        row = db.execute("""
            SELECT fid,used,closed FROM marker JOIN family ON fid=id WHERE label=?
        """, (old,)).fetchone()
        if not row or row[2]:
            result = "DENIED"
        elif row[1]:
            db.execute("UPDATE family SET closed=1 WHERE id=?", (row[0],))
            result = "REUSE_CLOSED"
        else:
            db.execute("UPDATE marker SET used=1 WHERE label=?", (old,))
            db.execute("INSERT INTO marker VALUES(?,?,0)", (candidate,row[0]))
            result = "ROTATED"
        db.commit()
        return result
    except Exception:
        db.rollback()
        raise
    finally:
        db.close()


def live(file, family):
    db = sqlite3.connect(file)
    try:
        return db.execute("""
            SELECT count(*) FROM marker JOIN family ON fid=id
            WHERE fid=? AND used=0 AND closed=0
        """, (family,)).fetchone()[0]
    finally:
        db.close()


with TemporaryDirectory() as folder:
    file = Path(folder) / "lost.db"
    start(file)
    require(rotate(file,"P0","P1") == "ROTATED")
    require(live(file,"phone") == 1)
    require(rotate(file,"P0","P2") == "REUSE_CLOSED")
    require(rotate(file,"P1","P3") == "DENIED")
    require(rotate(file,"T0","T1") == "ROTATED")
    print("lost response: phone=closed tablet=active")

    file = Path(folder) / "race.db"
    start(file)
    gate = Barrier(2)
    with ThreadPoolExecutor(max_workers=2) as pool:
        jobs = [pool.submit(rotate,file,"P0",label,gate) for label in ("P1","P2")]
        results = sorted(job.result(timeout=10) for job in jobs)
    require(results == ["REUSE_CLOSED", "ROTATED"])
    require(live(file,"phone") == 0 and live(file,"tablet") == 1)
    print("race: rotated=1 reuse=1 usable_phone_successors=0")

    file = Path(folder) / "rollback.db"
    start(file)
    try:
        rotate(file,"P0","T0")
    except sqlite3.IntegrityError:
        require(rotate(file,"P0","P1") == "ROTATED")
        print("failed insert: initial marker usable after rollback")
    else:
        raise AssertionError("expected duplicate label")
