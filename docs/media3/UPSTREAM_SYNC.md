# Upstream sync log

Weekly check of yuliskov/SmartTube and yuliskov/MediaServiceCore (MSC) for improvements to port to JoTube M3.
Rule: only improvements; nothing existing may change or break. When in doubt: REJECTED.

## 2026-10-16 (baseline, first run)
Checked: SmartTube up to e2436a44, MSC up to 7f36935.
TAKEN: SABR ReloadPlayerResponse handling (17b09643, 486c493b), buffering-detector reset on errors (e2436a44),
YouTube Mix autoplay (ad1418b1), search retry with a cloned Call (MSC 6c02bd1, patch 0011).
REJECTED: eb3713bd, 615ddecb, SABR backoff as fatal error, 4 s SABR read timeout + CDN switch (7e13d233), 1d28f43e,
88ca7a20, MSC e64b852, DNS-fix changes, NPE disables subtitles, popups, PoToken refactors, FormatInfoWrapper race, WEB_DUMMY.

## 2026-10-23
Checked: SmartTube up to c94f0757 (2026-10-23), MSC up to dca0e0b (upstream pin; our pin is 1b43ec7).

TAKEN
- MSC 4929ff24 (7c2451ea null-check refactor deliberately not taken) -> patch 0012: auto-dubbed videos carry an extra auto subtitle per dub
  (`variant=timing-optimized` / language of a dubbed audio track). `findOriginTrack` took the first auto track, so the
  "translated" subtitles were machine-translated from a dub transcript. Now a real (non-dub) auto track is preferred.
  Videos without auto-dub behave exactly as before (same first auto track; fallback unchanged).

REJECTED
- MSC d5ec583d (live via SABR, `isAdaptiveFormatsBroken` -> false): upstream calls it experimental; changes which
  live streams are played via SABR vs. skipped to the next client. Existing live behaviour must not change.
- MSC b83ff1db (FormatInfoWrapper null videoId): a null id would then return null instead of an error through Rx;
  no observed failure, changes an error path.
- MSC b6a0d64b (Lounge lazy init): only matters with a proxy set (NetworkOnMainThread in proxy init); `resetDataObserve`
  still resolves the service eagerly on the calling thread; delays Cast service creation. No benefit shown, some risk.
- MSC 63b23977 (rename VideoInfoType -> Client, warm-up per client): refactor that touches code our patches
  0002-0008 change; the persisted client setting is renamed. No user-visible gain.
- MSC 9234fc3a, 3a575eeb: tests only. MSC 73399c11/3edc9d57/495c1a8b/c3db3a8e/03b6625b/b0b2b5f4/e68ca7b4/107cf9aa
  and the pin bumps: depend on the rejected MSC changes (and a SharedModules update).
- 533a56c3, adc17ba1 (more "hardware decoder" name prefixes for the Force-SW-decoder option): would change which
  decoders an already saved Force-SW setting selects on c2.* devices.
- c94f0757 (Conscrypt for Android 4.x): irrelevant for our devices.
- bbed8fbb (restart app after DNS change): DNS-fix changes were rejected on 2026-10-16.
- a43ef340 (SafeWorkManager): manifest + startup changes for a direct-boot crash on some Android 9 devices; not
  seen on ours, wide change.
- 1be2c8da (history toggle refactor): equivalent behaviour, no gain.
- Translations, version bump 32.68, other chores: skipped.

## 2026-10-30
Checked: SmartTube up to 4b3f333e (2026-10-28), MSC up to 40fec843 (upstream pin; our pin is 1b43ec7).

TAKEN
- Nothing.

REJECTED
- 440c15b8 (+ MSC ba369250, 05feeb7e): live and past-live streams via SABR. Changes how existing live streams are played
  (MSC 05feeb7e is marked "temporarily unlock for testing, DO NOT RELEASE"; ba369250 says some streams are still broken).
- 380a2b79, a4f4b321, 404d1ad6 (DVR flag part): position restoring / seek rules for the new SABR live path only.
- 404d1ad6 (sleep for the server backoff): rides on the live change; sleeping on the loader thread changes timing of the
  normal VOD path and interacts with cancelling a load (403 risk). Backoff handling was rejected on 2026-10-16 too.
