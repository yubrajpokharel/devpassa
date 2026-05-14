# Dev Passa IntelliJ Plugin

Dev Passa is an IntelliJ IDEA tool window inspired by the AwesomeDevTools Chrome extension at:

`/Users/s2151621/Desktop/GitTerm/AwesomeDevTools`

It includes:

- Screenshot capture for the IDE window, the screen, or a selected area, with copy/save support.
- JSON format, minify, escape, and unescape tools.
- JWT decoder plus unsigned and HMAC JWT encoder.
- Timestamp parser and formatter with timezone-aware output.

## Run

Open this folder in IntelliJ IDEA and run the Gradle `runIde` task.

From a terminal:

```bash
./gradlew runIde
```

Build the plugin ZIP:

```bash
./gradlew buildPlugin
```
