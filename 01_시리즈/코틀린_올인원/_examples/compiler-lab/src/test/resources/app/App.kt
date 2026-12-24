// 노트: 47-99. 라이브러리 v1으로 컴파일해서 이미 배포한 앱.
package app

import menu.priceOf

// region app
fun order(): String = "모카 ${priceOf("모카")}원"
// endregion