- e7c66266 + MSC 40fec843 (DIAL casting, "show up in the YouTube cast list"): new feature with a new network service and
  manifest changes, not an improvement to an existing one.
- 4314570f (Preferred DNS moved to General/Network, SABR live option), 3d6aa161, 63d5fe43, a9e705fd (checkbox dialogs):
  move settings and change UI that works today.
- 79d4a447 (reverted by 168e4848), eadfe9e5 (refactor): no gain.
- Translations (incl. 6cd95de6 Swedish), README, chores: skipped.

## 2026-11-06
Checked: SmartTube up to 0b421183 (2026-11-05), MSC up to 347d43c9 (upstream pin; our pin is 1b43ec7).

TAKEN
- Nothing.

REJECTED
- 348cbe28 (History keeps a remote "100% watched" instead of the older local position): the condition in VideoGroup.add()
  decides the progress bar and the "hide watched" filter for every list. Videos finished elsewhere but with an older
  local position would show as watched/hidden where they show a partial bar today; a video rewatched here while the
  remote value is still stale would also flip. Changes existing behaviour, so left out.
- b74dd217 (add_to_queue intent extra): new feature (new share target for a third-party app), not an improvement.
- c8873b53 (Keep up with live option): new setting and rewrite of live handling in VideoStateController; live was
  rejected earlier.
- 64d72fab, 4557e4c3 (PoToken errors to ErrorFixerController, SabrPropagationError base class) and 10bc15af (reverted
  again upstream): net effect is zero upstream; PoToken changes conflict with our patches 0001/0005/0006.
- 0b421183 (Player/Network engine settings moved): moves settings UI that works today.
- MediaServiceCore pin bumps (089ddf64, 54377a52, 10bc15af): follow the rejected changes.
- Translations, version bumps 32.69/32.70, remote-control string fixes: skipped.

## 2026-11-13
Checked: SmartTube up to ab04c75f (2026-11-12, bump 32.74), MSC up to b3d561f5 (upstream pin; our pin is 1b43ec7).

TAKEN
- a0a82e48 (+ merge 6b68f502) card previews no longer keep the screen on: the embed (card preview) player skips
  `showHideScreensaver` and is not counted as "playing" in ScreensaverManager. A fullscreen start opens a new view
  (PlaybackPresenter.openVideo finishes the embed one), so its own onPlay still disables the screensaver as before.
  Fullscreen/phone behaviour is unchanged (`isEmbed()` is false there).

REJECTED
- aa862d40 (SABR error fix attempts 3 -> 1): fewer recovery tries; changes existing error recovery for the worse.
- 481059fe + MSC 767a6685 (allowRestrictedVideos, child mode turns auth off for video info): new option wired to child mode,
  touches the auth path of format info; no failure seen.
- 5c9cfb0c (keep the title of unplayable videos): changes shown titles; depends on MSC pin bump.
- d3e3c4fc (Home group with only a continuation button counts as empty): changes list/empty-state handling, not seen as a problem here.
- 71c760bf, 2cf24dd7 (PhoenixActivity theme / XGIMI on Android 8.0): not our devices, manifest change.
- MSC 66b5a1bc (error result fallback in FormatInfoWrapper): changes an error path; 9390e388 (client switch refactor) and
  b3d561f5 (PoToken attestation move) conflict with our patches 0001/0005/0006; 4010903f / 66f02ffd (live SABR setting
  moved): live was rejected earlier; db543d4d (hide mixes option) needs a new setting; 4be5193d (Shorts detection from reel style)
  changes which items count as Shorts in lists.
- Translations, README/docs, version bumps 32.71-32.74, dialog checkbox margins (f8ac53cb, 71c41c5c): skipped.

## 2026-11-20
Checked: SmartTube up to 41fbc7c6 (2026-11-19, bump 32.80), MSC up to c1d202fc (upstream pin; our pin is 1b43ec7).

TAKEN
- MSC a0a4b87e -> patch 0017 (renumbered to 0020 on 2026-11-27: media3 had got its own 0017-0019): the "Add device" pairing code. get_pairing_code answers with text/plain (only digits), but
  PairingCodeV2 was parsed with JsonPath ($.code) and gave null ("fromNullable result is null"). Now parsed with the RegExp
  converter, which also still accepts the JSON form, so a server answering either way works. Only this one call moved
  (InfoManager -> BindManager, like the older PairingCode); nothing else changes. Upstream test not ported (needs network).

