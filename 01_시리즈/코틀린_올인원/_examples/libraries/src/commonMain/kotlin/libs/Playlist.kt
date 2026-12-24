package libs

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentHashSetOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.plus
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

// region first
fun oldAndNew(): List<PersistentList<String>> {
    val morning = persistentListOf("바다", "산")
    val evening = morning.adding("강")
    return listOf(morning, evening)
}
// endregion

// region undo
class PlaylistEditor {
    private var history = persistentListOf(persistentListOf<String>())

    val songs: PersistentList<String> get() = history.last()

    fun change(edit: (PersistentList<String>) -> PersistentList<String>) {
        history = history.adding(edit(songs))
    }

    fun undo() {
        if (history.size > 1) history = history.removingAt(history.lastIndex)
    }
}
// endregion

// region mutate
fun addMany(songs: PersistentList<String>, count: Int): PersistentList<String> =
    songs.mutate { draft ->
        for (number in 1..count) draft.add("노래 $number")
        draft.removeAt(0)
    }
// endregion

// region order
fun orderKept(): List<String> = persistentSetOf("산", "바다", "강").toList()

fun orderNotPromised(): Set<String> = persistentHashSetOf("산", "바다", "강")
// endregion

// region snapshot
fun copiedOnce(source: MutableList<String>): Pair<List<String>, Boolean> {
    val fixed = source.toImmutableList()
    source.add("나중에 넣은 노래")
    return fixed to (fixed.toImmutableList() === fixed)
}
// endregion

// region inside
fun stillChanges(): List<List<String>> {
    val albums = persistentListOf(mutableListOf("바다"))
    albums[0].add("산")
    return albums
}
// endregion

// region plus
fun withPlus(songs: PersistentList<String>): PersistentList<String> = songs + "강"
// endregion

fun fromList(songs: List<String>): PersistentList<String> = songs.toPersistentList()
