# Contributing

Use JDK 17, Node 22, and an Android SDK containing platform 36.

```bash
./gradlew validate
```

`validate` is the union of two gates that also run alone:

```bash
./gradlew checkFast        # correctness: what every push runs
./gradlew validateRelease  # shipping: what a tag runs
```

`checkFast` runs the unit tests for both artifacts, the Robolectric/Roborazzi
screenshot comparisons, the design source lock, both generators in `--check`
mode, the public API and raw `0.2.x` ABI dumps, the public-repository hygiene
script, and the 800-line source limit.

`validateRelease` lints and builds both artifacts and the sample, compiles the
deterministic Compose accessibility fixture and the release-like Macrobenchmark,
generates both Maven POMs and checks their version alignment, builds the
R8-minified consumer sample, and builds standalone raw Java/Kotlin and Compose
apps from temporary Maven coordinates on both the oldest and current supported
build toolchains, including the check that the raw dependency graph contains no
Compose. Node 22 is required, because the design generators run as part of the
gate.

The external-consumer matrix is intentionally frozen rather than implied:

| Setup | JDK | Gradle | AGP | Kotlin/Compose plugin |
| --- | --- | --- | --- | --- |
| Oldest supported | 17 | 8.13 | 8.12.0 | 2.3.10 |
| Current | 17 | 9.6.1 | 9.2.1 built-in Kotlin | 2.3.10 |

Both setups compile SDK `minSdk 24` raw Java/Kotlin and ready-made/custom
Compose/View consumers against `compileSdk 36`. The SDK itself uses Compose BOM
`2026.06.00`, Activity Compose `1.13.0`, Lifecycle `2.10.0`, and AndroidX
WebKit `1.16.0`.

The external consumer projects under `consumer-smoke/` are a **separate Gradle
build**, which does not inherit the root build's SDK location. Either export
`ANDROID_HOME`, or create `local.properties` in *both* the root and
`consumer-smoke/`:

```bash
printf 'sdk.dir=%s\n' "$ANDROID_HOME" | tee local.properties consumer-smoke/local.properties
```

Both files are gitignored. Without the second one the gate runs for several
minutes and then fails at `verifyExternalConsumers` with "SDK location not
found", which looks like a build break and is not one. CI has `ANDROID_HOME` set
by the runner image and never needs either file.

The sample's Java/Kotlin source examples compile the default widget, full
branding/part replacement, a custom Compose composition, the ready-made View
host, a pure Android View composition over the headless controller/map, and the
retained raw `0.2.x` view.

When intentionally changing public API, review and refresh the checked-in dumps
with `scripts/verify-public-api.sh --write`; `validate` rejects accidental API
or raw `0.2.x` ABI drift.

The `benchmark` module measures picker start-up on a release-like build. Record
numbers on a physical device:
`./gradlew :benchmark:connectedBenchmarkAndroidTest`. Emulator runs are useful
for functional checks but are not release timing evidence.

Keep public API additions source-compatible where possible. New bridge fields
must decode loss-tolerantly because the native package and the hosted map can be
upgraded independently.

Keep this public repository customer-facing. Do not add plans, handovers,
implementation audits/reviews, cross-platform comparison documents, manual QA
logs, evidence bundles, dated progress reports, or unreferenced screenshots.
Keep public product media in `docs/media/`, and keep regression artifacts only
where automated tests consume them. Run `bash scripts/check-public-repository.sh`
before opening a pull request.
