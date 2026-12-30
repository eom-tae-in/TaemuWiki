import CafeKit

let shop = Shop()
let latte = Menu(name: "라떼", price: 5_000)

// region price
let price: KotlinInt? = shop.priceOf(name: "라떼")
print(price!.int32Value + 500)
// endregion

print(shop.total(menu: latte, size: .large))

do {
    print(try shop.make(name: "모카"))
} catch {
    print(error.localizedDescription)
}

// region pay
switch shop.pay(won: 3_000) {
case let paid as PaymentPaid: print("\(paid.won)원 받았어요")
case let refused as PaymentRefused: print(refused.reason)
default: fatalError("모르는 결과")
}
// endregion

print(ShopKt.greeting())
