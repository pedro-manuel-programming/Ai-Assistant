# Lab ripgrep

## Optional patch tool

`native_apply_patch` defaults to preview. Use an absolute logical `workingDirectory`, relative file names, and exact `@@` hunks (not Git diff headers). For example:

```json
{"workingDirectory":"/workspace/demo","dryRun":true,"patch":"*** Begin Patch\n*** Update File: README.md\n@@\n-Old heading\n+New heading\n*** End Patch"}
```

`*** Add File:` takes `+` lines. `*** Delete File:` takes no lines. `*** Move to:` follows `*** Update File:` before any hunks. Parent directories must exist. Limit: 16 operations, 32768 patch characters, 512 KiB per UTF-8 file. Preserve uniform LF or CRLF on updates. No binary files or symlink targets.

To opt in to writes, configure the read-only share below, then select one trusted direct child directory (a single folder name, no separators or `..`). Never select the running service, credentials or a checkout changed concurrently by other processes. The entire backend container will have write access to this child, not just the tool.

```sh
export PATCH_PROJECT=demo
docker compose -f docker-compose.yml -f ripgrep/compose.yml -f ripgrep/patch.compose.yml up -d --build harnness-service
```

The override sets `HARNNESS_RIPGREP_USERS_<id>_PATCHROOT` to the logical subdirectory and mounts only that subdirectory writable. A registered lab rule is still required. Blocked paths require approval for inspection. `dryRun:false` always requires a separate one-time confirmation showing the requested patch. The tool rechecks content, permissions and rules after confirmation. File replacement is atomic per file, not a filesystem transaction. On failure it tries to restore earlier edits; `rollback_failed` requires manual inspection. Process crashes, concurrent external changes, ownership, extended attributes and ACL preservation are not covered. Use a clean, version-controlled working copy.

## Read-only share

The backend runs `rg` locally, not in the browser. By default no account has a filesystem share. Share only a dedicated project directory on the machine running the backend, not a home directory, secrets, system folders or the backend workspace. Only share trusted directories that are not independently modified during searches. Matching text and filenames are sent to the model.

From `Backend/harnness-service`, enable a read-only share for one account (replace both example values):

```sh
export RG_USER_ID=6
export RG_ROOT=/Users/example/Programming
export RG_LOGICAL_ROOT=/workspace
docker compose -f docker-compose.yml -f ripgrep/compose.yml up -d --build harnness-service
```

Use both Compose files for subsequent deployments. `RG_ROOT` is the host directory, while `RG_LOGICAL_ROOT` is the path used by the UI and tools, normally `/workspace`. For multiple users configure separate read-only mounts and `HARNNESS_RIPGREP_USERS_<id>_ROOT` (logical backend path) and `HARNNESS_RIPGREP_USERS_<id>_MOUNT` (mounted backend directory) for each. A remote browser cannot grant the container access to a PC folder.

For native Java development, run `npm ci --prefix ripgrep --force --ignore-scripts` before tests or startup. `--force` installs the pinned macOS, Windows and Linux x64/ARM64 packages together regardless of the current OS. npm checks the lockfile integrity hashes. Set `HARNNESS_RIPGREP_USERS_<id>_ROOT` to a dedicated directory; omit `_MOUNT` when paths match. Docker installs these dependencies during build.

Register each lab path through `POST /users/{userId}/profile-settings/{labId}/paths`, for example `{"path":"/Users/example/Projects/demo","permission":"allowed"}`. A `blocked` rule anywhere above or below the requested path requires explicit approval for that one operation. Denial, timeout or changed rules cancel the search. Register paths without `.` or `..`. Avoid aliases, hard links, nested mounts and symlinks.

Use `native_ripgrep_paths` to list the current lab's rules. `native_ripgrep` accepts one path, an array of patterns and an array of long options. Examples:

```json
{"path":"/Users/example/Projects/demo","patterns":["class\\s+Example"],"options":["--type=java","--line-number","--context=2"]}
```

```json
{"path":"/Users/example/Projects/demo","options":["--files","--glob=*.java"]}
```

Exit codes: 0 matched, 1 no matches, 2 error. A truncated result is partial; narrow the query. Each process is limited to 15 seconds and 64 KiB of combined output. `--replace` only changes displayed text. The tool accepts an allowlist of long options, not arbitrary shell commands. External programs, archive helpers, following links and extra input files are not supported. Use `patterns` instead of `--file` and `--regexp`.

## Command tools (Linux backend)

`native_run_command` runs a fixed read-only argv policy, not a shell interpreter. Example:

```json
{"command":"wc","args":["-l","README.md"],"workingDirectory":"/workspace/AiLab","intent":"Count README lines","aiResponseTimeSeconds":2,"lifetime":"until_complete"}
```

Allowed: `pwd`, `ls` (optionally `-a`, `-l`, `-la`), `git --version`, `sleep 1` through `sleep 3600`, and `cat`, `head`, `tail`, `wc` on one direct regular filename. `wc -l` and `tail -f` are supported. The intent is descriptive, not authorization. Blocked scopes, following logs, timeouts over 120 seconds and `until_app_stops` require one-time approval. Only trusted, stable shares are supported. The process runs in the backend, not a sandbox. Do not enable project scripts, builds or arbitrary commands here.

`until_complete` waits 5 seconds by default, `background` waits zero. Both have an independent `timeoutSeconds` (1-600, default 120). `until_app_stops` has no deadline and waits zero by default. After authorization, `aiResponseTimeSeconds` (0-30) controls only the wait. Use `native_process_status` with `processId` and optional `aiResponseTimeSeconds` to wait again, or `native_process_cancel` to stop. Maximum two running jobs per user, eight overall.

Use `native_process_output` with `processId` while running or `native_get_tool_result` with `resultId` after completion. Select `stream` (`stdout` or `stderr`), `maxCharacters` (2-12000, default 4000), and optional `cursor`. No cursor returns the latest page. Follow `previousCursor` backward or `nextCursor` forward within the same stream. `start` reads from the oldest retained position. `hasMore` describes the requested direction at capture time. Polling after the end returns an empty page until more output arrives.

The RAM cache keeps the latest 262144 UTF-16 units per stream; `historyDropped` indicates overwritten output. On `CURSOR_EXPIRED` restart with `start`. Completed jobs expire one hour after finishing, not after last access. Capacity is 32 jobs including live jobs; least recently used completed jobs may be evicted sooner. Results are local to one backend instance and disappear on restart. Output sent to the model or copied into a chat is outside this cache.
