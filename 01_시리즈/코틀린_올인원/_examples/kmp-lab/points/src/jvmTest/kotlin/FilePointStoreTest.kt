import java.nio.file.Files

// region file
class FilePointStoreTest : PointStoreContract() {
    override fun open(): PointStore {
        val file = Files.createTempFile("points", ".txt")
        return FilePointStore(file)
    }
}
// endregion
