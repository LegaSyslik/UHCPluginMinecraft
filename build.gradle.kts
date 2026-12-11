plugins {
    java
    // Плагин для автоматического запуска тестового сервера Paper
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

group = "ru.example"
version = "2.3.1"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

val paperApi = "io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT"

dependencies {
    // Paper предоставляет API во время работы сервера — в jar его класть нельзя
    compileOnly(paperApi)
    // Тестам API нужен во время выполнения: проверяем TabCompleter без запуска сервера
    testImplementation(paperApi)
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

tasks {
    compileJava {
        // В коде есть русские сообщения — компилируем строго в UTF-8,
        // иначе на Windows с кодировкой по умолчанию они превратятся в кракозябры
        options.encoding = "UTF-8"
    }
    processResources {
        // version в plugin.yml берётся из version проекта.
        // inputs.property обязателен: иначе Gradle считает задачу UP-TO-DATE
        // и в jar остаётся старая версия после изменения project.version
        val pluginVersion = project.version.toString()
        inputs.property("pluginVersion", pluginVersion)
        filesMatching("plugin.yml") {
            expand("version" to pluginVersion)
        }
    }
    test {
        useJUnitPlatform()
        // В тестах есть русские строки — тоже UTF-8
        systemProperty("file.encoding", "UTF-8")
    }
    runServer {
        minecraftVersion("1.21.11")
        jvmArgs("-Dcom.mojang.eula.agree=true")
    }
}
