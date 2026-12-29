from dataclasses import dataclass, field

@dataclass
class Device:
    epoch: int = 0
    last_id: str = ""
    actions: int = 0

    def accept(self, epoch, command_id):
        if epoch < self.epoch:
            return "STALE"
        if epoch == self.epoch:
            return "REPLAY" if command_id == self.last_id else "CONFLICT"
        self.epoch, self.last_id = epoch, command_id
        self.actions += 1
        return "OPENED"

@dataclass
class Server:
    state: str = "HELD"
    token: tuple = (8, "C1")
    effects: set = field(default_factory=set)

    def timeout(self):
        if self.state == "HELD":
            self.state = "UNKNOWN"

    def confirm(self, token, proof):
        if token != self.token or self.state not in {"HELD","UNKNOWN"}:
            return False
        if proof != "VERIFIED_OPEN":
            return False
        self.state = "ACTIVE"
        self.effects.add("R1")
        return True

device, server = Device(), Server()
first = device.accept(8, "C1")
server.timeout()
assert first == "OPENED" and server.state == "UNKNOWN"
assert not server.confirm((8,"C1"), "NO_SIGNAL")
replay = device.accept(8, "C1")
assert replay == "REPLAY" and device.actions == 1
assert device.accept(8, "X") == "CONFLICT"
assert server.confirm((8,"C1"), "VERIFIED_OPEN")
assert not server.confirm((8,"C1"), "VERIFIED_OPEN")
print(f"after_timeout=UNKNOWN resend={replay} actions={device.actions} state={server.state}")

server.state = "RETURNED"
assert not server.confirm((8,"C1"), "VERIFIED_OPEN")
assert server.effects == {"R1"}
assert device.accept(10, "C2") == "OPENED"
assert device.accept(8, "C1") == "STALE"
assert device.actions == 2
print("late_confirmation=ignored stale_command=STALE total_actions=2")

fresh = Device()
assert fresh.accept(8, "C1") == "OPENED"
print("lost_device_state=old_command_accepted")
