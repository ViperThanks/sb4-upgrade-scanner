// Golden fixture for sb4-upgrade-scanner: a Spring Boot 3.2 service on the Gradle Kotlin DSL.
// It is never built by the reactor.

plugins {
    java
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
}

group = "com.example"
version = "1.4.0-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

dependencyManagement {
    imports {
        mavenBom("org.springframework.boot:spring-boot-dependencies:3.2.12")
    }
}

repositories {
    mavenCentral()
}

val jsonPathVersion = "2.9.0"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-json")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // Pulled in "to be safe" years ago; Boot 4 splits this jar into per-technology modules
    implementation("org.springframework.boot:spring-boot-autoconfigure")
    // Servlet container chosen during the Jetty/Undertow evaluation; Boot 4 no longer supports it
    implementation("org.springframework.boot:spring-boot-starter-undertow") {
        exclude(group = "org.springframework.boot", module = "spring-boot-starter-tomcat")
    }
    // Annotation processor pinned in 2022; the version lives in gradle/libs.versions.toml
    compileOnly(libs.lombok)
    implementation(libs.byte.buddy)
    implementation(libs.asm)
    implementation(libs.jsr310)
    // Legacy SOAP and annotation remnants from the JDK 8 era
    implementation("javax.xml.bind:jaxb-api:2.2.11")
    implementation("javax.annotation:javax.annotation-api:1.3.2")
    implementation("com.google.code.findbugs:jsr305:3.0.2")
    runtimeOnly("org.postgresql:postgresql")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("com.jayway.jsonpath:json-path:$jsonPathVersion")
}

tasks.withType<JavaCompile> {
    options.compilerArgs.add("-parameters")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
