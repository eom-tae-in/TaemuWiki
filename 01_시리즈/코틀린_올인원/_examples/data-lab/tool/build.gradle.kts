// region tool
plugins { application }

dependencies {
    implementation("com.github.ajalt.clikt:clikt:5.2.1")
}

application {
    mainClass = "tool.SalesTotalKt"
    applicationName = "sales-total"
    applicationDefaultJvmArgs =
        listOf("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
}
// endregion

tasks.test { dependsOn(tasks.installDist) }
