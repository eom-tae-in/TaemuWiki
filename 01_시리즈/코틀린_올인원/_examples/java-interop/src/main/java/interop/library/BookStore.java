// 노트: 40-04_코틀린에서_자바_호출하기
package interop.library;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

// region null-marked
@NullMarked
public class BookStore {
    public String firstTitle() { return "코틀린"; }
    public @Nullable String memo() { return null; }
}
// endregion
