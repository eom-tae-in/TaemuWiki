// 자바스크립트 쪽에서 계산대를 쓰는 모습. 실행: node till.mjs <만들어진 .mjs의 경로>
import { pathToFileURL } from 'node:url'
const { openTill, sellCake } = await import(pathToFileURL(process.argv[2]))

// region till
const till = openTill({ ask: async won => won }, 1)
console.log(await Promise.all([sellCake(till), sellCake(till)]))

const wrongType = openTill({ ask: async won => `${won}` }, 1)
console.log(await sellCake(wrongType))

const broken = openTill({ ask: async () => null.name }, 1)
console.log(await sellCake(broken))
// endregion
