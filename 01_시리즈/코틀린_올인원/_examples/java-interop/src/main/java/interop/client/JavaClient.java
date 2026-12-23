// 노트: 40-05_자바에서_코틀린_호출하기
package interop.client;

import interop.books.Book;
import interop.books.BookKt;
import interop.books.BookTitles;
import interop.books.Greeter;
import interop.books.Loan;
import interop.books.TitlesKt;
import java.io.IOException;

public class JavaClient {
    // region before
    static String before() {
        Book book = Book.Companion.plain("코틀린 이야기");      // companion은 Companion 객체로 보인다
        return TitlesKt.shortTitle(book.getTitle(), 5, "…");  // 파일 이름 + Kt, 인자를 다 적는다
    }
    // endregion

    // region after
    static String after() {
        Book book = Book.of("코틀린 이야기");                   // @JvmStatic
        return BookTitles.shorten(book.getTitle());           // @file:JvmName, @JvmOverloads
    }
    // endregion

    // region members
    static String members() {
        Book book = Book.of("코틀린 이야기");
        book.setStock(book.getStock() + 2);                   // var
        String status = book.isNew() ? "새 책" : "헌책";        // is로 시작하면 그대로
        return status + " " + book.getStock() + "/" + Book.MAX_LOANS + Book.EMPTY.getTitle();
    }
    // endregion

    // region catch
    static String loadOrEmpty() {
        try {
            return BookKt.load("없는 파일");
        } catch (IOException error) {                         // @Throws가 없으면 자바가 컴파일하지 않는다
            return "";
        }
    }
    // endregion

    // region default-method
    static class Librarian implements Greeter {
        public String getName() { return "사서"; }              // greet()는 물려받는다
    }
    // endregion

    static String isbn() { return BookKt.shelfOfIsbn("978-3"); }

    static int days() { return new Loan("코틀린", 14).days(); }

    static String nullTitle() { return BookTitles.shorten(null); }

    public static java.util.Map<String, Object> run() {
        return java.util.Map.of(
            "before", before(), "after", after(), "members", members(),
            "load", loadOrEmpty(), "greet", new Librarian().greet(), "isbn", isbn(), "days", days());
    }

    public static String callWithNull() { return nullTitle(); }
}
