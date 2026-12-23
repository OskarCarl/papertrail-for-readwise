#!/usr/bin/env bash
# host-adb-bridge.sh — run on the HOST, not inside the devcontainer.
#
# Forwards the single host adb server (127.0.0.1:5037) to the IPv4 gateway
# address of every local Docker bridge network, so the devcontainer's adb
# client can reach it via ADB_SERVER_SOCKET=tcp:host.docker.internal:5037
# (host.docker.internal resolves to the container network's gateway).
#
# Only Docker bridge interfaces are bound: adb is never exposed on the LAN or
# other host interfaces, and no second adb server is started anywhere.
#
# Usage:
#   scripts/host-adb-bridge.sh            start forwarders (idempotent)
#   scripts/host-adb-bridge.sh --status   list forwarders started by this script
#   scripts/host-adb-bridge.sh --stop     stop them
#
# Run it AFTER the devcontainer has been started at least once: Docker only
# brings a bridge interface up when the first container attaches to it.
# Re-run after starting a container on a new network; existing forwarders are
# left alone.
set -euo pipefail

ADB_PORT="${ADB_PORT:-5037}"
STATE_DIR="${XDG_STATE_HOME:-$HOME/.local/state}/papertrail/adb-bridge"
LOG_FILE="$STATE_DIR/socat.log"

cmd="${1:-start}"

mkdir -p "$STATE_DIR"

bridge_gateways() {
  local net
  while IFS= read -r net; do
    docker network inspect "$net" \
      --format '{{range .IPAM.Config}}{{println .Gateway}}{{end}}' 2>/dev/null
  done < <(docker network ls --filter driver=bridge --format '{{.Name}}')
}

# Print IPv4 addresses currently assigned to host interfaces.
host_ipv4_addresses() {
  ip -4 -o addr show | awk '{print $4}' | cut -d/ -f1
}

is_listening() { # <address>
  ss -tlnH "sport = :$ADB_PORT" 2>/dev/null | awk '{print $4}' \
    | grep -qF "$1:$ADB_PORT"
}

start_one() { # <gateway>
  local gw="$1" pid_file="$STATE_DIR/$1.pid"

  if [[ -f "$pid_file" ]] && kill -0 "$(cat "$pid_file")" 2>/dev/null; then
    echo "ok:      $gw:$ADB_PORT already forwarded (pid $(cat "$pid_file"))"
    return 0
  fi
  if is_listening "$gw"; then
    echo "warn:    $gw:$ADB_PORT is already in use by another process; skipping" >&2
    return 0
  fi
  if ! host_ipv4_addresses | grep -qx "$gw"; then
    echo "warn:    $gw is not up on the host; start the devcontainer first," >&2
    echo "         then re-run this script (bridge interfaces come up with" >&2
    echo "         the first container attached to the network)." >&2
    return 0
  fi

  # Fully detach (new session) so the forwarder survives the invoking
  # terminal/session ending; fall back to nohup if setsid is unavailable.
  if command -v setsid >/dev/null; then
    setsid socat "TCP-LISTEN:${ADB_PORT},bind=${gw},fork,reuseaddr" \
      "TCP:127.0.0.1:${ADB_PORT}" </dev/null >>"$LOG_FILE" 2>&1 &
  else
    nohup socat "TCP-LISTEN:${ADB_PORT},bind=${gw},fork,reuseaddr" \
      "TCP:127.0.0.1:${ADB_PORT}" >>"$LOG_FILE" 2>&1 &
  fi
  local pid=$!
  sleep 0.5
  if ! kill -0 "$pid" 2>/dev/null; then
    echo "warn:    socat for $gw exited immediately; see $LOG_FILE" >&2
    return 0
  fi
  echo "$pid" > "$pid_file"
  echo "start:   $gw:$ADB_PORT -> 127.0.0.1:$ADB_PORT (pid $pid)"
}

case "$cmd" in
  start)
    if ! command -v socat >/dev/null; then
      echo "error: socat is not installed on the host." >&2
      exit 1
    fi
    if ! adb start-server >/dev/null 2>&1; then
      echo "error: could not start the host adb server (is adb on PATH?)." >&2
      exit 1
    fi
    found=0
    while IFS= read -r gw; do
      [[ "$gw" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]] || continue
      found=1
      start_one "$gw"
    done < <(bridge_gateways | sort -u)
    [[ "$found" == 1 ]] || echo "warn: no Docker bridge networks found." >&2
    ;;
  --status)
    for pid_file in "$STATE_DIR"/*.pid; do
      [[ -e "$pid_file" ]] || { echo "no forwarders running."; break; }
      pid="$(cat "$pid_file")"
      if kill -0 "$pid" 2>/dev/null; then
        echo "$(basename "$pid_file" .pid):$ADB_PORT (pid $pid, running)"
      else
        echo "$(basename "$pid_file" .pid):$ADB_PORT (pid $pid, DEAD)"
      fi
    done
    ;;
  --stop)
    for pid_file in "$STATE_DIR"/*.pid; do
      [[ -e "$pid_file" ]] || continue
      pid="$(cat "$pid_file")"
      if kill -0 "$pid" 2>/dev/null; then
        kill "$pid" && echo "stopped: $(basename "$pid_file" .pid):$ADB_PORT (pid $pid)"
      fi
      rm -f "$pid_file"
    done
    ;;
  *)
    echo "usage: $0 [--status|--stop]" >&2
    exit 2
    ;;
esac
