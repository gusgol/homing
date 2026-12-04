#!/bin/sh
# CI only: the Google Services plugin needs a google-services.json to compile the dev flavor.
# This placeholder points at a non-existent "demo-" project, so the build cannot talk to real Firebase.
set -eu
target="androidApp/src/dev/google-services.json"
if [ -f "$target" ]; then
  echo "$target already exists; leaving it untouched."
  exit 0
fi
mkdir -p "$(dirname "$target")"
cat > "$target" <<'JSON'
{
  "project_info": {
    "project_number": "000000000000",
    "project_id": "demo-homing",
    "storage_bucket": "demo-homing.appspot.com"
  },
  "client": [
    {
      "client_info": {
        "mobilesdk_app_id": "1:000000000000:android:0000000000000000000000",
        "android_client_info": { "package_name": "com.gusgol.homing.dev" }
      },
      "api_key": [{ "current_key": "placeholder-not-a-real-key" }]
    }
  ],
  "configuration_version": "1"
}
JSON
echo "Wrote placeholder $target"
