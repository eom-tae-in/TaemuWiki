// 노트: 52-03_IDE의_스크립팅과_노트북_지원
package core.tooling

// region sales
fun averagePrice(prices: List<Int>): Int =
    if (prices.isEmpty()) 0 else prices.sum() / prices.size
// endregion
