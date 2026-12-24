// 노트: 62-03. 앱은 고친 1.0.1과 함께 컴파일했다.
package cases

import price.discounted

// region screen
fun screenLine(menuPrice: Int): String = "할인가 ${discounted(10) { menuPrice }}원"
// endregion
