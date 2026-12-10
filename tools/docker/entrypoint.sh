#!/usr/bin/env bash
# Runs the command as the owner of the bind-mounted repo (the host user). With /dev/kvm
# (emulator), the user also joins its group. Cache volumes are handed to that user.
set -euo pipefail
uid=$(stat -c %u /app)
gid=$(stat -c %g /app)
if [ "$uid" = 0 ]; then
  echo "entrypoint: /app is owned by root; refusing to run as root (clone the repo as a regular user)" >&2
  exit 1
fi
mkdir -p /cache/gradle /cache/home
chown "$uid:$gid" /cache /cache/gradle /cache/home
groups=(--clear-groups)
[ -e /dev/kvm ] && groups=(--groups="$(stat -c %g /dev/kvm)")
exec setpriv --reuid="$uid" --regid="$gid" "${groups[@]}" -- "$@"
