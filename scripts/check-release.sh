#!/usr/bin/env bash
# Builds the Play release bundle and checks it and everything submitted with it.
# Needs the upload key: keystore.properties, or the ANDROID_KEYSTORE_* variables.
set -euo pipefail
cd "$(dirname "$0")/.."

fail() { echo "FAIL: $*" >&2; exit 1; }

./gradlew bundleRelease
aab=app/build/outputs/bundle/release/app-release.aab
[[ -f $aab ]] || fail "no bundle at $aab"
jarsigner -verify "$aab" | grep -q '^jar verified' || fail "the bundle is not signed"
keytool -printcert -jarfile "$aab" | grep -E 'Owner:|SHA256:'

# Sign-in looks its client id up by name, which resource shrinking cannot see.
if [[ -f app/google-services.json ]]; then
    unzip -p "$aab" base/resources.pb | grep -aq default_web_client_id ||
        fail "the bundle has no Google sign-in client id"
else
    echo "NOT READY TO SUBMIT: no app/google-services.json, so this bundle cannot sign in." >&2
fi

listing=store-listing
for file in title.txt:30 short-description.txt:80 full-description.txt:4000; do
    path=$listing/${file%:*}
    [[ -s $path ]] || fail "missing $path"
    length=$(( $(wc -m <"$path") - 1 ))
    (( length <= ${file#*:} )) || fail "$path is $length characters, over ${file#*:}"
done

size() { file -b "$1" | grep -oE '[0-9]+ x [0-9]+' | head -1 | tr -d ' '; }
[[ $(size $listing/icon.png) == 512x512 ]] || fail "$listing/icon.png must be 512x512"
[[ $(size $listing/feature-graphic.png) == 1024x500 ]] || fail "$listing/feature-graphic.png must be 1024x500"
shots=("$listing"/screenshots/*.png)
[[ -f ${shots[0]} && ${#shots[@]} -ge 2 ]] || fail "at least two screenshots are needed in $listing/screenshots"

for page in docs/privacy.md docs/account/delete.md docs/index.md "$listing/data-safety.md"; do
    [[ -s $page ]] || fail "missing $page"
done

if grep -rn 'CONTACT-ADDRESS' docs "$listing"; then
    echo "NOT READY TO SUBMIT: replace CONTACT-ADDRESS with the public contact address." >&2
fi
echo "OK: $aab"
