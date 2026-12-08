# Continuous integration and releases

Every build and test of this fork runs on GitHub Actions. The workflows live in
`.github/workflows/` and need no local Android SDK.

## Workflows

### `android-ci.yml` — every push and pull request

| Job | What it proves | Command |
|---|---|---|
| **JVM unit tests** | the policy/engine Kotlin tests compile and pass | `./gradlew testReleaseUnitTest` |
| **APK builds** | the debug and release APKs assemble with the checked-in engine assets | `./gradlew assembleDebug assembleRelease` |
| **Native engine host tests** | the v3d reference renderer matches the original core, binder guard decisions hold, and the archive library passes its host suite | `tests/fuzz`, `tests/diff`, `tests/binderguard_test.c`, `native/archive/tests/run.sh` |

Jobs run in parallel on JDK 21 with Android SDK 36 and Gradle 8.14.2. The Gradle
dependency/build cache is restored by `gradle/actions/setup-gradle`, and
`org.gradle.caching=true` keeps the expensive `packEngines` output reusable
between runs. Test reports and both APKs are uploaded as workflow artifacts
(14 days).

Triggered by pushes to `main`, `feat/**`, `fix/**`, `work/**`, by pull
requests to `main`, and manually through **Actions → Android CI → Run
workflow**.

### `release.yml` — tags and manual runs

A push of a `v*` tag (or a manual run) assembles the release and debug APKs and
publishes them as a GitHub Release.

Release signing is optional and comes from repository secrets:

| Secret | Meaning |
|---|---|
| `KEYSTORE_BASE64` | base64 of the release keystore (`base64 -w0 release.keystore`) |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | key alias |
| `KEY_PASSWORD` | key password |

Without them the release APK is **unsigned**; the debug APK is always installable
with Android's debug key. The release notes say which case applied.

## Running the same checks locally

The project needs JDK 21, Android SDK platform 36 and build-tools 36.0.0:

```sh
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/Android/Sdk
./gradlew --no-daemon \
  "-Dorg.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8" \
  -Pkotlin.compiler.execution.strategy=in-process \
  --max-workers=2 \
  testReleaseUnitTest assembleDebug assembleRelease
```

The native host tests only need a C compiler and Python:

```sh
cd tests
gcc -O2 -ffp-contract=off -DV3D_FAST_VARY=0 -o fuzz fuzz.c -lm && ./fuzz 0 4000
gcc -O2 -ffp-contract=off -o diff diff.c -lm && ./diff 1
gcc -O1 -Wall -o /tmp/binderguard_test binderguard_test.c && /tmp/binderguard_test
cd ..
python3 -m pip install ziglang lz4 zstandard brotli
sh native/archive/tests/run.sh
```

## Artifacts

- `aemulator-plus-apks` — debug + release APKs from the latest CI run.
- `android-test-reports` — JUnit XML and HTML for the unit tests.
- `release-apks-<tag>` — the APKs attached to a release, kept for 30 days as a
  workflow artifact as well.
