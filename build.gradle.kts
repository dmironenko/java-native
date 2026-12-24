plugins {
    application
    pmd
    id("com.diffplug.spotless") version "8.10.2"
}

repositories {
    mavenCentral()
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

application {
    mainClass.set("org.example.Main")
}

dependencies {
    val junit = "5.10.1"
    testImplementation("org.junit.jupiter:junit-jupiter-api:$junit")
    testImplementation("org.junit.jupiter:junit-jupiter-params:$junit")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:$junit")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.1")
}

val exampleProperty = "example.library"
val exampleSource = file("src/test/native/example.c")
val exampleLibrary = layout.buildDirectory.file("native/${System.mapLibraryName("example")}").get().asFile
val nativeAccess = "--enable-native-access=ALL-UNNAMED"

val buildExample by tasks.registering(Exec::class) {
    group = "build"
    description = "Compile the example library with Clang"
    inputs.file(exampleSource)
    outputs.file(exampleLibrary)
    val shared = if (System.getProperty("os.name").startsWith("Mac")) "-dynamiclib" else "-shared"
    commandLine("clang", "-std=c11", shared, "-fPIC", exampleSource, "-o", exampleLibrary)
}

tasks.test {
    dependsOn(buildExample)
    inputs.file(exampleLibrary)
    systemProperty(exampleProperty, exampleLibrary.absolutePath)
    jvmArgs(nativeAccess)
    useJUnitPlatform()
}

tasks.named<JavaExec>("run") {
    dependsOn(buildExample)
    systemProperty(exampleProperty, exampleLibrary.absolutePath)
    jvmArgs(nativeAccess)
}

val demoTest = "**/org/example/DemoTest.java"

spotless {
    java {
        targetExclude(demoTest)
        googleJavaFormat()
    }
}

pmd {
    toolVersion = "7.27.0"
}

tasks.named<Pmd>("pmdTest") {
    exclude(demoTest)
}
