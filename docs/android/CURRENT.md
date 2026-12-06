# KOne for Android: the current line

Updated 2026-10-30. `HANDOFF.md` sets the rules and `DIRECTION.md` lists the features. This page
says where the Android work stands now, how parallel work is organised, and the design every
screen follows, so Codex and Claude can work on it side by side.

## Branches

- **Integration branch: `claude/polish-10042`.** It starts from `codex/integrate-cloud-20261025`
  (f7a76ca, build 10041). Every Android change since then lands here. Start new Android work from
  its head (716d7ce, build 10051 in progress).
- **Feature branches** are cut from the integration head. Each owns a disjoint set of files and is
  merged after the owner approves. All of these are merged:

  | Branch | Head | Area |
  |---|---|---|
  | `claude/kone-settings` | 78e7a7d | Settings pages on one set of rows (`SettingsRows.kt`) |
  | `claude/kone-tools` | b0a6981 | Tools pages on the network tests' ink kit |
  | `claude/kone-import` | d6cffa6 | Import and subscription outcomes; links are never shown |
  | `claude/kone-reliability` | d3aa69c | Background checks and notification quieter with the screen off |
  | `claude/kone-city-canvas` | 349c7ec | The city behind every page; shade only behind text |
  | `claude/kone-perf` | b06485a | Lazy node lists, per-node latency state, a wallpaper layer, faster grouping |
  | `claude/kone-surfaces` | beb58b8 | Start seal, dial, detail tiles, icon picker, key page |
  | `claude/kone-status` | c201232 | Status tab: live connections per app |

- **Windows: `claude/kone-windows-perf`**, cut from `codex/windows-city-performance-20261026`
  (2e6cf4c), is in progress: lag and motion. It is not merged anywhere.
- Pushing is the owner's call. On 2026-12-06 the owner asked for `claude/home-aerial-20261118`
  (the worktree `android-ui-20261118`) to be pushed to GitHub; the other branches above are as
  they were.

## Working in parallel

- Give each area its own branch and worktree, and list the files it owns. Two branches never edit
  the same file. A change that needs another area's file is reported, not made.
- Put new strings in a new resource file per branch (for example `res/values/kone_status.xml`), so
  merges stay clean.
- Feature branches do not raise `KONE_BUILD`, install, or touch the phone. The integration step
  merges, raises `KONE_BUILD`, builds, installs and checks.
- Before editing, run `git status` and `git worktree list`. Never edit another worktree.
- Build the owner edition with `tools/build_owner.sh`. It needs `KONE_PHOTOS` and `KONE_SIGNING`,
  both outside the repository, and signs with the original identity. Raise `KONE_BUILD` for every
  install. Install with `adb install -r` and launch with `am start`. Never uninstall or clear data.
- Device checks are look-only:
  - no taps on Connect, switches or node rows;
  - no settings changes;
  - no network or speed tests on mobile data.
- Report each change with its evidence level: source reading, compile, unit test, device look,
  or live connection.

## Design system

Every screen follows these rules. They come from the owner's reviews, so treat them as settled.

- **The city is the canvas.** The living-city wallpaper (`assets/wallpaper/`, `CityWallpaper.kt`)
  is behind every page.
  - It rotates by itself, a US city then one from elsewhere (`CityShowcase`), on each fresh
    launch and after 30 minutes away.
  - It has no wallpaper settings. Each city follows its own clock and weather.
  - `pulse-v1.js` gives each city its own sky: aircraft and contrails by day, landing lights and
    beacons at night, helicopters where a city has them, searchlights in Las Vegas and Los Angeles,
    a night glow tinted to the city, and a sweep of light along the skyline on connect.
- **Ink follows daylight** (`CityCanvas.kt`).
  - By day: dark ink on a thin paper wash. At night: light ink on a night-blue shade.
  - The switch waits until it is clearly day or night, and fades through.
  - Shade sits only behind text, icons and fields, measured to 4.5:1 (3:1 for icons and large
    titles). There is no flat veil over a page.
