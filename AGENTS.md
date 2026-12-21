# AGENTS.md

Tidemark (based on gahingwoo/claude-usage-companion, MIT): Android phone app (`:app`) + Wear OS app (`:wear`), Kotlin, Gradle 8.13, JDK 17. See `README.md` for the product.

## Build (Windows)

- Use `gradlew.bat` (via `cmd /c`), not `./gradlew`: the latter fails with "not a valid Win32 application" from bash.
- Day-to-day: `gradlew.bat :app:assembleDebug` or `:wear:assembleDebug`. One module at a time.
- Release (`assembleRelease`) runs R8 and is the heaviest task (~80% CPU). Run `:app` and `:wear` separately, only when a release is actually needed.
- To prove a Kotlin change compiles: `gradlew.bat :app:compileDebugKotlin :wear:compileDebugKotlin --rerun-tasks`. Without `--rerun-tasks` an UP-TO-DATE result proves nothing.

## Memory and CPU

Two JVMs stay alive after a build: the Gradle daemon (~3 GB resident, `-Xmx2048m`) and the Kotlin compile daemon (~1.2 GB, capped by `kotlin.daemon.jvmargs=-Xmx1024m`). Both appear in Task Manager as "OpenJDK Platform binary".

- Settings live in `gradle.properties`: `org.gradle.jvmargs`, `kotlin.daemon.jvmargs`, `org.gradle.caching=true`.
- If Kotlin compilation hits `OutOfMemoryError`, raise `kotlin.daemon.jvmargs` to `-Xmx1536m`. Do not raise the Gradle heap first.
- Free memory when idle: `gradlew.bat --stop`.
- NEVER run `--stop` or kill `java.exe` while a build is running; check first:
  `powershell -NoProfile -Command 'Get-CimInstance Win32_Process | Where-Object Name -eq java.exe | Select-Object ProcessId,ParentProcessId,CommandLine | Format-List'`
  A `GradleWrapperMain` process means a build is active.
- Do not run several Gradle invocations in parallel; they contend for the same daemons.
- Not enabled: configuration cache (plugin compatibility untested) and `kotlin.compiler.execution.strategy=in-process`.

## Layout

- `app/`: phone UI (`MainActivity.kt`, `PhoneUi.kt`), home-screen widget (`usage_widget*`).
- `wear/`: watch UI, Tile (`UsageTileService.kt`), complications (`UsageComplicationServices.kt`).
- Phone-to-watch sync uses the Data Layer; a new DataItem path needs both modules updated.
- `docs/images/`: README assets.
- `docs/`: landing page (GitHub Pages) and `BRAND.md`.

## Conventions

- Follow the existing Kotlin style in each module; no new dependencies for small helpers.
- `local.properties`, `build/`, `.gradle/`, `.kotlin/` are local state: never commit them.
