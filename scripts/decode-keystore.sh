#!/usr/bin/env bash
# Decodes the release signing keystore from the MORPHO_KEYSTORE_BASE64 secret.
#
# Refuses to continue when any signing secret is missing. An unsigned release
# build looks green in CI but produces an APK that Android will not install over
# the signed one, so the missing secret has to fail the run, not skip it.
set -euo pipefail

out="${1:-${RUNNER_TEMP:-/tmp}/morpho-release.jks}"

missing=0
for name in KEYSTORE_BASE64 MORPHO_KEYSTORE_PASSWORD MORPHO_KEY_ALIAS MORPHO_KEY_PASSWORD; do
  if [ -z "${!name:-}" ]; then
    echo "::error::Signing secret $name is empty; refusing to build an unsigned release."
    missing=1
  fi
done

if [ "$missing" -ne 0 ]; then
  echo "The release APK would be unsigned and could not be installed over the current version. Failing instead." >&2
  exit 1
fi

printf '%s' "$KEYSTORE_BASE64" | base64 -d > "$out"

if [ ! -s "$out" ]; then
  echo "::error::The decoded keystore at $out is empty." >&2
  exit 1
fi

echo "Keystore decoded to $out ($(wc -c < "$out") bytes)."
