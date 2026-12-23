// 노트: 40-04_코틀린에서_자바_호출하기
package interop.library;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

// region shelf
public class Shelf {
    private final List<String> titles = new ArrayList<>();

    public List<String> getTitles() { return titles; }
    public void putAll(String... newTitles) { titles.addAll(List.of(newTitles)); }
    public boolean in(String title) { return titles.contains(title); }
    public String get(int index) { return titles.get(index); }

    public void onAdded(AddedListener listener) { listener.added(titles.getLast()); }
    public static String load(String path) throws IOException { throw new IOException(path); }

    public interface AddedListener { void added(String title); }
}
// endregion
