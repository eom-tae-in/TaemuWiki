import Cafe
import SwiftUI

// region app
@main
struct CafeApp: App {
    private let board = Board()

    var body: some Scene {
        WindowGroup { BoardView(board: board) }
    }
}
// endregion