REJECTED
- db76a0c9 + MSC e6ae6615 (invalidate the format cache before reloads): upstream reloads at the two sites changed here
  (fallback branch of the buffering fixer, SABR backoff action). Ours restarts the engine in that fallback (615ddecb was
  rejected for that reason) and has no SABR backoff action; the other reloads either already invalidate (switchNextClient*,
  reloadPlayerResponse) or intentionally reuse the cached info (subtitle/renderer errors).
- 41fbc7c6 (null check in VideoStateController.onNewVideo): only partial, the other controllers dereference the item too;
  no NPE seen here.
- 654f30dc (swallow NPE in UriBackgroundManager): "likely" OOM, no failure seen; hides errors.
- 72dd0ef4 (backup workers cancel at freqDays <= 0): the settings screen already cancels the worker; no failure seen.
  Its isStale() on SabrStreamError makes getFatalError() return nothing for 1 s after an error: changes SABR error timing.
- 29a8771d, e0fe1ac3 (skip chapters with UP button): new option/feature. 72e137b2, da643a87 (PoToken error propagation):
  conflicts with patches 0001/0005/0006 (rejected earlier). 4e4ef9c6 (proxy test on main thread): proxy dialog, no failure seen.
- MSC 63a7d61c, 1087a014 (TV client default again, TV_SAMSUNG client): changes the client order, conflicts with our patches.
  MSC 30389a8d (getMyVideos checkSigned): our pin has no checkSigned in that path, so nothing to fix.
- Translations (a6750dde Swedish, zh-rTW), README, version bumps 32.75-32.80, proguard/SharedModules/MSC pin bumps, typos: skipped.

## 2026-11-27
Checked: SmartTube up to ccc6800f (2026-11-27, bump 32.85), MSC up to 3e82ef20 (upstream pin; our pin is 1b43ec7).
The unmerged findings of 2026-11-13 and 2026-11-20 are carried on this branch.

TAKEN
- f4b90fce (part): when the long-buffering subtitle fix would fire within the last 3 s of a regular video, the video is
  now finished (normal playback mode) instead. In our code that fix's reload restarts the video from 0, because
  `resetPositionIfNeeded` treats < 3 s left as watched. Stricter than upstream: only with subtitles on, only if the
  video has been playing and its suggestions are synced (next video known); nothing is done while paused (e.g. after
  `stopPlayback()` seeks to the end, where the pending detector would otherwise disable subtitles and replay) or if
  the end was already handled; waits while a non-overlay dialog is open (not for repeat-one). With subtitles off the
  old `restartEngine` stays (it keeps the position). Found by code reading, not seen in a device log.
- b1d44d9d: `Locale.ROOT` for the SABR client name and the proxy type (crash with a Turkish system language).
  Same result on every other language.
- MSC 1814c5ad (TCL part, own implementation) -> patch 0021: `by lazy` cached a failed player download as null, so
  n-param solving stayed off while that extractor was reused. A failure still returns null, the next call retries.

REJECTED
- f4b90fce, error path (`runEngineErrorAction` near the end -> onPlayEnd): the player is idle after an error; with
  repeat-one / pause-after-video `onPlayEnd` only seeks it and nothing prepares it again. Today's reload recovers.
- f4b90fce for the engine restart without subtitles: it keeps the position and may still play the tail (e.g. after a
  short network drop); finishing would skip it.
- MSC 1814c5ad (web part: throw on download failure): in our pin's `firstValidExtractor` the exception would end the
  loop before the fallback player URLs are tried. MSC bad6cb57 (3 download attempts): adds waiting inside the
  serialized format fetch; with 0021 the next request retries anyway.
- 077009ca, 711ce2f9, 2983117a (SABR PoToken status as "unthrown error", checked on long buffering and every tickle):
  any status other than OK, including "pending", would run the engine error action, also while playback works.
  Follow-up of 72e137b2 (rejected 2026-11-20).
- 708096dc + MSC 3e82ef20 and the live part of c5a6944b: live without a start time becomes "unplayable" when SABR live
  is off. Changes how live streams are handled (live was rejected earlier).
- MSC c5a6944b (one solver script for TCL and web, new fallback player URLs), 09a1e13d: large solver rewrite, no
  failure seen here.
