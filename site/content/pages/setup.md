---
title: "Setup: Before the Start"
eyebrow: Before Day 1
summary: Install JDK 25 and an IDE (IntelliJ IDEA or VS Code with Kotlin by JetBrains), clone the course, and build everything once. About 30 minutes, best done the day before.
---

Every stage runs on your own machine, so the one thing that can cost you a morning is a missing JDK or a blocked download. Do this page the day before the course. If every step ends the way it says, you're ready to roll.

> [!IMPORTANT]
> Do [step 4](#4-build-everything-once) on a good network before Day 1. It downloads the Kotlin compiler and every library the week needs (coroutines, Ktor, serialization), so slow class Wi-Fi can't hold you up.

## Your kit

| Tool | Version | Needed for |
|---|---|---|
| **JDK 25** (Eclipse Temurin) | 25.0.x | Running Gradle and your IDE |
| **Git** | any recent | Cloning the course |
| **IntelliJ IDEA** (free), *or* **VS Code** with **Kotlin by JetBrains** | current | Editing and running the stages |

You don't install Kotlin or Gradle yourself. Every project folder has the **Gradle Wrapper** (`gradlew`), which downloads Gradle 9.9.4 and the Kotlin 2.5.0 compiler the first time it runs, and builds with JDK 25. If JDK 25 isn't on your machine, Gradle downloads one for the build.

## 1. Install JDK 25

**macOS (Homebrew):**

```console
$ brew install --cask temurin@25
```

**Windows:** run `winget install EclipseAdoptium.Temurin.25.JDK`, or use the MSI from `adoptium.net` and tick **Set JAVA_HOME** in the installer.

**Linux:** install Temurin 25 from your package manager (Adoptium publishes `apt` and `yum` repositories at `adoptium.net/installation/linux`), or with SDKMAN: run `sdk list java`, then `sdk install java` with the newest `25.*-tem` version it lists.

Check that your terminal finds it:

```console
$ java -version
openjdk version "25.0.5.1" 2026-11-17 LTS
OpenJDK Runtime Environment Temurin-25.0.5.1+2 (build 25.0.5.1+2-LTS)
OpenJDK 64-Bit Server VM Temurin-25.0.5.1+2 (build 25.0.5.1+2-LTS, mixed mode, sharing)
```

Any 25.0.x is fine. An older JDK 17 or 21 still works, because Gradle only needs 17 or newer to start and fetches JDK 25 for the build, but your IDE is happier with 25.

## 2. Install your IDE

Pick one. Every stage gives the steps for both.

**IntelliJ IDEA:** download it from `jetbrains.com/idea`. Since version 2025.3 there's one IntelliJ IDEA, free for commercial use, and Kotlin is fully supported in the free tier. If it offers a trial of the paid Ultimate features, you can decline: the course doesn't use them.

**VS Code:** install VS Code, then the extension **Kotlin by JetBrains** (`JetBrains.kotlin-server`) from the Extensions view, or from a terminal:

```console
$ code --install-extension JetBrains.kotlin-server
```

It's free and official, and it's still **Alpha**: completion, errors, quick fixes, navigation, rename, formatting and inlay hints work well; a few IntelliJ features (such as the Java-to-Kotlin converter) aren't there yet, and the stages say when that matters. The extension is large (about 1 GB once installed) because it includes its own language server. Each project folder also recommends it, so VS Code offers to install it when you open one.

The first time it starts, the extension opens a **Kotlin by JetBrains** tab that asks for your region and then a few more choices. Its language server (completion, errors, navigation) only starts once you've answered them, so do this before Day 1. Until then, the **Kotlin** item in the status bar is crossed out.

![The Kotlin by JetBrains welcome tab in VS Code, asking for your region before the language server starts](/assets/img/screenshots/vscode-kotlin-welcome.png)

## 3. Clone the course and run the pre-race check

```console
$ git clone {{repo-url}}.git
$ cd {{repo-name}}
$ scripts/preflight.sh
🚴 Kotlin Grand Tour · pre-race check
  ✅ java 25
  ✅ git
  ✅ Gradle 9.9.4 (wrapper)
  ✅ IntelliJ IDEA

🟢 Ready to roll.
```

On a VS Code machine, the last check reads `VS Code + Kotlin by JetBrains`. A 🟡 line is a warning with a fix next to it; a ❌ line must be fixed before Stage 1. On Windows, run the script from Git Bash, or skip it and do step 4, which checks the same things.

## 4. Build everything once

Run the finished capstone's tests. This downloads everything the week uses, compiles it and runs all 90 tests:

```console
$ cd checkpoints/99-queen-stage
$ ./gradlew -q test
✅ 90 tests passed
```

The first run takes a few minutes; later builds take seconds. Every project folder shares the same downloads (in `~/.gradle`), so the other folders build quickly after this.

> [!NOTE]
> **Windows:** type `gradlew.bat` instead of `./gradlew` in every command of the course (for example `gradlew.bat -q test`). In PowerShell, `.\gradlew.bat`. Everything else is the same.

## 5. Open a project in your IDE

Each folder (`starter/`, `checkpoints/01-prologue/`, …) is its own Gradle project: open the **folder** the stage names, not the repository root.

- **IntelliJ IDEA:** {{menu:File > Open…}} and pick the `starter` folder. IntelliJ asks whether to trust it: tick **Trust all projects in 'kotlin-grand-tour' folder** (so the other stages open without asking), then **Trust Project**. IntelliJ reads `build.gradle.kts` and indexes the code; wait for the progress bar at the bottom to finish. Open `src/test/kotlin/dev/peloton/RaceTimeTest.kt`: a green run icon appears next to the class.
- **VS Code:** {{menu:File > Open Folder…}}, pick the `starter` folder and trust it. Open any `.kt` file to start the Kotlin extension, then wait while it imports the Gradle project (the status bar shows progress). Hover over a function name: you should see its signature.

![IntelliJ IDEA asking whether to trust the starter project, with a checkbox to trust every project in the kotlin-grand-tour folder](/assets/img/screenshots/intellij-trust-project.png)

<!-- screenshot: intellij-open-starter · IntelliJ IDEA with starter/ open, the Project tool window and RaceTimeTest.kt with the green gutter icon -->

<!-- screenshot: vscode-open-starter · VS Code with starter/ open, the Kotlin extension loaded and a hover over formatTime -->

Both IDEs can run the tests, and so can the terminal:

- **IntelliJ IDEA:** click the green run icon next to `class RaceTimeTest`, or press {{key:run-context}} with the cursor in the class.
- **VS Code:** {{menu:Terminal > Run Task…}} › **Peloton: test** (or **Peloton: run**, which asks for the arguments). Both tasks call the Gradle Wrapper in the built-in terminal.
- **Terminal:** `./gradlew -q test` and `./gradlew -q run --args="stage 2"`.

In `starter/` the tests fail on purpose: writing the code that makes them pass is [Stage 1](lesson:clip-in).

## Troubleshooting

**`Gradle requires JVM 17 or later to run. Your build is currently configured to use JVM 11.`** Your terminal finds an old Java. Install JDK 25 (step 1) and make it the default: set `JAVA_HOME` to its folder, or on macOS run `export JAVA_HOME=$(/usr/libexec/java_home -v 25)` (add it to your shell profile to keep it).

**The download stalls or fails behind a company proxy.** Gradle needs to reach `services.gradle.org`, `repo.maven.apache.org` and `plugins.gradle.org`. Put your proxy in `~/.gradle/gradle.properties` (`systemProp.https.proxyHost=…` and `systemProp.https.proxyPort=…`), or ask your instructor for a USB copy of a filled `~/.gradle` folder.

**IntelliJ shows red code after you change `build.gradle.kts` or the version catalog.** Load the Gradle changes: the small Gradle icon that appears in the editor, or {{key:load-gradle}}.

**VS Code shows no completion or no errors.** Check that you've answered the questions on the **Kotlin by JetBrains** tab (the status-bar **Kotlin** item is crossed out until you have). Open a `.kt` file (the extension starts on the first one), wait for the import to finish, then try **IntelliJ: Reload Workspace** from the Command Palette ({{key:vsc-palette}}). **IntelliJ: Clear Caches and Restart Language Server** is the bigger hammer.

**`./gradlew: Permission denied`** on macOS or Linux: run `chmod +x gradlew` once in that folder.
