import Cafe

// region board
let board = Board()
board.add(name: "라떼")
print(board.orders.value)

let screen = Task {
    for try await orders in board.orders.asAsyncSequence() { print("화면:", orders) }
}
try await Task.sleep(for: .milliseconds(100))
board.add(name: "모카")
try await Task.sleep(for: .milliseconds(100))
screen.cancel()
// endregion
