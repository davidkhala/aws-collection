# Agent Instructions: `java/spring`

## Version Iteration

The project version is `version` in [`gradle.properties`](gradle.properties) (`MAJOR.MINOR.PATCH`).

When bumping the version for a new iteration, do **not** increment `minor` directly. Increment `patch` one step at a time from `0` to `9`. Only when `patch` would carry over to `10` does `minor` increase by 1, with `patch` reset to `0`.

| Current | Next |
|---|---|
| `0.3.0` | `0.3.1` |
| `0.3.9` | `0.4.0` |


Never produce a `patch` value of `10` or greater (for example `0.3.10`).

When the version changes, keep every place that mentions the current version in sync, including the `java-spring-v*` tag example in [`README.md`](README.md).
