"""Pure account-linking model. Inputs represent identities already verified by an RP."""
import sqlite3

db = sqlite3.connect(":memory:")
db.executescript("""
    CREATE TABLE account (uid TEXT PRIMARY KEY);
    CREATE TABLE external_id (
        issuer TEXT NOT NULL, subject TEXT NOT NULL, uid TEXT NOT NULL,
        PRIMARY KEY(issuer,subject), FOREIGN KEY(uid) REFERENCES account(uid)
    );
    INSERT INTO account VALUES('u1'),('u2');
""")
db.execute("PRAGMA foreign_keys=ON")


def link(signed_in_uid, recent_reauth, confirmed, issuer, subject):
    if not signed_in_uid or not recent_reauth or not confirmed:
        return "NEED_CONFIRMATION"
    with db:
        db.execute("""
            INSERT INTO external_id VALUES(?,?,?)
            ON CONFLICT(issuer,subject) DO NOTHING
        """, (issuer,subject,signed_in_uid))
        owner = db.execute("SELECT uid FROM external_id WHERE issuer=? AND subject=?",
                           (issuer,subject)).fetchone()[0]
        return "LINKED" if owner == signed_in_uid else "CONFLICT"


def check(label, outcome, expected):
    if outcome != expected:
        raise AssertionError(label)
    print(label, outcome)


p = "https://one.example.test"
q = "https://two.example.test"
check("fresh confirmation missing", link("u1",False,True,p,"17"), "NEED_CONFIRMATION")
check("first link", link("u1",True,True,p,"17"), "LINKED")
check("repeat link", link("u1",True,True,p,"17"), "LINKED")
check("other issuer same sub", link("u2",True,True,q,"17"), "LINKED")
check("different account", link("u2",True,True,p,"17"), "CONFLICT")
rows = db.execute("SELECT issuer,subject,uid FROM external_id ORDER BY issuer").fetchall()
if rows != [(p,"17","u1"), (q,"17","u2")]:
    raise AssertionError("unexpected link")
db.close()
print("links",len(rows))
