import Cafe
import SwiftUI

// region view
struct BoardView: View {
    let board: Board
    @State private var orders: [String] = []

    var body: some View {
        VStack {
            List(Array(orders.enumerated()), id: \.offset) { Text($0.element) }
            Button("라떼 주문") { board.add(name: "라떼") }
        }
        .task {
            do {
                for try await latest in board.orders.asAsyncSequence() { orders = latest }
            } catch { orders = [] }
        }
    }
}
// endregion
