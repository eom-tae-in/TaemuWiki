"""A narrow operational decision log. No raw HTTP or user-supplied identifiers."""
import json
from uuid import uuid4

ACTIONS = {"RENTAL_READ","RETURN_REQUEST"}
STATUS = {"ALLOWED": {200,204}, "UNAUTHENTICATED": {401},
          "INSUFFICIENT_SCOPE": {403}, "NOT_VISIBLE": {404}}


def decision(action, result, status):
    if action not in ACTIONS or status not in STATUS.get(result, set()):
        raise ValueError("unapproved event")
    if result == "ALLOWED" and status != (200 if action == "RENTAL_READ" else 204):
        raise ValueError("action mismatch")
    return json.dumps({"trace": uuid4().hex, "action": action,
                       "result": result, "status": status}, sort_keys=True)


def require(value):
    if not value:
        raise AssertionError("invalid audit record")


incoming = {"Authorization":"CANARY_A","Cookie":"CANARY_B",
            "identity":"CANARY_C","location":"CANARY_D"}
for action, result, status in [
    ("RENTAL_READ","ALLOWED",200),
    ("RETURN_REQUEST","ALLOWED",204),
    ("RENTAL_READ","UNAUTHENTICATED",401),
    ("RETURN_REQUEST","INSUFFICIENT_SCOPE",403),
    ("RENTAL_READ","NOT_VISIBLE",404)
]:
    record = decision(action,result,status)
    require(set(json.loads(record)) == {"trace","action","result","status"})
    require(all(value not in record for value in incoming.values()))
rejected = 0
for args in [("CANARY_A","ALLOWED",200), ("RENTAL_READ","CANARY_B",404),
             ("RENTAL_READ","ALLOWED",204), ("RETURN_REQUEST","NOT_VISIBLE",200)]:
    try:
        decision(*args)
    except ValueError:
        rejected += 1
require(rejected == 4)
print("decision events=5 fields=4 invalid combinations rejected=4")
