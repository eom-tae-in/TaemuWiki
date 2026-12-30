import Cafe

let shop = Shop()
let latte = Menu(name: "라떼", price: 5_000)

// region price
let price: Int32? = shop.priceOf(name: "라떼")
print(price! + 500)
// endregion

print(shop.total(menu: latte, size: .LARGE))

do {
    print(try shop.make(name: "모카"))
} catch let soldOut as SoldOut {
    print(soldOut.message ?? "")
}

// region pay
switch shop.pay(won: 3_000).sealedType() {
case .paid(let paid): print("\(paid.value.won)원 받았어요")
case .refused(let refused): print(refused.value.reason)
}
// endregion

print(greeting())

let counter = Counter()
print(try await counter.brew(name: "라떼"))

// region flow
for try await people in counter.waiting().asAsyncSequence() {
    print("앞에 \(people)명")
}
// endregion

// region cancel
let task = Task { try await roast() }
try await Task.sleep(for: .milliseconds(100))
task.cancel()
do {
    print(try await task.value)
} catch is CancellationError {
    print("그만뒀어요")
}
// endregion

if CommandLine.arguments.contains("refund") { print(refund(won: 0)) }
