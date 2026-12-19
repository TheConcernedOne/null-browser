# Releasing Zen Browser

## Create the release key

With JDK 21 installed, replace the path and alias in this example and run `keytool`.
It prompts for the passwords and certificate details.

```sh
keytool -genkeypair -keystore "path/to/zen-release.jks" -storetype JKS -alias "YOUR_RELEASE_KEY_ALIAS" -keyalg RSA -keysize 4096 -validity 10000
```

Keep a secure backup of the keystore and its credentials. Use the same key for
each release so Android can install updates over existing release builds.

## Configure local signing

Copy [`keystore.properties.example`](../keystore.properties.example) to
`keystore.properties` in the repository root. Set `storeFile` to the keystore
path relative to the root. Use forward slashes in the path, including on Windows.
Fill in `storePassword`, `keyAlias`, and `keyPassword`. Keep this file and the
keystore out of git.

Gradle uses the four `ZEN_*` signing environment variables when set. Otherwise,
it reads `keystore.properties`. If both sources are absent, a local release
uses the debug key and Gradle prints a warning.

## Configure GitHub Actions

In the GitHub repository, go to **Settings → Secrets and variables → Actions**
and create these four repository secrets.

| Secret | Value |
| --- | --- |
| `ZEN_KEYSTORE_BASE64` | Base64-encoded contents of the signing keystore |
| `ZEN_KEYSTORE_PASSWORD` | Keystore password |
| `ZEN_KEY_ALIAS` | Release key alias |
| `ZEN_KEY_PASSWORD` | Release key password |

Encode the keystore as a single line. On Linux, run the following command.

```sh
base64 -w0 path/to/zen-release.jks
```

On Windows, use PowerShell.

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path 'path/to/zen-release.jks').Path))
```

Paste the encoded value into `ZEN_KEYSTORE_BASE64` and keep it private. The
workflow decodes it into a temporary file and supplies `ZEN_KEYSTORE_FILE` to
Gradle. The signing step requires all four repository secrets.

## Cut a release

From the `master` commit you intend to release, create and push an annotated tag.
Replace `vX.Y.Z` with the release version.

```sh
git tag -a vX.Y.Z -m "Zen Browser vX.Y.Z"
git push origin vX.Y.Z
```

The Release workflow publishes `zen-browser-vX.Y.Z.apk` and records its SHA-256
in the release notes. To run the workflow manually for an existing tag, run
`gh workflow run release.yml --ref vX.Y.Z`.

Users with a debug-signed install must uninstall it once before installing the
first release signed with the release key. Android rejects an in-place update
when the signatures differ. Uninstalling removes local app data.
