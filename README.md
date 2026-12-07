# SCHEME-REPORTER

Generate database schema reports in HTML, PDF, Excel, and DOCX with Maven or Gradle.

## Features

- Supports multiple report formats: HTML, PDF, Excel, and DOCX
- Custom reporter class support
- Uses Thymeleaf as the HTML template engine
- Maven and Gradle integration

## Compatibility

| Component | Supported versions |
|---|---|
| JDK | 21+ |
| Gradle | 8.6 (JDK 21), 9.9.1 (JDK 21/25) |
| Maven | 3.10+ |

## Gradle

Add the plugin and your JDBC driver to `build.gradle.kts`:

```kotlin
plugins {
    id("org.tinywind.scheme-reporter") version "2.0.2"
}

repositories {
    mavenCentral()
}

dependencies {
    schemaReporter("org.postgresql:postgresql:42.7.10")
}

schemaReporter {
    jdbc {
        driverClass = "org.postgresql.Driver"
    }
    database {
        url = "jdbc:postgresql://localhost:5432/mydb"
        user = "postgres"
        password = "postgres"
        includes = ".*"
        excludes = "flyway_schema_history"
        inputSchema = "public"
    }
    generator {
        // Available formats: pdf, docx, excel, html
        // Or use a fully qualified class name implementing the Reportable interface
        reporterClass = "pdf"
        outputDirectory = layout.buildDirectory.dir("reports/schema").get().asFile.absolutePath
    }
}
```

### Run the Gradle task

```sh
./gradlew generateSchemeReport
```

For more details on using the Scheme Reporter Gradle Plugin, refer to the [Scheme Reporter Gradle Plugin README](https://github.com/tinywind/SCHEME-REPORTER/blob/main/scheme-reporter-gradle-plugin/README.md).

## Maven

Add the following configuration to your `pom.xml` file:

```xml
<build>
    <plugins>
        <plugin>
            <groupId>org.tinywind</groupId>
            <artifactId>scheme-reporter-maven</artifactId>
            <version>2.0.2</version>
            <executions>
                <execution>
                    <phase>none</phase>
                </execution>
            </executions>
            <configuration>
                <jdbc>
                    <driverClass>org.postgresql.Driver</driverClass>
                </jdbc>
                <database>
                    <url>jdbc:postgresql://localhost:5432/mydb</url>
                    <user>postgres</user>
                    <password>postgres</password>
                    <includes>.*</includes>
                    <excludes>flyway_schema_history</excludes>
                    <inputSchema>public</inputSchema>
                </database>
                <generator>
                    <!-- Available formats: html, pdf, excel, docx -->
                    <!-- Or use a fully qualified class name implementing the Reportable interface -->
                    <reporterClass>pdf</reporterClass>
                    <!-- Thymeleaf template file for HTML reporter class. If not set, the default template will be used. -->
                    <template>./asset/template.html</template>
                    <outputDirectory>doc</outputDirectory>
                </generator>
            </configuration>
            <dependencies>
                <dependency>
                    <groupId>org.postgresql</groupId>
                    <artifactId>postgresql</artifactId>
                    <version>42.7.10</version>
                </dependency>
            </dependencies>
        </plugin>
    </plugins>
</build>
```

### Run the Maven goal

```sh
mvn org.tinywind:scheme-reporter-maven:2.0.2:generate
```

## Output samples

- [HTML Report](https://raw.githubusercontent.com/tinywind/SCHEME-REPORTER/main/sample-output.html)
- [PDF Report](https://raw.githubusercontent.com/tinywind/SCHEME-REPORTER/main/sample-output.pdf)
- [Excel Report](https://raw.githubusercontent.com/tinywind/SCHEME-REPORTER/main/sample-output.xlsx)
- [DOCX Report](https://raw.githubusercontent.com/tinywind/SCHEME-REPORTER/main/sample-output.docx)

## License

Scheme Reporter source code is licensed under the [Apache License, Version 2.0](LICENSE.txt).

The PDF reporter uses iText, which is available under the AGPL v3 or later or a commercial license. The standalone JAR includes iText. See [iText licensing terms](https://github.com/itext/itext-java/blob/9.8.1/LICENSE.md).

The PDF reporter embeds NanumMyeongjo. The core and standalone distribution JARs include the font and its [SIL Open Font License, Version 1.1](scheme-reporter/src/main/resources/asset/font/OFL.txt).

For jOOQ's database and edition terms, see [jOOQ licensing](https://www.jooq.org/legal/licensing).

## Verification

Verification is split into a fast push gate and a full integration/compatibility suite:

- Fast push gate (compiles all Maven and Gradle modules and runs fast unit + serialization-guard tests, capped at `MAVEN_THREADS=2` and `GRADLE_MAX_WORKERS=2`):
  ```sh
  make verify-push
  ```
- Full verification (`make verify` is an alias): runs the Maven unit (`*Test`) and Failsafe integration (`*IT`) suites, assembles the standalone distribution once, runs the full Gradle plugin unit + TestKit consumer compatibility suite, checks packaged JAR contents, and verifies the Gradle wrapper serialization-filter guard:
  ```sh
  make verify-full
  ```

Direct build-tool equivalents:

- Fast Maven unit tests only: `mvn -B -ntp -T 2 -DskipITs -Dgpg.skip=true install`
- Full Maven unit + integration tests: `mvn -B -ntp -T 2 -Dgpg.skip=true verify`
- Fast Gradle plugin unit tests only: `(cd scheme-reporter-gradle-plugin && ./gradlew --max-workers=2 unitTest)`
- Full Gradle plugin tests: `(cd scheme-reporter-gradle-plugin && ./gradlew --max-workers=2 test)`

In GitHub Actions (`.github/workflows/dependency-compatibility.yml`), `pull_request` and `push` to `main` run the fast `verify-push` job (`make verify-push`), while `schedule` and manual `workflow_dispatch` run the full `linux-contracts` (Java 21/25) and `windows-serialization-guard` suites.

## Contributing

Open an issue to report a problem or propose a change, or submit a pull request.