- MSC 3c733fef (PoToken cache reset back to 60 s): our pin already uses 60 s.
- MSC pin / SharedModules bumps, version bumps 32.81-32.85, README: skipped.

## 2026-12-04
Checked: SmartTube up to 674aca9b (2026-12-02, after bump 32.87), MSC up to 04c8dff1 (upstream pin; our pin is 1b43ec7).
The unmerged findings of 2026-11-13, 2026-11-20 and 2026-11-27 are carried on this branch.

TAKEN
- 716105b (part): `SabrExtractorInput.init` drops the half-read segment of a cancelled response (a seek can cancel a
  load between two reads, so the adapter never disposes the input). `SabrStream.onNewResponse` drops pending parsed
  parts too (only the live part types fill that list, and they are not read today). Our port had the same code path: the old segment read through the chunk source's shared data source and
  consumed the first bytes of the next response. One upstream unit test ported (SabrExtractorInputTest). Found by code
  reading, not seen in a device log of ours (upstream reports "Unknown part encountered" right after seeks).
- 1b7f90c + 81ddec7: only MUTED card previews let the screen dim; a preview with sound keeps the screen on, as on
  media3 today. Replaces the broader condition of a0a82e48 (taken 2026-11-13, still unmerged).

REJECTED
- 716105b (rest) + fcccd5c: live SABR rework (prefetcher, deduplicator, live head, session refresh, new CDN selector;
  live was rejected earlier). Its non-live parts depend on that: ending a chunk when the connection breaks mid-response
  needs the sample deduplicator; PoTokenError on rejected/pending poToken needs the session refresh and conflicts with
  our PoToken patches; cutting the init response at the init segment is covered by our start chunk (and the earlier
  SKIP_INIT_RESPONSE_MEDIA attempt stalled videos); letting a SabrError fail WebM loads changes error behaviour and
  upstream pairs it with the session refresh. BrokenResponseError etc.: diagnostics.
- d158f99, 77d7160, a60f213, 674aca9 (checks on tickle, 58 s limit for PoToken errors): follow-ups of 077009ca /
  2983117a (rejected 2026-11-27); we have no tickle check and no PoToken status error.
- 674aca9, the `getPlayWhenReady` guard in onLongBuffering: would leave a hang that happens while paused unfixed until
  20 s after play is pressed. Today most paused cases only restart the engine, which keeps the pause. (The two reload
  branches can start a paused video again; very narrow, not seen.)
- 5e31b3e: Android 4 fix for code we didn't take.
- MSC 04c8dff1: live head over SABR, refused live URLs, end screen data and voice-boost audio ids (new features),
  live/post-live durations, a new fallback player URL (belongs to the solver rewrite rejected 2026-11-27).
- fcccd5c + MSC 04c8dff1, millisecond-exact duration for regular videos too (SABR manifest and DASH MPD use whole
  `lengthSeconds` today): changes every video's duration, which end detection and the saved "watched" position depend
  on, and needs an MSC patch; no failure tied to it here. Candidate if videos are seen hanging at the very end.
- 716105b, `ValidatedNetwork` (no CDN switch while offline): changes error timing, no failure seen. `maybeWaitForInit`
  (wait the server backoff when the init answer lacks the init segment): belongs to upstream's init handling, ours
  starts with a combined init + media chunk.
- Version bumps 32.86/32.87, SharedModules/MSC pin bumps: skipped.

## 2026-12-11
Checked: SmartTube up to 0fa4c751 (2026-12-10, after bump 32.93), MSC up to 7ceb2235 (upstream pin; our pin is 1b43ec7).

TAKEN
- Nothing.

REJECTED
- 85c8351f (SABR errors handled in one place): the ReloadPlayerResponse part behaves as ours already does; the rest
  is backoff as an error with a reload (rejected 2026-10-16), PoToken status errors switching the client (rejected
  2026-11-27) and SABR live switched on by default with its developer option hidden (live rejected earlier). Unwrapping
  the error cause before all engine error actions is a refactor with no failure seen here.
- 0fa4c751 (player cache warm-up at app start instead of after 10 s): our warm-up (`refreshCacheIfNeeded`, patch 0004)
  also makes the TV poToken (a BotGuard WebView run, ~2 s) while holding the format fetch lock. Moving it to t=0 makes it
  compete with the first Browse load and with a video started by a cast/deep link (which would wait for the lock).
  Changes startup timing on every device; no measured gain.
