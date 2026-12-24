// 노트: 48-03. 자바 표준 API로 만든 어노테이션 프로세서. 자바 클래스만 볼 줄 알고, 자바 파일을 만든다.
package codegen.apt

import codegen.ToMap
import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.ElementKind
import javax.lang.model.element.TypeElement
import javax.lang.model.util.ElementFilter

// region apt
class ToMapJavaProcessor : AbstractProcessor() {
    override fun getSupportedAnnotationTypes() = setOf(ToMap::class.java.name)
    override fun getSupportedSourceVersion(): SourceVersion = SourceVersion.latestSupported()

    override fun process(annotations: Set<TypeElement>, round: RoundEnvironment): Boolean {
        ElementFilter.typesIn(round.getElementsAnnotatedWith(ToMap::class.java)).forEach(::writeToMap)
        return true
    }
// endregion

    private fun writeToMap(type: TypeElement) {
        val packageName = processingEnv.elementUtils.getPackageOf(type).qualifiedName
        val fields = type.enclosedElements.filter { it.kind == ElementKind.FIELD }.map { it.simpleName.toString() }
        val entries = fields.joinToString("\n") { "        map.put(\"$it\", value.get${it.replaceFirstChar(Char::uppercase)}());" }
        val name = type.simpleName

        processingEnv.filer.createSourceFile("$packageName.${name}Maps", type).openWriter().use {
            it.write(
                """
                |package $packageName;
                |
                |public final class ${name}Maps {
                |    public static java.util.Map<String, Object> toMap($name value) {
                |        var map = new java.util.LinkedHashMap<String, Object>();
                |$entries
                |        return map;
                |    }
                |}
                |
                """.trimMargin(),
            )
        }
    }
}
