import CafeKit

// region roast
let task = Task { try await ShopKt.roast() }
try await Task.sleep(for: .milliseconds(100))
task.cancel()
print(try await task.value)
// endregion
