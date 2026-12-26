#!/usr/bin/env bash
set -euo pipefail

script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd -- "$script_dir/.." && pwd)"
resource_dir="$repo_root/backend/krikbuzz-live/src/main/resources"

property_file="$resource_dir/application.properties"
local_property_file="$resource_dir/application-local.properties"
prod_property_file="$resource_dir/application-prod.properties"
env_file="$repo_root/.env"
fill_empty=false
overwrite=false
what_if=false

usage() {
  printf '%s\n' \
    "Usage: $0 [--what-if] [--fill-empty] [--overwrite]" \
    "       [--properties PATH] [--local-properties PATH] [--prod-properties PATH] [--env-file PATH]"
}

while (($#)); do
  case "$1" in
    --what-if) what_if=true ;;
    --fill-empty) fill_empty=true ;;
    --overwrite) overwrite=true ;;
    --properties) shift; property_file="${1:?Missing path for --properties}" ;;
    --local-properties) shift; local_property_file="${1:?Missing path for --local-properties}" ;;
    --prod-properties) shift; prod_property_file="${1:?Missing path for --prod-properties}" ;;
    --env-file) shift; env_file="${1:?Missing path for --env-file}" ;;
    --help|-h) usage; exit 0 ;;
    *) printf 'Unknown option: %s\n' "$1" >&2; usage >&2; exit 2 ;;
  esac
  shift
done

for path in "$property_file" "$local_property_file" "$prod_property_file"; do
  if [[ ! -f "$path" ]]; then
    printf 'Properties file not found: %s\n' "$path" >&2
    exit 1
  fi
done

declare -A property_values=()
declare -A source_aliases=()
declare -A prod_aliases=()
declare -a property_order=()
placeholder_re='\$\{([A-Za-z_][A-Za-z0-9_]*)(:([^}]*))?\}'

read_properties() {
  local path="$1"
  local line key value resolved first_alias full replacement
  while IFS= read -r line || [[ -n "$line" ]]; do
    [[ "$line" =~ ^[[:space:]]*[#!] ]] && continue
    [[ "$line" =~ ^[[:space:]]*$ ]] && continue
    if [[ "$line" == *"="* ]]; then
      key="${line%%=*}"
      value="${line#*=}"
    elif [[ "$line" == *":"* ]]; then
      key="${line%%:*}"
      value="${line#*:}"
    else
      continue
    fi
    key="$(printf '%s' "$key" | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//')"
    value="$(printf '%s' "$value" | sed -e 's/^[[:space:]]*//')"
    [[ "$key" == "spring.profiles.active" ]] && continue
    [[ -n "$key" ]] || continue

    resolved="$value"
    first_alias=""
    while [[ "$resolved" =~ $placeholder_re ]]; do
      full="${BASH_REMATCH[0]}"
      [[ -n "$first_alias" ]] || first_alias="${BASH_REMATCH[1]}"
      replacement="${BASH_REMATCH[3]-}"
      resolved="${resolved//"$full"/"$replacement"}"
    done
    if [[ -z "${property_values[$key]+present}" ]]; then property_order+=("$key"); fi
    property_values["$key"]="$resolved"
    source_aliases["$key"]="$first_alias"
  done < "$path"
}

read_properties "$property_file"
read_properties "$local_property_file"

while IFS= read -r line || [[ -n "$line" ]]; do
  [[ "$line" =~ ^[[:space:]]*[#!] ]] && continue
  [[ "$line" =~ ^[[:space:]]*$ ]] && continue
  if [[ "$line" == *"="* ]]; then
    key="${line%%=*}"
    value="${line#*=}"
  elif [[ "$line" == *":"* ]]; then
    key="${line%%:*}"
    value="${line#*:}"
  else
    continue
  fi
  key="$(printf '%s' "$key" | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//')"
  [[ "$key" == "spring.profiles.active" ]] && continue
  if [[ "$value" =~ $placeholder_re ]]; then
    prod_aliases["$key"]="${BASH_REMATCH[1]}"
  fi
done < "$prod_property_file"

declare -A generated=()
declare -a generated_names=()
for key in "${property_order[@]}"; do
  environment_name="${prod_aliases[$key]-}"
  [[ -n "$environment_name" ]] || environment_name="${source_aliases[$key]-}"
  if [[ -z "$environment_name" ]]; then
    environment_name="$(printf '%s' "$key" | sed -e 's/-//g' -e 's/\./_/g' -e 's/[^[:alnum:]_]/_/g' | tr '[:lower:]' '[:upper:]')"
  fi
  if [[ -z "${generated[$environment_name]+present}" ]]; then generated_names+=("$environment_name"); fi
  generated["$environment_name"]="${property_values[$key]}"
done

declare -a env_lines=()
declare -A line_indexes=()
if [[ -f "$env_file" ]]; then
  while IFS= read -r line || [[ -n "$line" ]]; do
    env_lines+=("$line")
    if [[ "$line" =~ ^[[:space:]]*(export[[:space:]]+)?([A-Za-z_][A-Za-z0-9_]*)[[:space:]]*= ]]; then
      line_indexes["${BASH_REMATCH[2]}"]=$((${#env_lines[@]} - 1))
    fi
  done < "$env_file"
fi

changed_names=()
for name in "${generated_names[@]}"; do
  value="${generated[$name]}"
  escaped_value="${value//\'/\\\'}"
  new_line="$name='$escaped_value'"
  if [[ -n "${line_indexes[$name]+present}" ]]; then
    index="${line_indexes[$name]}"
    existing_value="${env_lines[$index]#*=}"
    existing_value="$(printf '%s' "$existing_value" | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//')"
    if [[ "$overwrite" == true || ( "$fill_empty" == true && ( -z "$existing_value" || "$existing_value" == "''" || "$existing_value" == '""' ) ) ]]; then
      env_lines[$index]="$new_line"
      changed_names+=("$name")
    fi
  else
    line_indexes["$name"]="${#env_lines[@]}"
    env_lines+=("$new_line")
    changed_names+=("$name")
  fi
done

if ((${#changed_names[@]} == 0)); then
  printf '%s\n' "No environment variables needed changes."
  exit 0
fi

if [[ "$what_if" == true ]]; then
  printf 'Would update %d environment variables: %s\n' "${#changed_names[@]}" "$(IFS=', '; echo "${changed_names[*]}")"
else
  printf 'Updating %d environment variables: %s\n' "${#changed_names[@]}" "$(IFS=', '; echo "${changed_names[*]}")"
  temp_file="$(mktemp "${env_file}.tmp.XXXXXX")"
  trap 'rm -f "$temp_file"' EXIT
  printf '%s\n' "${env_lines[@]}" > "$temp_file"
  mv "$temp_file" "$env_file"
  trap - EXIT
  printf '%s\n' "Environment file updated."
fi
