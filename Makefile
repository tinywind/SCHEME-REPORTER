SHELL := /usr/bin/env bash
.SHELLFLAGS := -euo pipefail -c

MAVEN_THREADS ?= 2
GRADLE_MAX_WORKERS ?= 2

MVN ?= $(shell if [ -x ./mvnw ]; then printf '%s' ./mvnw; elif command -v mvn >/dev/null 2>&1; then command -v mvn; elif [ -n "$${MAVEN_HOME:-}" ] && [ -x "$$MAVEN_HOME/bin/mvn" ]; then printf '%s' "$$MAVEN_HOME/bin/mvn"; elif [ -d "$$HOME/.m2/wrapper/dists" ]; then find "$$HOME/.m2/wrapper/dists" -maxdepth 4 -type f -path '*/apache-maven-3.*/bin/mvn' -perm -100 2>/dev/null | LC_ALL=C sort -V | tail -n 1; fi)
JDK21_HOME ?= $(shell for candidate in "$${JAVA_HOME:-}" "$$HOME"/.sdkman/candidates/java/21* /usr/lib/jvm/java-21* /usr/lib/jvm/temurin-21* /Library/Java/JavaVirtualMachines/*21*/Contents/Home; do if [ -n "$$candidate" ] && [ -x "$$candidate/bin/java" ] && "$$candidate/bin/java" -version 2>&1 | grep -Eq 'version "21(\.|")'; then printf '%s' "$$candidate"; break; fi; done)

GRADLE_ENV := $(if $(JDK21_HOME),JAVA_HOME="$(JDK21_HOME)",)

.PHONY: verify-push verify-full verify

verify-push:
	@test -n "$(MVN)" || { echo "Maven 3.10+ (mvn) was not found on PATH, MAVEN_HOME, or ~/.m2/wrapper/dists." >&2; exit 1; }
	"$(MVN)" -B -ntp -T $(MAVEN_THREADS) -DskipITs -Dgpg.skip=true install
	cd scheme-reporter-gradle-plugin && $(GRADLE_ENV) ./gradlew --max-workers=$(GRADLE_MAX_WORKERS) unitTest

verify-full:
	@test -n "$(MVN)" || { echo "Maven 3.10+ (mvn) was not found on PATH, MAVEN_HOME, or ~/.m2/wrapper/dists." >&2; exit 1; }
	"$(MVN)" -B -ntp -T $(MAVEN_THREADS) -Dgpg.skip=true install
	"$(MVN)" -B -ntp -f scheme-reporter-standalone/pom.xml -DskipTests package assembly:single
	cd scheme-reporter-gradle-plugin && $(GRADLE_ENV) ./gradlew --max-workers=$(GRADLE_MAX_WORKERS) jar test
	python3 .github/scripts/check-package-contents.py
	$(GRADLE_ENV) python3 .github/scripts/check-wrapper-environment.py scheme-reporter-gradle-plugin

verify: verify-full