- MSC 7ceb2235 (translation languages fetched once per session, at most 2 tries, only a non-empty list cached): ours
  already fetches the list once in the background and never blocks the video (patch 0004/0007). Only the non-empty
  check is new; it matters only if WEB answers with an empty `translationLanguages` array, not seen. Candidate if
  translated subtitles ever disappear for a whole session.
- MSC 66032e87 (SABR for live streams, "almost stable"): live via SABR was rejected earlier.
- MSC 3ab555b1, caf8a574, 87efb0a6 (shared V8 solver provider, warm JS runtime, its tests): solver rewrite (rejected
  2026-11-27, c5a6944b); overlaps our patch 0006 which already keeps the solver runtime.
- MSC 3ca9ee81, 42384aa9 (PoToken port from the electriceel fork, BGUtils alignment): PoToken refactors conflict with
  patches 0001/0005/0006 (rejected earlier).
- 24ca82d2 (Belarusian translation), version bump 32.93, MSC pin bumps: skipped.

## 2026-12-18
Checked: SmartTube up to c056940a (2026-12-17, bump 32.99), MSC up to 2d5f89da (upstream pin 7fb6662b; our pin is 1b43ec7).
The unmerged finding of 2026-12-11 is carried on this branch.

TAKEN
- 5ed5ac1b: `vnd.youtube:<id>` (opaque form, no `//`) is accepted by IntentExtractor, also with `?t=30`. Before, the host was
  null there, so no video id was found and the link did nothing. The `vnd.youtube://<id>` form (host set) takes the same
  path as before; the result is still checked with `isValid` (11 characters).

REJECTED
- 572a7d3d, 1698acd3 (start-up tasks split / cache warm-up without delay): changes start-up timing on every device, same
  reasoning as 0fa4c751 (2026-12-11).
- feb6809f, 377163f0 (web proxy applied before activity start): reverted upstream by 385da36a, net effect zero.
- 124e7a90 (METADATA_KEY_DISPLAY_ICON_URI in the TV media session): no failure seen; changes what system UIs show for
  the session. Candidate if the now-playing art is missing on the TV.
- MSC 95a0ee1e (Home feed stops when it starts over, 50 page cap): the loop is shared by Home, channels and other section
  lists; a page cap or a repeated-title check could cut feeds that load fully today. No endless Home seen here.
- MSC 7575bdaf, 47997979, 2d5f89da (Lounge screenIdSecret, URL-encoded bind params): protocol change for casting /
  "Add device" that also changes the saved screen id format; nothing broken seen (pairing code is fixed by patch 0020).
  Candidate if casting or pairing stops working.
- MSC 9b20073f (getPlayabilityReason returns the reason instead of the status name): changes the text shown for
  unplayable videos.
- MSC ea0e04ad (mixes/Shorts detection in search): changes which items count as Shorts/mixes (cf. 4be5193d, 2026-11-13).
- MSC 0ca01553 (embedded client cached visitor data), 5a625f39 (Shield WebView identity for web PoTokens), 6908d820,
  b0ee5272, dae1bdaf, 9a578107 (PoToken refactors), e762af8b, ee5956fe, 8b33a662 (warm-up / AppClient refactor),
  437a1515 (error parsing): PoToken and client code conflicts with our patches 0001/0005/0006; warm-up and refactors have
  no failure behind them here.
- Version bumps 32.96-32.99, README, MSC pin bumps: skipped.

## 2026-12-25
Checked: SmartTube up to feac041a (2026-12-24, bump 33.02), MSC up to 4e0f0f40 (upstream pin; our pin is 1b43ec7).
The unmerged findings of 2026-12-11 and 2026-12-18 are carried on this branch.

TAKEN
- Nothing.

REJECTED
- 1cd27600 (new SABR session swapped into the playing streams when the server asks for a player response; 597-line
  SabrRefresherController, live start buffer, GoogleVideoHosts): ReloadPlayerResponse is handled by a reload here since
  2026-10-16 (17b09643/486c493b). The new path runs a background re-fetch of the formats, which risks parallel or cancelled
  format fetches (403), and it is built around live/crawling streams (rejected earlier).
