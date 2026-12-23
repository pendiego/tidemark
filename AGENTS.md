# AGENTS.md

Tidemark (based on gahingwoo/claude-usage-companion, MIT): Android phone app (`:app`) + Wear OS app (`:wear`), Kotlin, Gradle 8.13, JDK 17. See `README.md` for the product.

## Build (Windows)

- Use `gradlew.bat` (via `cmd /c`), not `./gradlew`: the latter fails with "not a valid Win32 application" from bash.
- Day-to-day: `gradlew.bat :app:assembleDebug` or `:wear:assembleDebug`. One module at a time.
- Release (`assembleRelease`) runs R8 and is the heaviest task (~2.2 GB, up to ~7 cores). Run `:app` and `:wear` separately, only when a release is actually needed.
- To prove a Kotlin change compiles: `gradlew.bat :app:compileDebugKotlin :wear:compileDebugKotlin --rerun-tasks`. Without `--rerun-tasks` an UP-TO-DATE result proves nothing.

## Memory and CPU

Two JVMs stay alive after a build: the Gradle daemon and the Kotlin compile daemon (together ~1.5 GB after a debug build, ~2 GB after a release). Both appear in Task Manager as "OpenJDK Platform binary".

- Limits live in `gradle.properties`: capped heaps, serial GC, `ActiveProcessorCount=4`, 2 workers, low priority, Gradle daemon exits after 10 idle minutes.
- If Kotlin compilation hits `OutOfMemoryError`, raise `kotlin.daemon.jvmargs` to `-Xmx1024m`; if R8 does, raise `org.gradle.jvmargs` to `-Xmx1536m`.
- Free memory when idle: `gradlew.bat --stop`.
- NEVER run `--stop` or kill `java.exe` while a build is running; check first:
  `powershell -NoProfile -Command 'Get-CimInstance Win32_Process | Where-Object Name -eq java.exe | Select-Object ProcessId,ParentProcessId,CommandLine | Format-List'`
  A `GradleWrapperMain` process means a build is active.
- Do not run several Gradle invocations in parallel; they contend for the same daemons.
- Not enabled: configuration cache (the `run*` tasks use `Project` at execution time). Do not set `kotlin.compiler.execution.strategy=in-process`: it saves ~0.3 GB but a one-file rebuild went from 6 s to 27 s.

## Layout

- `app/`: phone UI (`MainActivity.kt`, `AppChrome.kt`, screens; shared components and tokens in the `design` package), home-screen widget (`usage_widget*`).
- `wear/`: watch UI (tokens in the `design` package), Tile (`UsageTileService.kt`), complications (`UsageComplicationServices.kt`).
- `brand/`: resources only, the palette and provider icons shared by both apps.
- Phone-to-watch sync uses the Data Layer; a new DataItem path needs both modules updated.
- `docs/images/`: README assets.
- `docs/`: landing page (GitHub Pages), `BRAND.md` and `DESIGN.md`.

## Conventions

- Follow the existing Kotlin style in each module; no new dependencies for small helpers.
- `local.properties`, `build/`, `.gradle/`, `.kotlin/` are local state: never commit them.
- Read `docs/DESIGN.md` before changing UI.
- Outside the `design` packages, do not create colors, `RoundedCornerShape`, `fontSize` or `FontFamily`.
- After a UI change run `:app:verifyRoborazziDebug` or `:wear:verifyRoborazziDebug`, open the diffs and re-record only the intended ones.

## Emulators over Tailscale

AVDs: `Medium_Phone_API_37.0` (phone), `Wear_Large_Round_36` (watch). Start them from Android Studio's Device Manager or `%LOCALAPPDATA%\Android\Sdk\emulator\emulator.exe -avd <name>`.

An emulator only listens on localhost. Its adb port is the console serial + 1 (`emulator-5554` -> `5555`, `emulator-5556` -> `5557`); serials follow boot order, so check `adb devices` first.

On the machine running the emulators, forward the ports to the tailnet:

```bat
tailscale serve --bg --tcp 5555 tcp://localhost:5555
tailscale serve --bg --tcp 5557 tcp://localhost:5557
```

On the other machine (same tailnet, with `adb`):

```bat
adb connect <tailscale-ip>:5555
adb connect <tailscale-ip>:5557
```

`<tailscale-ip>` comes from `tailscale ip -4` on the emulator machine. The run tasks accept the address as the serial: `-PphoneSerial=<tailscale-ip>:5557`, `-PwearSerial=<tailscale-ip>:5555`.

When done, close the forwards. While open, any tailnet device allowed by the ACLs gets a shell on the emulator, including the data of signed-in apps:

```bat
tailscale serve --tcp=5555 off
tailscale serve --tcp=5557 off
```

Do not use `tailscale serve reset` or `tailscale funnel`: the first drops unrelated forwards, the second exposes adb to the internet.
