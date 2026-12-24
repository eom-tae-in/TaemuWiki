package moduta

import java.util.concurrent.*
import org.springframework.dao.DuplicateKeyException

/** 선착순 쿠폰: 100장에 300명이 두 번씩 눌러요. */
class Coupons internal constructor(private val db: Db) {
    enum class Said { GOT, ALREADY, SOLD_OUT }

    // #region issue
    /** 받은 사람부터 적고, 마지막에 남은 수를 줄여요. 모두가 다투는 행은 짧게 잠가요. */
    fun issue(member: String): Said = try {
        db.tx.execute { tx ->
            db.jdbc.sql("INSERT INTO coupon_issue VALUES ('SPRING', ?)")
                .param(member).update()                  // 두 번째면 여기서 멈춰요
            val left = db.jdbc.sql(
                """
                UPDATE coupon SET left_count = left_count - 1
                WHERE coupon_id = 'SPRING' AND left_count > 0
                """,
            ).update()
            if (left == 1) Said.GOT
            else { tx.setRollbackOnly(); Said.SOLD_OUT } // 적은 이름도 지워져요
        }!!
    } catch (again: DuplicateKeyException) { Said.ALREADY }
    // #endregion

    // #region wrong
    /** 틀린 예: 남은 수를 읽고, 앱에서 빼서, 다시 써요. */
    fun readThenWrite(member: String): Said {
        val left = left()
        if (left <= 0) return Said.SOLD_OUT
        db.jdbc.sql("UPDATE coupon SET left_count = ?").param(left - 1).update()
        db.jdbc.sql("INSERT INTO coupon_issue VALUES ('SPRING', ?)")
            .param(member).update()
        return Said.GOT
    }
    // #endregion
    fun left(): Int = db.jdbc.sql("SELECT left_count FROM coupon").query(Int::class.java).single()
    fun issued(): Int = db.count("coupon_issue")
}

fun main() = Db.each { db ->
    val c = Coupons(db)
    fun rush(people: Int, times: Int, how: (String) -> Coupons.Said): Map<Any, Int> {
        db.run("transfer.sql"); val said = ConcurrentHashMap<Any, Int>(); val go = CountDownLatch(1)
        Executors.newFixedThreadPool(20).use { pool ->
            for (t in 1..times) for (p in 1..people) pool.submit { go.await(); said.merge(try { how("M$p") } catch (e: DuplicateKeyException) { "키 중복 오류" }, 1, Int::plus) }
            go.countDown()
        }
        return said.toSortedMap(compareBy { it.toString() })
    }
    rush(300, 1, c::readThenWrite); val over = c.issued()
    Db.say("읽고 나서 쓰기, 300명: 100장인데 %d장 나감, 남은 수 %d", over, c.left()); Db.must(over > 100, "넘게 나가야 해요")
    val said = rush(300, 2, c::issue)
    Db.say("받은 사람을 적고 줄이기, 300명이 두 번씩: %s. 나간 것 %d장, 남은 수 %d", said, c.issued(), c.left())
    Db.must(c.issued() == 100 && c.left() == 0 && said[Coupons.Said.GOT] == 100, "꼭 100장")
}
