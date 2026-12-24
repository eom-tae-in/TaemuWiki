// 자바스크립트 쪽에서 계산대를 쓰는 모습. 실행: node till.mjs <만들어진 .mjs의 경로>
const { Till } = await import(process.argv[2])

// region till
const till = new Till({ ask: async won => won }, 1)
console.log(await Promise.all([till.sellCake(), till.sellCake()]))

const wrongType = new Till({ ask: async won => `${won}` }, 1)
console.log(await wrongType.sellCake())

const broken = new Till({ ask: async () => null.name }, 1)
console.log(await broken.sellCake())
// endregion