- **Glass is clear, not frosted** (owner's request, 2026-12-06; worktree `android-ui-20261118`).
  - `cityGlass(clear = true)` draws no blurred picture: the living city shows through as it is,
    under the pane's tone at `tint`, with a bright lip along the pane's top edge. Over any
    wallpaper other than the city it falls back to the frosted pane.
  - The city stays in focus behind pages of rows and behind the node sheet (no depth blur; the
    node sheet no longer counts in `CityWallpapers.sheets`). Popups still soften it.
  - Clear now: the node sheet, row groups (`KnineRowGroup`, Settings `GlassGroup`), the tab bar,
    the connection bar, and the home page's controls (`controlGlass(clear = true)` at 0.36–0.40).
  - Still frosted: `AerialHome.NodeSheet`, the directory's sticky country strip, popups.
  - Do not turn these back to frosted without the owner asking.
- **The owner sets how clear** (`GlassClarity.kt`; Settings → App → Glass transparency, shown only
  with the city wallpaper).
  - One value, 0 to 1, default 0.5, kept in the `kone_appearance` preferences. At 0.5 every pane
    has its designed tint; towards 0 it goes solid (0.94), towards 1 it keeps an eighth of it.
  - A pane's `tint` is therefore its design value. `cityGlass(clear = true)` and
    `controlGlass(clear = true)` pass it through `GlassClarity.tint()` while drawing, so the
    slider redraws without recomposing. Give a new clear pane its design tint and nothing else.
- **Liquid glass, learnt from Apple's** (owner's request, 2026-12-06). There is no refraction: the
  city is a web page that cannot be sampled. The look is in the edge.
  - A clear pane: light caught along its top edge and running out down the sides, a darker lower
    edge, a soft band just inside the edge for thickness (`cityGlass`), and a soft shadow outside
    its outline only (`Modifier.glassLift`, set before any clip). A light pane has no line at its
    edge; do not add borders back.
  - `GlassSlider` (`component/GlassSlider.kt`): a paper pill at rest; held, it swells into a
    clear lens with a bright rim, the track reads larger through it and it stretches the way it
    is going, then springs back. An animator scale of 0 means it only follows the finger.
  - The hubs, Settings and Tools, share their pieces (`KnineRows.kt`): `KnineRowGroup(hub = true)`
    for the pane, `KnineHubRow` (a bead of glass, `KnineGlassBead`, holds the icon; the page's
    name is in the serif), and `KnineHubHeading` (`indexCaps` after a short gilt rule). KOne's own
    card heads Settings. Sub-pages keep `KnineNavRow`, the plain glyph and the reading face:
    they are read line by line.
- **One tone.** Dividers, outlines, hairlines and switch tracks take the current ink at low alpha.
  No black or grey borders, no slabs, and no cards on dark scenes. Inputs keep a hairline edge.
- **Fit.** The reference phone is 320 dp wide at 1.15 font scale. Nothing is cut mid-word or
  ends in an ellipsis where it can shrink or wrap (`FitText`).
- **Quiet.** No explanatory paragraphs or filler labels. Changes happen in place rather than in
  popups. Rows align. Features with nothing to choose stay hidden, for example the category tabs
  when there is one category.
- **Motion** (`KnineMotion.kt`):
  - sub-pages shift slightly and fade over the still city;
  - sections unfold on a spring without bounce;
  - state changes cross-fade;
  - numbers roll.
  - Durations are 200–600 ms, and an animator scale of 0 means no motion.
- **Language.** English defaults; existing `values-zh-rCN` entries are kept.

## Where things are

| Feature | Code |
|---|---|
| Dashboard folded line and lifted node list | `compose/screen/dashboard/KnineDashboard.kt`, `KnineDeck.kt` (lazy rows, fading edges, country filter above 8 nodes from 2+ countries, four nodes never fold) |
| Node page: Chain through, Share | `compose/screen/profile/KnineNodeEditor.kt` |
| Proxy chaining | `selfuse/NodeChain.kt`: stored per node, added as a `detour` only to what the service runs (`bg/BoxService.kt` `runtimeContent`, `connection/CallingOptionUpdates.kt`), checked with `Libbox.checkConfig` before it is saved |
| Node sharing | `compose/component/NodeShare.kt` (QR via zxing, Copy, system share), `selfuse/NodeShareLink.kt` |
| Status tab | `compose/screen/log/LogScreen.kt`: uptime, node and its front node, rolling speeds, trace, totals, live connections per app |
| Settings rows | `compose/screen/settings/SettingsRows.kt` |
| Tools ink kit | `compose/screen/tools/NetworkTestKit.kt` |
| Background checks | `bg/NodeWatch.kt`: only the node in use |

Sharing and chaining exist only in the owner edition, and never apply to console-managed nodes.

## Verified and not yet verified

- **On the owner's phone (build 10050):**
  - day and night cities on Settings, App, Routing, Tailscale, Status, 软路由 and the dashboard;
  - swipe Share and Delete;
  - the Share QR;
  - the four-node lifted list.
