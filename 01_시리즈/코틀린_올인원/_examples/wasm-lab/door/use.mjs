// 만들어진 모듈을 자바스크립트에서 쓰는 모습. 실행: node use.mjs <만들어진 .mjs의 경로>
import { pathToFileURL } from 'node:url'
const door = await import(pathToFileURL(process.argv[2]))

// region use
const cart = door.newCart()
door.addTo(cart, 5000, 3)

console.log(cart, door.totalOf(cart))
console.log(door.menuNames())
// endregion

// region odd
console.log(door.half('5000'), door.half('오천'), door.half(4999.9))
try { door.hello(5000) } catch (error) { console.log(`${error}`) }
try { door.totalOf({}) } catch (error) { console.log(`${error}`) }
// endregion
