plugins {
	java
	checkstyle
	id("org.springframework.boot") version "4.1.2"
	id("io.spring.dependency-management") version "1.1.7"
}

checkstyle {
    toolVersion = "12.3.0"
    isIgnoreFailures = false
    maxErrors = 0
    maxWarnings = Int.MAX_VALUE
}

group = "org.gepron1x"
version = "0.0.1-SNAPSHOT"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

repositories {
	mavenCentral()
}

dependencies {

	compileOnly("org.projectlombok:lombok:1.18.44")
	annotationProcessor("org.projectlombok:lombok:1.18.44")

	testCompileOnly("org.projectlombok:lombok:1.18.44")
	testAnnotationProcessor("org.projectlombok:lombok:1.18.44")

	implementation("org.springframework.boot:spring-boot-starter-data-jpa")
	implementation("org.springframework.boot:spring-boot-starter-flyway")
	implementation("org.springframework.boot:spring-boot-starter-security")
	implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.thymeleaf.extras:thymeleaf-extras-springsecurity6")
	implementation("org.postgresql:postgresql")
	implementation("org.flywaydb:flyway-core")
	implementation("org.flywaydb:flyway-database-postgresql")
	testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
	testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
	testImplementation("org.springframework.boot:spring-boot-starter-security-test")
	testImplementation("org.springframework.boot:spring-boot-starter-thymeleaf-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testRuntimeOnly("com.h2database:h2:2.3.232")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform {
        excludeTags("demo")
    }
}

tasks.register<Test>("demoFailingTest") {
    description = "Runs the defect demonstration test"
    group = "verification"
    dependsOn(tasks.testClasses)

    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    javaLauncher.set(tasks.test.flatMap { it.javaLauncher })

    useJUnitPlatform {
        includeTags("demo")
    }
}

/**
 * Статический анализ SQL-файлов (sqlfluff, диалект PostgreSQL).
 * Установка: pip install -r scripts/requirements-sqlfluff.txt
 * Путь к sqlfluff можно задать через -Psqlfluff=... или переменную окружения SQLFLUFF.
 */
tasks.register<Exec>("sqlLint") {
	group = "verification"
	description = "Проверяет SQL-файлы линтером sqlfluff"
	val sqlfluffExecutable = providers.gradleProperty("sqlfluff")
		.orElse(providers.environmentVariable("SQLFLUFF"))
		.getOrElse("sqlfluff")
	executable = sqlfluffExecutable
	args("lint", "src/main/resources/db/migration")
	if (layout.projectDirectory.dir("database/schema").asFile.isDirectory) {
		args("database/schema")
	}
}