- **On the owner's phone (builds 10051 and 10052, disconnected):**
  - a night city (Washington, D.C.) and a day city (Seoul) on the dashboard;
  - the lazy node list with two category tabs and five nodes, where swiping keeps the row height and the rows above stay put;
  - the node page's Chain through and Share rows;
  - the start seal at rest;
  - the dial opening and closing, with the neighbouring name inside the screen (10052; it was cut at 10051);
  - the folded line for a node without a flag: a node named only by its address shows a globe and stays on one line (10052; at 10051 the address showed in large type and pushed the seal to a second line);
  - App and Status at night.
- **Not yet on a device:**
  - live traffic, live connections, the detail tiles and the connect sweep, which need a connection;
  - the start seal breathing and pressing in while connecting;
  - the dawn and dusk ink switch as it happens;
  - the country filter with more than eight nodes;
  - the key page, which only the edition for others shows;
  - the corrected city labels ("Washington, D.C.", "Viana do Castelo"), checked in the catalog but not yet seen on the App page.
- **Known open:**
  - every node showed the unreachable glyph while the phone was on mobile data; this is being looked at on `claude/kone-probe-fix`.

## Node sheet and clear glass, 2026-12-06 (worktree `android-ui-20261118`, branch `claude/home-aerial-20261118`)

- **Changed** (`NodeChooser.kt`, `CityGlass.kt`, and one-line changes where glass is used):
  - The sheet's release rule lives in `NodeChooserState.settled` and reads the sheet's heights as
    the finger lifts. It was a reference to a local function (`::settle`), which Compose kept from
    the sheet's first frame, before the half height was measured; every small pull went to full
    height. Do not pass local functions that read layout values as callable references.
  - The top bar and the city's name fade as the sheet rises (`TopBarController.veil`,
    `NodeChooserState.barAlpha`), and are gone a third of the way from half to full height.
  - The half-height rows are one line each: flag, the node's name in the serif, its time
    (`IndexTime`). Labels are the index's small capitals (`indexCaps`).
  - The half and full contents give way to each other by the sheet's position
    (`NodeChooserState.rise`), not by a cross-fade after release.
- **Seen on the emulator** (720x1600, day scenes Madrid and Minneapolis, night scene Milan):
  half and full height, Tools, Settings; pull up to full, pull down from full to half, pull down
  from half to close, back key, the "All nodes" row.
- **Not settled:** pulling down from half height did not close the sheet on three early tries and
  did on two later ones. The emulator delivers few move events for a swipe, so this may be the
  tool, not the rule. Check with a finger on a phone.
- **Not yet on a phone:** all of the above, the feel of slow pulls, legibility of words over busy
  scenes through clear glass, the Chinese UI.

## Glass setting, liquid edges and the Settings hub, 2026-12-06 (same branch)

- **Changed:**
  - `GlassClarity.kt` (new) and the Glass transparency row on Settings → App
    (`SettingsSliderRow` in `SettingsRows.kt`, `GlassSlider.kt`, strings in `kone_glass.xml`).
  - `cityGlass` clear panes: the lower edge, the inner band, and `glassLift`. `KnineRowGroup`
    and the hub's `GlassGroup` lost their hairline border and cast the soft shadow instead.
    Design tints: hub panes 0.46 day / 0.44 night, row groups 0.54 / 0.52 (were 0.62 / 0.58).
  - `SettingsScreen.kt`: KOne's card, glass beads, serif names, small-capital headings. The
    version moved from the App row's right side to the card's second line.
- **Seen on the emulator** (720x1600 at 320 dp; night scene Rome, day scene St. Louis): the hub
  at the top and scrolled; Settings → App with the slider at 50%, dragged to 91% with the panes
  clearing as it went, kept across a reinstall, and tapped back to 50%.
- **Not seen:** the lens while a finger holds the thumb (the tool lifts at once); the slider with
  animations off; a screen reader on the slider; the customer edition's Account and Feedback rows;
  the Chinese UI; anything on a phone.
- **Left as it was:** switches and popups are not liquid glass yet.
- **Tools hub, same day:** set from the same pieces as Settings (see the design system above).
  `ToolsSection` and `ToolRow` are gone; the Tailscale row keeps its long press and its count or
  warning in the arrow's place. Seen on the emulator (night scene Mumbai): Tools with the
  Tailscale, Router, Diagnose and Network tests rows, and Settings unchanged after moving onto
  the shared pieces. Not seen: the long press, a count or a warning on the Tailscale row, the
  owner edition's Console and Devices rows.

## Next

- The probe fix on `claude/kone-probe-fix`, then a connected check of the tiles, the Status connections and the connect sweep.
- Windows lag and motion on `claude/kone-windows-perf`.
