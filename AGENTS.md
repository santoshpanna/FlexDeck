# AGENTS.md

Instructions for coding agents working in this repository.

**Commit messages here are executed.** On every push to `main`,
`.github/workflows/pipeline.yml` parses the whole history: typed lines are
published word for word on the public changelog, and `release` lines build and
ship software. Write every line with that in mind.

## Permission

- Commit, push, merge or tag only when the user asks for that action.
- Add a `release` line only when the user asks for a release. Never infer one
  from a finished feature or fix. If the user wants a fix shipped and no release
  is mentioned, point out that it will not ship without one and ask.
- Never create a `v*` or `<sdk>-v*` tag by hand. CI tags the release commit.

## Commit messages

```text
Keep scrolling titles moving on the tablet

fix(android): long titles on a key scroll smoothly again instead of standing still
test(android): cover the marquee scroll offset at today's timestamps
```

- **Subject:** plain, imperative, capitalised, no type prefix, no full stop. Say
  what the change does for the user. In a release commit it is the release title.
- **Blank line**, then **one typed line per change**: `type(scope): text`.
- Keep each typed line on **one physical line**, however long. Only that line is
  read; a wrapped continuation is lost.
- No bullets before a typed line. `- fix(desktop): …` is ignored.
- One scope per line. `fix(desktop, android): …` is not recognised; write two lines.
- Only `release` lines take a list.

### Types

| Type | Changelog group |
| --- | --- |
| `feat` | Added |
| `perf` | Improved |
| `fix` | Fixed |
| `sec` | Security |
| `chore`, `ci`, `build`, `test`, `docs`, `refactor` | Not published |

### Scopes

| Scope | Changelog area |
| --- | --- |
| `desktop`, `server`, `agent`, `pairing`, `store`, `actions`, `automation`, `vars`, `expr`, `tunnel` | Desktop |
| `android` | Android |
| `portal`, `editor`, `ui`, `cloud`, `grid`, `face`, `tokens` | Editor |
| `plugin`, `plugins`, `sdk`, `abi`, `host`, `template`, or an official plugin's id (`obs`, `discord`, `spotify`, `streamerbot`, `soundboard`, `weather`) | Plugins |
| `proto`, `protocol`, `deps`, `ci`, `build`, `repo`, `test`, `changelog` | Not published, whatever the type |

A published type with any other scope, or none, lands under General. Pick the
scope of the app the user notices the change in, not the crate you edited. For a
genuinely new scope, add it to `AREAS` in `scripts/changelog/changelog.lib.ts`.

### Writing published lines

`feat`, `fix`, `perf` and `sec` lines are product copy for people who use
FlexDeck. Describe what they will notice; leave out function names, crates and
mechanisms.

- Good: `fix(desktop): a slow plugin no longer holds up key presses`
- Bad: `fix(desktop): move executor dispatch off the plugin mutex`

If users cannot notice the change, use an unpublished type. A fix to something
that has never been released is also not a `fix` line; fold it into the
feature's `feat` line.

## Releases

A release is a line in a commit message on `main`. Do not bump versions in
manifests; CI writes them at build time.

| Line | Ships |
| --- | --- |
| `release: v0.4.0` | Desktop, Android and server |
| `release(desktop): v0.4.1` | Only the apps named: `desktop`, `android`, `server`, or a comma-separated mix |
| `release(js-sdk): v0.2.0` | Only the SDK packages named: `js-sdk`, `create-plugin`, `rust-abi`, `rust-sdk`, `python-sdk`, or a mix |

```text
Start flexdeck with Windows again

fix(desktop): Start with this computer works again; flexdeck now opens at sign-in
release(desktop): v0.1.0-rc.14
```

### Choosing the version

1. Run `git fetch --tags`, then `git tag --list 'v*' --sort=-v:refname` for apps
   or `git tag --list 'js-sdk-v*' --sort=-v:refname` for an SDK. Also check
   unpushed commits for a `release` line.
2. All three apps share one version sequence. If Android shipped `rc.13`, the next
   desktop release is `rc.14`, even if desktop last shipped `rc.12`.
