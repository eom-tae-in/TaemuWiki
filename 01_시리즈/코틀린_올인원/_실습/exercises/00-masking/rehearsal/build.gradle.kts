// 내놓을 파일을 채점하는 모듈. 고치지 않아요.
plugins { kotlin("jvm") }

kotlin { jvmToolchain(21) }

dependencies { testImplementation(kotlin("test")) }

val library = project(":masking").layout
val notes = library.projectDirectory
val practiceRepository = library.buildDirectory.dir("repo")

tasks.test {
    dependsOn(":masking:publishAllPublicationsToPracticeRepository")
    inputs.files(notes.dir("api"), notes.file("changes.txt"), practiceRepository)
    systemProperty("library.notes", notes.asFile.path)
    systemProperty("library.repository", practiceRepository.get().asFile.path)
}
