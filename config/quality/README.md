# Static analysis set-up (Phase C)

The before / after numbers in `docs/refactoring-report.md` were produced with these tools and settings:

| Tool | Version | Settings |
| --- | --- | --- |
| Checkstyle | 10.21.1 | `config/quality/checkstyle.xml` (method length 30, parameters 5, magic numbers, empty catch, imports, Javadoc on public API, complexity 10) |
| PMD | 7.8.0 | built-in `rulesets/java/quickstart.xml` |
| PMD CPD | 7.8.0 | duplicated code, minimum 60 tokens |
| SpotBugs | 4.8.6 | `-low` (all priorities) on the compiled debug classes; generated `R`, `BuildConfig` and view-binding classes excluded |

Commands (run from the project root after `./gradlew :guest:assembleDebug`):

```
java -jar checkstyle-10.21.1-all.jar -c config/quality/checkstyle.xml core/src/main/java guest/src/main/java staff/src/main/java
pmd check -d core/src/main/java,guest/src/main/java,staff/src/main/java -R rulesets/java/quickstart.xml -f text
pmd cpd -d core/src/main/java,guest/src/main/java,staff/src/main/java --minimum-tokens 60 --language java
spotbugs -textui -low -auxclasspath <sdk>/platforms/android-36/android.jar core/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes guest/build/... staff/build/...
```

Raw reports: `docs/quality/before/` and `docs/quality/after/`.
