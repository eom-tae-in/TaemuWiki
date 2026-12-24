// 만들어진 모듈을 자바스크립트에서 쓰는 모습. 실행: node use.mjs <만들어진 .mjs의 경로>
const { MenuItem, Cart, discounted, orderNumber, priceFrom } = await import(process.argv[2])

// region use
const latte = new MenuItem('라떼', 5000)
const cart = new Cart()
cart.add(latte)
cart.addMany(latte, 2)

console.log(cart.total, cart.lines.asJsReadonlyArrayView().length)
console.log(await cart.pay())
console.log(discounted(5000), discounted(5000, 0.5), orderNumber())
// endregion

// region trust
console.log(new MenuItem(5000, '라떼').price)
try { priceFrom('5000') } catch (error) { console.log(error.message) }
// endregion
