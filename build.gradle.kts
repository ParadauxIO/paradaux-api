plugins {
    java
    id("org.springframework.boot") version "4.2.1"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "io.paradaux"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

configurations {
    compileOnly {
        extendsFrom(configurations.annotationProcessor.get())
    }
}

repositories {
    mavenCentral()
}

// Versions without an explicit number are managed by the Spring Boot BOM.
dependencies {
    // Web: Spring MVC serves the API; WebClient is only used for outbound calls
    // (Cloudflare Turnstile, Discord).
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-webclient")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    // OpenAPI description (/v3/api-docs) and Swagger UI (/swagger-ui.html)
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.3.1")

    // Observability — actuator health/info/prometheus on a separate management port
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    runtimeOnly("io.micrometer:micrometer-registry-prometheus")

    // Persistence. Schema migrations live in src/main/resources/db/migration.
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    implementation("org.mybatis.spring.boot:mybatis-spring-boot-starter:4.1.0")
    runtimeOnly("org.postgresql:postgresql")

    // Rate limiting
    implementation("org.springframework.boot:spring-boot-starter-data-redis")

    // Caching
    implementation("org.springframework.boot:spring-boot-starter-cache")
    implementation("com.github.ben-manes.caffeine:caffeine")

    // MaxMind GeoLite2 CSV import
    implementation("com.opencsv:opencsv:5.12.0")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")

    // Development tools
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    // Test. Integration tests run against a real PostgreSQL started in-process
    // (no Docker needed); the BOM picks the server version.
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation(platform("io.zonky.test.postgres:embedded-postgres-binaries-bom:19.0.0"))
    testImplementation("io.zonky.test:embedded-postgres:2.2.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