3. Each SDK package has its own sequence.
4. Stay on the current pre-release series (`-rc.N`) unless the user says
   otherwise. If they did not give a version, propose the next one and confirm.

### Choosing what to ship

- Look at every change since the last app release, not only the current one. The
  new release's notes include all of them, so name every app they touch.
- The editor and cloud deploy on any push that changes their code. They need no
  release line for that.
- `create-plugin` is built against `js-sdk`, and `rust-sdk` against `rust-abi`.
  Release the dependency in the same commit, or earlier, if it changed.

### Rules the pipeline enforces

- The line is exactly `release` or `release(<targets>)`, a colon, and
  `vMAJOR.MINOR.PATCH` with an optional suffix. Without the `v`, or with text
  after the version, **it is silently ignored**.
- An unknown target (`portal`, `sdk`), a repeated version, or an app and an SDK
  on one line **fails every pipeline run** from then on, because the whole history
  is parsed each time. Check before pushing.
- One app release line per commit, and one app release per push. Only the first
  line in a commit counts, and only the newest release is built.
- Minor and patch stay below 100 for apps.
- In a release commit, every untyped line becomes the release's public intro
  text. Write one on purpose or leave it out. Use `Fixes: #42`, not `Fixes #42`;
  the form with the colon stays out of the notes.

### When nothing ships

- **The fix has no release line.** Add one in a new commit; do not rewrite `main`.
- **The release commit is empty.** A push that changes no files does not start the
  pipeline. Run **Actions → Pipeline → Run workflow** on `main`.
- **A build failed.** Push the fix, then run the pipeline by hand the same way. It
  retries the newest app release that has no GitHub release, and SDK releases
  that have no tag.

[docs/release.md](docs/release.md) has the full procedure.

## Pull requests

Only what lands on `main` counts. When squash-merging, the PR title becomes the
subject, so write it like one, and make sure the squash message keeps the typed
lines. Check it for stray `release` lines from the branch.

## Check a message before committing

Save the draft to a file outside the repository and run this from the root:

```sh
node --input-type=module -e '
import { readFileSync } from "node:fs";
import * as log from "./scripts/changelog/changelog.lib.ts";
const message = readFileSync(0, "utf8").trim();
console.dir({ entries: log.parseMessage(message), app: log.releaseOf(message), sdks: log.sdkReleasesOf(message), notes: log.releaseNotes(message) }, { depth: null });
' < /path/to/draft.txt
```

Check that every intended entry is listed, none has an `unknownScope`, and `app`
and `sdks` are empty unless this is a release.

## Checks

CI does not run on pushes or pull requests (`ci.yml` is manual). The release pipeline
tests only the portal and SDK packages it publishes. Run the checks for what you changed:

| Changed | Run |
| --- | --- |
| TypeScript | `pnpm verify:node` |
| Rust | `pnpm verify:rust` |
| Plugin SDKs, template or host | `pnpm verify:plugins` |
| Android | `pnpm verify:android` (needs JDK 17 and `ANDROID_HOME`) |
| `scripts/changelog/` | `pnpm test:changelog` |

## Generated files

Do not edit these by hand:

- `CHANGELOG.md` and `apps/portal/src/modules/changelog/releases.json`: CI
  regenerates and commits them. Leave them out of your commits.
- `contract/fixtures/**/*.expected.json`: change the source, then run the matching
  `gen:*` script from `package.json`.
- App icons and favicons: edit `packages/ui/src/brand/mark.ts`, then run
  `pnpm brand:icons`.

## Project rules

- No accounts or sign-in.
- Live state is pushed over WebSockets, never polled.
- The plugin kits are MIT and the rest is AGPL-3.0. Never move AGPL code into an
  MIT folder or make a kit depend on it.
- Official plugins live in
  [FlexDeck-Plugins](https://github.com/Questory-Labs/FlexDeck-Plugins), which has
  its own release process.

See [CONTRIBUTING.md](CONTRIBUTING.md), [docs/development.md](docs/development.md)
and [docs/architecture.md](docs/architecture.md) for the rest.
