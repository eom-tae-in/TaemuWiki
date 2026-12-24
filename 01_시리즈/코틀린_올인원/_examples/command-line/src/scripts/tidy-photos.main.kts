// 노트: 61-03_코틀린_스크립트_활용. 찍은 순서대로 photo-001.jpg부터 이름을 붙인다
// region tidy
@file:Import("dry-run.main.kts")

import java.io.File
import kotlin.system.exitProcess

if (args.isEmpty()) {
    System.err.println("쓰는 법: tidy-photos.main.kts <폴더> [--apply]")
    exitProcess(1)
}
val plan = Plan(args)
val (named, unnamed) = File(args[0]).listFiles { it.extension == "jpg" }
    .orEmpty().partition { it.name.startsWith("photo-") }

unnamed.sortedBy { it.lastModified() }.forEachIndexed { index, photo ->
    val name = "photo-%03d.jpg".format(named.size + index + 1)
    plan.step("${photo.name} → $name") {
        check(photo.renameTo(photo.resolveSibling(name)))
    }
}
// endregion
