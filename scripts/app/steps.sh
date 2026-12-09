#!/bin/bash
# Shared by android.sh and ios.sh (the release commands): prints a release as a list of steps, the way the GitHub Actions job log does.
#   step "Title" command args...   runs the command quietly behind a spinner, then prints "✔ Title  12s".
#                                  On failure it prints "✖ Title" and the captured output, and returns the exit status
#                                  (the release scripts run with `set -e`, so a failed step stops the release).
#   ok "Title" / note "text"       a step that needs no command / a dimmed detail line.
# After a step succeeds, STEP_LOG holds its captured output until the next step (used to read a value a step printed).
# WFHUB_VERBOSE=1 prints the output of every step; without a terminal the spinner is skipped.
#
# Logs: warnings that a step prints (Xcode/Swift `warning:`, Kotlin `w:`, Gradle `WARNING`) and the full output of a failed
# step are written to `.log/release-<date>-<time>.log` in the root of the project (`.log/` is in .gitignore), one file per
# release. The step line shows how many warnings it had, and `finish` says where the file is.

if [ -t 1 ]; then
  c_green=$'\033[32m' c_red=$'\033[31m' c_yellow=$'\033[33m' c_dim=$'\033[2m' c_bold=$'\033[1m' c_off=$'\033[0m'
else
  c_green="" c_red="" c_yellow="" c_dim="" c_bold="" c_off=""
fi

STEP_LOG=""
steps_started=$SECONDS
steps_root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && git rev-parse --show-toplevel)"
RELEASE_LOG_FILE=""
release_title=""
warning_total=0
_warning_pattern='warning:|^w: |^WARNING|warning\['

_fmt_time() {
  local s=$1
  if [ "$s" -ge 60 ]; then printf '%dm %02ds' $((s / 60)) $((s % 60)); else printf '%ds' "$s"; fi
}

# Appends a section to this release's log file; the file is made on first use, so a clean release leaves nothing behind.
_log_section() { # <section title> <text>
  if [ -z "$RELEASE_LOG_FILE" ]; then
    mkdir -p "$steps_root/.log"
    RELEASE_LOG_FILE="$steps_root/.log/release-$(date +%Y%m%d-%H%M%S).log"
    printf '%s  %s\n' "${release_title:-Release}" "$(date '+%Y-%m-%d %H:%M:%S')" >"$RELEASE_LOG_FILE"
  fi
  printf '\n== %s\n%s\n' "$1" "$2" >>"$RELEASE_LOG_FILE"
}

_log_path() { printf '%s' "${RELEASE_LOG_FILE#"$steps_root"/}"; }

heading() { release_title="$1"; printf '%s%s%s\n' "$c_bold" "$1" "$c_off"; }
note() { printf '    %s%s%s\n' "$c_dim" "$1" "$c_off"; }
ok() { printf '%s✔%s %s\n' "$c_green" "$c_off" "$1"; }

step() {
  local title="$1" log start pid status=0 frames='⠋⠙⠹⠸⠼⠴⠦⠧⠇⠏' i=0 count suffix=""
  shift
  [ -n "$STEP_LOG" ] && rm -f "$STEP_LOG"
  log="$(mktemp "${TMPDIR:-/tmp}/wfhub-step.XXXXXX")"
  STEP_LOG="$log"
  start=$SECONDS

  "$@" >"$log" 2>&1 &
  pid=$!
  trap 'kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; rm -f "$log"; printf "\r\033[K"; exit 130' INT TERM
  if [ -t 1 ]; then
    while kill -0 "$pid" 2>/dev/null; do
      printf '\r%s%s%s %s %s%s%s' "$c_dim" "${frames:i:1}" "$c_off" "$title" "$c_dim" "$(_fmt_time $((SECONDS - start)))" "$c_off"
      i=$(((i + 1) % ${#frames}))
      sleep 0.1
    done
    printf '\r\033[K'
  fi
  wait "$pid" || status=$?
  trap - INT TERM

  if [ "$status" -eq 0 ]; then
    count="$(grep -cE "$_warning_pattern" "$log" || true)"
    if [ "${count:-0}" -gt 0 ]; then
      _log_section "$title ($count warning(s))" "$(grep -E -A6 "$_warning_pattern" "$log" | grep -v '^--$' || true)"
      warning_total=$((warning_total + count))
      suffix="  ${c_yellow}⚠ $count warning$([ "$count" -eq 1 ] || printf s)${c_off}"
    fi
    printf '%s✔%s %s  %s%s%s%s\n' "$c_green" "$c_off" "$title" "$c_dim" "$(_fmt_time $((SECONDS - start)))" "$c_off" "$suffix"
    if [ -n "${WFHUB_VERBOSE:-}" ]; then sed 's/^/    /' "$log"; fi
    return 0
  fi
  printf '%s✖%s %s%s  %s%s\n' "$c_red" "$c_off" "$c_bold" "$title" "$(_fmt_time $((SECONDS - start)))" "$c_off" >&2
  sed 's/^/    /' "$log" >&2
  _log_section "FAILED: $title (exit $status)" "$(cat "$log")"
  printf '    %sThe release stopped. Full output: %s%s\n' "$c_dim" "$(_log_path)" "$c_off" >&2
  rm -f "$log"
  STEP_LOG=""
  return "$status"
}

finish() { # <message>
  [ -n "$STEP_LOG" ] && rm -f "$STEP_LOG"
  STEP_LOG=""
  printf '\n%s%s%s  %stotal %s%s\n' "$c_green$c_bold" "$1" "$c_off" "$c_dim" "$(_fmt_time $((SECONDS - steps_started)))" "$c_off"
  if [ "$warning_total" -gt 0 ]; then
    note "$warning_total warning$([ "$warning_total" -eq 1 ] || printf s) saved to $(_log_path)"
  fi
}