- 1f658782, 03e17e30, c8d25e63 (SABR fixes from the electriceel fork: redirects with a remembered network, session renewal,
  ANDROID_VR timing, track end detection, init read policy, first-segment start, init response diagnostics; subtitle roles
  added and reverted again): a rewrite of DefaultSabrChunkSource/SabrStream/SabrManifest that rides on the live/crawling
  work and on a newer ExoPlayer-2.10 SABR code than our media3-sabr port is based on. No failure seen in our logs that
  these fix; porting it would change every SABR start.
- 004262a1 + MSC 1ad8eb44 (voice boost audio not auto-selected, labelled "VB"): our MSC pin has no voice-boost flag at all,
  so it would need the MSC format changes first; changes which audio track an already saved choice matches (cf. MSC
  e64b852, 2026-10-16). Candidate if a "voice boost" track is ever picked by itself.
- f6117877 + MSC 273917ab (channel uploads keep loading when Shorts are hidden, ContinuationSkipper, up to 50 pages): our
  `continueGroup` already skips empty pages (3 tries, one more when everything was filtered) and ends the list on a repeated
  page. The new loop replaces that end-of-list handling for channels and bypasses `continueGroupChecked`. Candidate if
  scrolling a channel stops with Shorts hidden.
- 6b834167 (MANAGE_EXTERNAL_STORAGE and the shared backup folder on Android 11+): new permission, changes how backup works.
- MSC 4e0f0f40 (final=1 on every watchtime ping so YouTube keeps the resume position): changes what is sent to YouTube's
  history on every ping, and the claim is from the fork's tests, not from our logs. Resume position works as it is.
  Candidate if resume positions on YouTube go missing.
- 35e610d5 (DIAL server port): DIAL casting was rejected 2026-10-30.
- MSC 6ba3952f/5d8b966c (subtitle original/auto-dub methods, reverted), 8532d684, 194c03dc (AppClient/ClientInfo refactors):
  no behaviour change or reverted.
- Version bump 33.02, translations (strings.xml), unused string, MSC/SharedModules pin bumps: skipped.

## 2027-01-01
Checked: SmartTube up to 170f065f (2027-01-01, bump 33.08), MSC up to 6659910 (upstream pin; our pin is 1b43ec7).
The unmerged findings of 2026-12-11, 2026-12-18 and 2026-12-25 are carried on this branch.

TAKEN
- cb0f6a6b (audio delay dialog accepts a comma as decimal separator, e.g. 1,01): input that was rejected before is
  accepted now; every value that worked before behaves the same.

REJECTED
- 68e40fbd (number-key seek consumes the key event): what the unconsumed key does today in our UI is not known; no
  failure seen. Candidate if a digit key seeks and also triggers something else.
- 649e77ff, 2948ce43 (feedback token null checks, dialog stays open when there are no reasons): depends on 9c1da511/MSC
  token changes and changes when the menu closes.
- 63e976ff (history restored in one batch): startup refactor of VideoStateService; duplicate/eviction order of the saved
  states must not change.
- 909a62ec (duplicate check for a continuation page in one pass): changes which copy stays when filters hide one.
- 71aacbd6, 3baffac9, a71c1d78 (blocked channels matched by ID, name normalisation): changes who is blocked for saved data.
- 0b33fe58 (VideoLoaderController fetching, TimedLoadControl buffer setup): rewrites fetch and buffer behaviour of every
  start; risk of parallel or cancelled format fetches (403).
- ff89d63c (storyboard sheet reuse): refactor of seek preview; no failure seen.
- SABR live prefetch/redirect commits (ad9d505e, 2c2e457e, d3f44efd, b9b28f5c, b7e1d6a4, 5a975fa6, ffffa845, a609775f):
  ride on the live/crawling SABR work, rejected earlier.
- a5322f65 (duration after live ends): live handling.
- DIAL fixes (b5dea792, 602d9eaa, d8b913be): DIAL casting was rejected 2026-10-30.
- b7541241, 9c1da511 (not-interested menu short/long press): changes a menu that works today.
- 641cf361 (comment count), b1807170, e95c6628, a609775f: new feature / dev option / refactors, no gain.
- Version bumps, translations, MSC/SharedModules pin bumps: skipped.
