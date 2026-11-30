# Vesper Design Elevation & Debug Log
Date: 2026-12-01
Skill: `/charles-unreasonable-craft` + `charles-unslop` + `charles-polish` + `charles-ux-animation`

## Checklist
- [x] Explore: 3+ directions designed & rendered side by side (`directions.html`); one picked, with reasons
- [ ] System: refined and written down as tokens (`Theme.kt`, `Type.kt`)
- [ ] Assets: app logo & artwork placeholders verified, optical alignment tuned
- [ ] Polish: every value on purpose, copy pared down, responsive across phone/tablet
- [ ] Verify: build & static/frame checks
- [ ] Critique: fresh critic round against Apple Design Award criteria (Interaction, Visuals & Graphics, Delight)
- [ ] Final pass: zero mistakes, all bugs fixed & verified

---

## 1. Honest Audit of Current UI (Pre-Elevation)
1. **Glass Overuse:** `VesperGlassSurface` with 1dp white rim is used on almost every element (filter pills, status badge, search bar, cards, mini-player, nav bar, EQ/lyrics chips). When everything is elevated glass, nothing feels elevated.
2. **Template Home Layout:** Header + pill row + horizontal Recently Played + horizontal Artists + track list reads like a standard AI music mockup.
3. **Weak Typographic Hierarchy:** `displaySmall` (28sp) vs `titleLarge` (18sp) lacks poise; `labelMedium` codec stamps (`OPUS · 160 kbps`) clutter every row.
4. **Competing Bottom Chrome:** MiniPlayer and FloatingNavBar both use heavy rounded-20/50 glass boxes stacked vertically, eating ~140dp of screen height.
5. **NowPlayingSheet:** Static 48-bar waveform, standard 3-button transport, generic bottom action row. Needs tactile scrubbing feedback, optical play-triangle centering, and cleaner Focus Mode transition.

---

## 2. Direction Chosen: "Nocturnal Glass Instrument" (Direction A + Selective Glass)
- **Product:** Accountless, audiophile Android music player with local + YouTube Music / SoundCloud streaming, 10-band parametric EQ, and synced lyrics.
- **Character:** Calm, exact, nocturnal.
- **World:** Dieter Rams / Teenage Engineering listening room at midnight — matte obsidian/paper canvas, hairline structure, and frosted glass reserved *exclusively* for floating interactive layers (MiniPlayer, NavBar, Sheets).
- **Moment:** The **Tactile Waveform Scrubber** (live bar lift under the finger + floating scrubbed timecode) and **Focus Mode** (dissolves all chrome into artwork, ambient light, and a single live lyric line).
- **Signature:** A **4dp accent indicator dot / hairline playhead** — used consistently for the active tab, active filter, and currently playing track.

### Why this beats Directions B & C:
- Beats **Direction B (Monolith Swiss)** because brutalist sharp corners clash with Vesper's organic album-art ambient backdrop and rounded app icon.
- Beats **Direction C (All-Glass)** because stripping glass from static list rows/chips makes the floating MiniPlayer and NavBar feel genuinely airborne and eliminates visual noise.

---

## 3. Bugs Identified & Fixed
1. **Seeking glitches (`PlaybackController.kt`, `VesperPlaybackService.kt`, `NowPlayingSheet.kt`):**
   - Added `onPositionDiscontinuity` (`DISCONTINUITY_REASON_SEEK`) listener in `PlaybackController` to immediately sync the true post-seek position and clear poll suppression as soon as ExoPlayer completes the seek.
   - Enabled `DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true).setConstantBitrateSeekingAlwaysEnabled(true)` in `VesperPlaybackService` so streams without a full `sidx`/`stco` seek table still seek cleanly.
   - In `WaveformScrubber`, prevented `durationMs` recomposition from cancelling an active drag (`pointerInput(trackId)` instead of `pointerInput(durationMs)` with `rememberUpdatedState(durationMs)`).
   - Also ensured `ChunkedDataSource` resets `chunkOpen = false` if `upstream.open` throws.
2. **Expired `googlevideo.com` stream URLs persisted in Room (`VesperViewModel.kt`):**
   - YouTube `googlevideo.com` URLs expire (`expire=` epoch param). Previously `playTrack` persisted `mediaUri` to Room and later reused it without checking expiry, causing 403 playback errors on previously played tracks. Fixed by checking `expire=` before reusing `mediaUri` and re-resolving when expired or missing.
3. **Long-track duration parsing (`AccountlessStreamRepository.kt`):**
   - `parseMusicRenderer` duration regex `^\d+:\d{2}$` missed `H:MM:SS` tracks; updated to `^\d+:\d{2}(?::\d{2})?$`.
