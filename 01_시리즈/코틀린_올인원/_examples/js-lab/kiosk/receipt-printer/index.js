// 코틀린이 모르는, 남이 쓴 자바스크립트 패키지 흉내
export function printReceipt(title, options = {}) {
  const { width = 20, currency = '원' } = options
  return `${title.padEnd(width, '.')} ${currency}`
}

export class Drawer {
  static count = 0
  constructor(owner) { this.owner = owner; this.coins = []; Drawer.count += 1 }
  put(coin) { this.coins.push(coin); return this.coins.length }
  get total() { return this.coins.reduce((sum, coin) => sum + coin, 0) }
}

export const tips = { rate: 0.1, note: null }
