import sqlite3
from contextlib import closing, ExitStack
from pathlib import Path
from tempfile import TemporaryDirectory

with TemporaryDirectory() as folder, ExitStack() as stack:
    def connect(name):
        return stack.enter_context(closing(sqlite3.connect(Path(folder) / name)))
    db, backup, restored = connect("live.db"), connect("before.db"), connect("dr.db")
    db.executescript("""
      CREATE TABLE ride(t TEXT, id TEXT, state TEXT NOT NULL, PRIMARY KEY(t,id));
      CREATE TABLE grant_log(t TEXT, ride TEXT, rule TEXT, points INTEGER NOT NULL,
                             PRIMARY KEY(t,ride,rule));
      INSERT INTO ride VALUES('A','R1','ACTIVE');
      INSERT INTO ride VALUES('B','R1','ACTIVE');
    """)
    db.backup(backup)
    def finish(c):
        with c:
            c.execute("UPDATE ride SET state='RETURNED' WHERE t='A' AND id='R1' AND state='ACTIVE'")
            return c.execute("""INSERT INTO grant_log
                SELECT t,id,'RETURN',200 FROM ride
                WHERE t='A' AND id='R1' AND state='RETURNED'
                ON CONFLICT(t,ride,rule) DO NOTHING""").rowcount

    def state(c):
        a,b = c.execute("SELECT state FROM ride WHERE id='R1' ORDER BY t").fetchall()
        amount = c.execute("SELECT coalesce(sum(points),0) FROM grant_log WHERE t='A'").fetchone()[0]
        return a[0], b[0], 1000 + amount

    with db:
        db.execute("ALTER TABLE ride ADD COLUMN confirmed_at TEXT")
    assert finish(db) == 1 and finish(db) == 0
    with db:
        db.execute("UPDATE ride SET confirmed_at='example' WHERE t='A' AND id='R1'")
    def new_reader(c):
        values = c.execute("SELECT confirmed_at FROM ride WHERE t='A' AND id='R1'").fetchone()
        assert values == ("example",)
        return state(c)
    before = new_reader(db)
    assert before == ("RETURNED","ACTIVE",1200)
    print("before_release_rollback",*before)
    assert state(db) == before
    print("old_reader","r1",*state(db))
    backup.backup(restored)
    assert state(restored) == ("ACTIVE","ACTIVE",1000)
    print("restored_copy",*state(restored))
    assert state(restored) != state(db)
    print("reopen=BLOCKED")
    with db:
        db.execute("ALTER TABLE ride RENAME COLUMN state TO new_state")
    try:
        state(db)
    except sqlite3.OperationalError as e:
        assert "no such column" in str(e)
        print("old_reader_after_rename=FAILED")
    else:
        raise AssertionError("old reader unexpectedly worked")
