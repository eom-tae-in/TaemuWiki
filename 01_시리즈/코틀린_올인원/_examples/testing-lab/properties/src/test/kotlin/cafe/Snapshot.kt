package cafe

import kotlin.io.path.Path
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertEquals

// region snapshot
fun assertSnapshot(name: String, actual: String) {
    val file = Path("src/test/snapshots/$name.txt")
    if (System.getProperty("updateSnapshots").toBoolean()) file.writeText(actual)
    assertEquals(file.readText(), actual, "$name 스냅숏과 달라요. 맞는 변화라면 -PupdateSnapshots로 다시 적어요")
}
// endregion
