plugins { java }
dependencies {
    implementation("com.acme:money:1.0")      // 직접 선언 (깊이 1)
    implementation("com.acme:lib-x:1.0")      // lib-x → money 1.5
    implementation("com.acme:lib-y:1.0")      // lib-y → lib-x 1.0
}
