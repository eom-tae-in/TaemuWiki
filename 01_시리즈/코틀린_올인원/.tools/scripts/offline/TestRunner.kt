// 보조 검증용 최소 테스트 실행기 (ADR-0004). 지정한 폴더의 클래스에서 @kotlin.test.Test 함수를 찾아 실행한다.
// 사용: java -cp <클래스패스> kai.offline.TestRunnerKt <테스트 클래스 폴더>
package kai.offline

import java.io.File
import java.lang.reflect.InvocationTargetException
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    val dir = File(args[0])
    val loader = Thread.currentThread().contextClassLoader
    val testAnnotation = Class.forName("kotlin.test.Test", false, loader) as Class<out Annotation>
    val classNames = dir.walkTopDown()
        .filter { it.isFile && it.extension == "class" && !it.name.contains('$') }
        .map { it.relativeTo(dir).path.removeSuffix(".class").replace(File.separatorChar, '.') }
        .sorted()
        .toList()

    var passed = 0
    var failed = 0
    for (name in classNames) {
        val cls = Class.forName(name, true, loader)
        val tests = cls.declaredMethods.filter { it.isAnnotationPresent(testAnnotation) }.sortedBy { it.name }
        if (tests.isEmpty()) continue
        for (method in tests) {
            val instance = cls.getDeclaredConstructor().newInstance()
            try {
                method.invoke(instance)
                passed++
                println("통과  ${cls.simpleName}.${method.name}")
            } catch (e: InvocationTargetException) {
                failed++
                println("실패  ${cls.simpleName}.${method.name} — ${e.targetException}")
            }
        }
    }
    println("테스트: 통과 $passed, 실패 $failed")
    if (failed > 0 || passed == 0) exitProcess(1)
}
