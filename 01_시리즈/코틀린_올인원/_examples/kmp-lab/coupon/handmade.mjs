// region rule
const COUPON_LIMIT = 3000

function couponDiscount(total, percent) {
    const discount = Math.round(total * percent / 100)
    return Math.min(discount, COUPON_LIMIT)
}
// endregion

const totals = [4550, 12990, 48000]
console.log('손으로 옮긴 JS: ' + totals.map(total => `${total}원에서 ${couponDiscount(total, 15)}원`).join(', '))
