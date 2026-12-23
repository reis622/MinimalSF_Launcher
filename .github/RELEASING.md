# Releasing

Ordinary commits never release anything. A commit on `contacts-recent-calls` releases only when its first line starts with a fork version. `main` mirrors upstream and never releases.

## Make a release

1. In `app/build.gradle`, set `versionName` to the new version, e.g. `1.3.4-fork.4`, and raise `versionCode`. The translate build adds `-translate` by itself.
2. In `Extended.kt`, check `LATEST_VERSION_CODE` is the newest MinimalSF Extended `versionCode`. It is how the app tells people their plugin is out of date.
3. Commit with the version first and your release notes in the body, then push:

```
v1.3.4-fork.4: Short title of the release

Your release notes, in Markdown.
They appear on the GitHub release exactly as written.

- Added this
- Fixed that
```

That creates the release **v1.3.4-fork.4 - Short title of the release** and its tag, with those notes and two APKs:

- `MinimalSF-v1.3.4-fork.4-lite.apk`
- `MinimalSF-v1.3.4-fork.4-translate.apk`

Each works on every processor type, because the app has no native code.

## What counts as a release commit

| First line | Releases? |
|---|---|
| `v1.3.4-fork.4: Title` or `v1.3.4-fork.4 - Title` | Yes, titled `v1.3.4-fork.4 - Title` |
| `v1.3.4-fork.4` | Yes, titled with just the version |
| `Fix typo`, `Update README` | No |
| `v1.4: Title` | No: without `-fork.N` it is an upstream release commit |
| `v1.3.4-fork.4 fix`, `1.3.4-fork.4: Title` | No: it must start with `v`, then the version, then `:` or ` - ` or nothing |

If you push several commits together, the newest release commit is the one released. Lines like `Co-Authored-By:` are left out of the notes. With no notes, the release just says `Release v1.3.4-fork.4`.

If you merge through a pull request, use a merge or rebase merge. A squash merge replaces the commit's first line, unless you type the version there again.

## When it stops without releasing

The run fails, and no tag or release is created, if:

- the version in the commit doesn't match `versionName`
- `versionCode` isn't higher than the previous release's
- a signing secret is missing
- an APK isn't signed with the same certificate as earlier fork releases

Fix the cause and push a new release commit. If the version already has a tag, the run does nothing, so a version can't be published twice.

## Signing secrets

Set under Settings → Secrets and variables → Actions:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | The keystore, base64 encoded |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias |
| `KEY_PASSWORD` | Key password |

Fork releases so far are signed with the Android debug key of the computer that built them: `~/.android/debug.keystore` (Windows: `%USERPROFILE%\.android\debug.keystore`). Its passwords are `android` and its alias is `androiddebugkey`, unless changed. That exact file is needed: every computer generates its own debug key, and Android refuses an update signed with a different one. Keep a backup, and never commit it.

To use another key, change `EXPECTED_CERT_SHA256` in `.github/workflows/release.yml` too. Everyone then has to uninstall the app before installing the new version.
