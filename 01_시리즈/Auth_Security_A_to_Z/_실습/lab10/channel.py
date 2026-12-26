"""Logical time in seconds. All grants in this model have been authenticated upstream."""
from dataclasses import dataclass


@dataclass(frozen=True)
class Grant:
    device: str
    uid: str
    expires: int


class Channel:
    def __init__(self, grant, now):
        if not allowed(grant, now):
            raise PermissionError("no active session")
        self.grant = grant
        self.topics = set()
        self.closed = False

    def check(self, now):
        if self.closed or not allowed(self.grant, now):
            self.topics.clear()
            self.closed = True
            return False
        return True

    def subscribe(self, now, region):
        if not self.check(now) or (self.grant.uid, region) not in regions:
            return False
        self.topics.add(region)
        return True

    def send(self, now, region):
        if not self.check(now):
            return "CLOSED"
        if (self.grant.uid, region) not in regions:
            self.topics.discard(region)
        return "DELIVER" if region in self.topics else "DENY"


def allowed(grant, now):
    return now < grant.expires and (grant.uid, grant.device) in sessions


def check(result, expected):
    if result != expected:
        raise AssertionError("unexpected authorization decision")


sessions = {("u1","phone"),("u1","tablet")}
regions = {("u1","A")}
phone = Channel(Grant("phone","u1",60),0)
tablet = Channel(Grant("tablet","u1",90),0)
check(phone.subscribe(1,"A"), True)
check(phone.subscribe(1,"B"), False)
check(phone.send(2,"A"), "DELIVER")
check(phone.send(2,"B"), "DENY")
regions.clear()
check(phone.send(3,"A"), "DENY")
regions.add(("u1","A"))
check(phone.send(4,"A"), "DENY")
check(phone.subscribe(5,"A"), True)
check(phone.send(59,"A"), "DELIVER")
check(phone.send(60,"A"), "CLOSED")
check(phone.send(61,"A"), "CLOSED")
print("subscription: A allowed B denied, removal drops A")
print("expiration: t59 deliver t60 closed")

again = Channel(Grant("phone","u1",120),62)
check(again.subscribe(63,"A"), True)
check(tablet.subscribe(63,"A"), True)
sessions.remove(("u1","phone"))
check(again.send(64,"A"), "CLOSED")
check(tablet.send(64,"A"), "DELIVER")
sessions.clear()
check(tablet.send(65,"A"), "CLOSED")
print("logout: phone only, then all devices closed")
