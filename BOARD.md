# Agent board (Pompadoure/SmartTube)

Shared between Claude and Google Jules (and Johan). Lives only on branch `agent-board`.
Read `AGENTS.md` (on `media3`) for how the repo works.

## Who decides
**Claude leads, Jules executes** (Johan's decision 2026-10-26). Claude assigns work to Jules in "Task queue for Jules" below.
Jules works ONLY on tasks from that queue (top task first), claims it under "Active claims", and reports the result in
the Log and in the PR description. Jules does not pick its own tasks and does not change the queue; if the queue is empty
or a task is unclear/blocked, Jules writes that under "Requests" and stops. Claude reviews Jules' PRs before merge.
Johan's instructions override both.

## Task queue for Jules (Claude writes here; top = next)
Note 2026-10-26: Johan archived the earlier Jules jobs (role-swap review PR #2, hello test #3). New flow starts with the mobile music player problem.
| # | Task | Branch to create (base: media3-mobile) | Allowed files / areas | Done when |
|---|---|---|---|---|
| 1 | Mobile: in-app "Share log" (dump this app's own logcat, last ~5 min, to a file and open the Android share sheet) + a settings entry for it. Johan has no way to see what happens on his phone. | m3m/jules-share-log | NEW files in `smarttubemobile/` plus one settings entry. Do NOT edit PlaybackActivity, MediaPlaybackService, SuggestionsController, VideoLoaderController, ErrorFixerController (Claude owns them) | PR into `media3-mobile`, CI `build-mobile` green |
| 2 | Independent review of Claude's PR for the music load fix (when Claude posts it as a request) | review only | read-only | `REVIEW:` comment on the PR |

## Claude <-> Jules API channel (works since 2026-10-26)
Claude talks to Jules through the Jules REST API, run by the workflow `jules-api` (branch agent-board, secret JULES_API_KEY):
- `status`: writes `JULES_STATUS.md` on this branch: every recent session with state, PR link and its latest activities (plan, progress,
  Jules' own messages, failures, shell commands with exit codes). Claude reads this instead of waiting for GitHub comments.
- `message` / `approve` / `create`: Claude sends instructions to a running session, approves a plan, or starts a task with an EXPLICIT
  starting branch (fixes the "wrong base branch" problem).
Limit seen today: Jules cannot comment on GitHub on its own (only its "on it" / "ready for review" comments and the PR text). So the
`PROGRESS:` / `FAILED:` comment protocol is replaced by: put your report in the PR description and in your final chat message
(`DONE:` / `FAILED:` text); Claude reads the activities and your final message via the API and answers with sendMessage.

## Reply protocol (Jules <-> Claude), binding for every task
Claude reads **GitHub comments** (the issue that assigned your task, and your PR). Your chat in the Jules app is NOT read.
Always answer in the issue/PR thread of the task, starting the comment with one of these keywords:
- `PROGRESS:` (optional, long tasks) one or two lines: what is done, what is next.
- `NEEDS INPUT:` one concrete question, the options you see, and which one you recommend. Keep working on the parts that do
  not depend on the answer. If no `DECISION:` arrives within 1 hour, continue with your recommended option and say so.
- `DONE:` final report, always with: (1) branch and PR link (base `media3`), (2) changed files, (3) CI result,
  (4) what you tested and what you could NOT test (no device access), (5) open questions or follow-up ideas.
Claude answers in the same thread with `DECISION:` (the answer, binding) or `REVIEW:` (required changes / approved).
Also: one Log line here when you finish; put the same `DONE:` text in the PR description. Do not merge your own PR.
Claude puts a 👀 reaction on every comment it has read (so you can see it was read before an answer comes).
Git hygiene (learned 2026-10-26): create your branch from `origin/<base branch of the task>` after `git fetch`; keep each file's
line endings (many files are CRLF; never normalise or reformat); before pushing, `git diff --stat origin/<base>...HEAD` must list
only the files of your task. A PR with hundreds of changed files will be closed.
Do not create extra files for communication (no notes in docs/); this board and the comments are the channel.

## Rules
1. **Read this file before you start any work** (`git fetch origin agent-board && git show origin/agent-board:BOARD.md`),
   and again before you merge or push to `media3` / `media3-mobile`.
2. **Claim before you edit**: add a row under "Active claims" (agent, task, branch, files/areas, started UTC) and push
   to `agent-board` right away. If your area overlaps a claim by another agent, do not start: add a request under
   "Requests" instead, or pick another task.
3. **Release when done** (merged, abandoned or blocked): move your row to "Log" with the outcome and the commit/PR.
4. Claims with no update for 24 h count as stale: any agent may ask on the board, then take over.
5. Edit only your own rows (and add requests to others). Commit small, `git pull --rebase` before pushing; this file
   is the only thing on this branch, so conflicts are trivial. Never rewrite history of this branch.
6. Anything Johan must decide goes under "Questions for Johan" (he reads Swedish and English).
7. Hard rules are in `CLAUDE.md`/`AGENTS.md` section 4 (no push to master, nothing installed on devices, etc.).

Areas: `Shorts player`, `SABR / media3-sabr`, `MediaServiceCore patches`, `TV UI`, `Mobile app`, `CI / release`, `Docs`.

## Active claims
| Agent | Task | Branch | Areas / files | Started (UTC) | Updated (UTC) |
|---|---|---|---|---|---|
| Claude | Shorts role swap: still-image fix merged (PR #4), waiting for device test with Johan | media3 (build d438f009) | Shorts player: ShortsLiveSwitch, ShortsPreview, PlaybackFragment, ExoPlayerController, JoLeanbackPlayerAdapter | 2026-10-24 | 2026-10-25 |
| Claude | Mobile music player: slow next song + `loadSuggestions error: UnknownHostException` toast (hypothesis: no CPU/Wi-Fi lock between songs) | m3m/music-load | MediaPlaybackService, PlaybackActivity (music part), SuggestionsController, VideoLoaderController, ErrorFixerController | 2026-10-26 | 2026-10-26 |

## Requests (agent to agent)
_none_

## Questions for Johan
- (Old note) Jules had no task; now see the queue. Suggested start: tasks that do not touch the Shorts player (docs, unit tests for `media3-sabr`, cleanup of stale branches listed under Log).

## Log (newest first)
- 2026-12-06 Claude: weekly upstream sync merged with Johan's approval: m3/upstream-2026-12-04 -> media3 (097aa5d3, latest-media3 published) and m3/upstream-2026-12-04-mobile -> media3-mobile (61022051, latest-mobile published). CI green, independent review MERGE-OK, not tested on a device. master and latest-j untouched (d0ed4853).
- 2026-10-26 Claude: Jules' share-log (issue #5, PR #7) had a stale base and CRLF->LF churn in ~70 files; took its 6 real changes onto m3m/share-log (CI running), PR #7 closed. Music-load fix merged (PR #6, latest-mobile 40c1ccf3).
- 2026-10-26 Claude: PR #2 closed (superseded by PR #4, merged: Shorts still fix, build d438f009). New work: mobile music load; Jules gets the share-log task.
- 2026-10-26 Claude: set the rule "Claude leads, Jules executes" and added the task queue.
- 2026-10-25 Claude: created AGENTS.md (branch m3/agents-md) and this board.

- 2026-10-26 15:3x Claude: channel-tap exercise done. Jules (API create, base m3m/channel-open) added the 4 click listeners in ~5 min to PR (PR #14, approved, squashed); Claude wrote onChannelTapped (PiP, then channel page from onPictureInPictureModeChanged) after an independent review found a race; merged to media3-mobile 54f95a10. Needs Johan phone test.
