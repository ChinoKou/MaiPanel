<h1><a name="top"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/cover-dark.svg" /><img src="docs/assets/en/cover-light.svg" width="100%" alt="MaiPanel · Native Android client for MaiBot WebUI" /></picture></h1>

<p><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/strip-status-dark.svg" /><img src="docs/assets/en/strip-status-light.svg" width="55%" alt="Early Development · Built in the Open" /></picture><a href="https://github.com/ChinoKou/MaiPanel/issues"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/strip-issues-dark.svg" /><img src="docs/assets/en/strip-issues-light.svg" width="15%" alt="Issues" /></picture></a><a href="https://github.com/ChinoKou/MaiPanel/pulls"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/strip-pr-dark.svg" /><img src="docs/assets/en/strip-pr-light.svg" width="15%" alt="Contribute" /></picture></a><a href="README.md"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/strip-lang-dark.svg" /><img src="docs/assets/en/strip-lang-light.svg" width="15%" alt="切换至简体中文" /></picture></a></p>

## <a name="connect"></a><img src="docs/assets/shared/icon.svg" width="34" align="absmiddle" alt="" /> Install &amp; Connect

<p>
  <a href="https://github.com/ChinoKou/MaiPanel/releases/latest"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/download-dark.svg" /><img src="docs/assets/en/download-light.svg" width="138" alt="Download Stable" /></picture></a>&nbsp;
  <a href="https://github.com/ChinoKou/MaiPanel/releases/tag/nightly"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/nightly-dark.svg" /><img src="docs/assets/en/nightly-light.svg" width="138" alt="Download Nightly" /></picture></a>
</p>

Requires **Android 10 or later**. Install the `arm64-v8a` APK on most phones, or pick `universal` if you are unsure of your device architecture.

After completing the initial setup of [MaiBot](https://github.com/Mai-with-u/MaiBot) on your computer or server, copy the WebUI URL that opens in your phone browser and add that instance in MaiPanel.

1. Tap **New** to open the connection dialog, then select **Direct**.
2. Paste the URL into **Instance address**; **Display name** defaults to the host name if left blank.
3. Enter your **Access token**, then tap **Save** to keep it in the list or **Save &amp; Log in** to connect immediately. [Preview the direct form](docs/assets/en/new-connection-light.svg)

<p align="center">
  <a href="docs/assets/en/connection-start-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/connection-start-dark.svg" /><img src="docs/assets/en/connection-start-light.svg" width="318" align="absmiddle" alt="Empty connection screen and New connection dialog where you fill in name, address, and access token before saving" /></picture></a>
  <a href="docs/assets/en/screen-connect-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-connect-dark.svg" /><img src="docs/assets/en/screen-connect-light.svg" width="318" align="absmiddle" alt="Long-press an instance card and drag it into the Auto-login slot while remaining cards reflow automatically" /></picture></a>
</p>

**Drag for auto-login**　Long-press a frequently used instance card and drag it into the recessed **Auto-login** slot at the top to connect automatically on launch; an accent bar lights up on the left edge of the card. Drag it back down to cancel, or long-press and drag within the list to reorder instances. Once signed in, tap the instance card at the top of Home to switch at any time.

**Inline editing &amp; card gestures**　Tap a card or its right arrow to expand the editor inline, swipe left to reveal delete, or tap **Select** at the top right for batch cleanup. While connecting, a highlight sweeps around the card border and the action turns into **Cancel** so you can abort immediately. On network timeouts, certificate errors, or invalid tokens, diagnostics and recovery actions expand directly inside the card.

<details>
<summary><strong>Connect remotely via EasyTier</strong></summary>

1. Install and enable [MaiPanel-Bridge](https://github.com/ChinoKou/MaiPanel-Bridge) on your MaiBot host, start the bridge service, and open its pairing page.
2. In **New → Tunnel bridge**, scan the pairing QR code or paste the full pairing code and tap **Parse code**.
3. Verify the gateway certificate fingerprint and tap **Start pairing**. The unified progress card checks off device key generation, EasyTier tunnel setup, and bridge handshake in real time. Once connected, enter your WebUI access token and tap **Save &amp; Log in**.

Tap the EasyTier latency pill in the Home top bar to open the network status dialog. The interactive topology canvas supports pinch-to-zoom, single-finger panning, and double-tap reset; tap any node or link to inspect protocols and bidirectional latency below. When alternate routes exist, switch between **All links** and **Active path** in the top-right corner.

<p align="center">
  <a href="docs/assets/en/screen-easytier-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-easytier-dark.svg" /><img src="docs/assets/en/screen-easytier-light.svg" width="320" alt="EasyTier network status dialog with interactive topology canvas" /></picture></a>
</p>

</details>

## <a name="home"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/nav-home-dark.svg" /><img src="docs/assets/en/nav-home-light.svg" width="29" align="absmiddle" alt="" /></picture> Home &amp; Navigation

The top instance overview card groups runtime status inside a recessed instrument screen: uptime ticks every second, with live HTTP probe pulses and bidirectional WebSocket traffic tracks side by side. When the channel drops or pauses, a **Reconnect** keycap appears directly on the right. Tap the card body to switch instances, or tap the bottom status cells to jump straight to their toggle settings.

<p align="center">
  <a href="docs/assets/en/screen-home-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-home-dark.svg" /><img src="docs/assets/en/screen-home-light.svg" width="300" align="absmiddle" alt="Home screen showing the instance overview card, app drawer, stats widgets, and bottom navigation" /></picture></a>
  <a href="docs/assets/en/catalog-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/catalog-dark.svg" /><img src="docs/assets/en/catalog-light.svg" width="444" align="absmiddle" alt="All apps page with independent Home and Pin nav toggles and drag handles for ordering" /></picture></a>
</p>

**Independent Home &amp; bottom-bar ordering**　In **All apps**, each card has separate **Home** and **Pin nav** switches. Switch to the matching order tab, drag the six-dot handle to reorder items, and apply everything via the save capsule in the top bar. Home stays pinned first in the bottom bar with room for up to four additional apps; less frequent tools remain in the catalog and are always reachable from the global search button on Home.

**Draggable widgets &amp; shared time range**　Tap **Edit widgets** at the bottom of Home to open the sheet, where dragging handles to reorder or adding/removing cards takes effect immediately. Statistics widgets share one time range: switching between `24h`, `7d`, or `30d` on any card refreshes every other stats card while preserving each card's active sub-tab.

**Dual-tab notification center**　Tap the bell icon in the Home top bar to view **Alerts** (local reminders and notices) and **News** (official announcements and updates) in separate tabs. Local alerts stay accessible even while signed out.

## <a name="settings"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/nav-bot-dark.svg" /><img src="docs/assets/en/nav-bot-light.svg" width="29" align="absmiddle" alt="" /></picture> Maibot settings

**Overview shortcuts &amp; highlight jump**　The default Overview page summarizes enabled capabilities inside a dark scope screen with grouped highlights below. Tap any module or row (such as **Context window**) to jump straight into its section, automatically expand the matching collapsible group, scroll into view, and briefly highlight those inputs.

**Three-tier catalog &amp; source search**　Open **Catalog** to browse across **Overview**, **Common**, **All**, and **Special**. Sections with unsaved edits or save failures show a status dot right on their catalog row. Open **Special → Source editor** or tap the **TOML source** card at the bottom of Overview for monospace source editing. Expand the find bar to distinguish the active match from other hits, toggle case sensitivity (`Aa`) or regular expressions (`.*`), and expand **Replace** for single or batch replacement.

<p align="center">
  <a href="docs/assets/en/screen-settings-millennium-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-settings-millennium-dark.svg" /><img src="docs/assets/en/screen-settings-millennium-light.svg" width="332" align="absmiddle" alt="Tapping Context window in Overview jumps directly to Chat and replies and highlights the matching input block" /></picture></a>
  <a href="docs/assets/en/source-search-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/source-search-dark.svg" /><img src="docs/assets/en/source-search-light.svg" width="332" align="absmiddle" alt="Opening the TOML source editor from the settings catalog to search, replace all, and review diffs" /></picture></a>
</p>

**Draft guard &amp; diff confirmation**　Edits remain buffered in the active tab; switching tabs, leaving the page, or backgrounding with unsaved changes prompts before discarding. Field validation appears directly beside each input and expands its containing section automatically. When submitting source edits or when the server configuration changed in the meantime, a line-by-line diff is shown for confirmation first.

## <a name="models"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/nav-models-dark.svg" /><img src="docs/assets/en/nav-models-light.svg" width="29" align="absmiddle" alt="" /></picture> Model Management

The top three-column summary card houses the **Providers &amp; Models** entry point, followed directly by the **Function assignments** list. As you scroll up, the control row pins smoothly beneath the top bar so multi-select and **Advanced** tasks stay within thumb reach.

<p align="center">
  <a href="docs/assets/en/screen-models-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-models-dark.svg" /><img src="docs/assets/en/screen-models-light.svg" width="306" align="absmiddle" alt="Model Management main screen with the Providers &amp; Models summary card and Function assignments list" /></picture></a>
  <a href="docs/assets/en/screen-providers-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-providers-dark.svg" /><img src="docs/assets/en/screen-providers-light.svg" width="306" align="absmiddle" alt="Providers &amp; Models page displaying collapsible provider cards with connection test results and recessed model cards" /></picture></a>
</p>

**Task reordering &amp; quick sheets**　Expand any task card to view assigned models, drag the six-dot handle to change priority, swipe left to remove quickly, or long-press a row for batch removal. Trailing icon buttons open the **Status info** dialog and **Edit parameters** bottom sheet respectively.

**Collapsible provider cards &amp; grouped filtering**　Tap **Providers &amp; Models** to open the secondary management view, where each provider renders as a collapsible card with built-in connection tests and recessed model cards. Filtering by model name, ID, or type keeps results grouped by provider and expands matching cards automatically; tap a test result badge to inspect latency and response details.

**Long-press save capsule for profiles**　All changes commit together through the top-bar save capsule. **Long-press the save capsule** to open configuration profiles, save named presets, or archive your current setup before switching.

## <a name="chat"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/nav-chat-dark.svg" /><img src="docs/assets/en/nav-chat-light.svg" width="29" align="absmiddle" alt="" /></picture> MaiBot Chat

The conversation list separates **Chat with MaiBot** above **MaiBot Chat Streams**, with each external stream showing platform, chat type, and live status indicator. Open the tool drawer from the top-bar menu to search by group name, nickname, or platform, and tap the trailing gear icon to open **Stream Settings** for that session.

<p align="center">
  <a href="docs/assets/en/screen-chat-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-chat-dark.svg" /><img src="docs/assets/en/screen-chat-light.svg" width="318" align="absmiddle" alt="Session list split into interactive MaiBot Chat and external MaiBot Chat Streams" /></picture></a>
  <a href="docs/assets/en/screen-chat-room-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-chat-room-dark.svg" /><img src="docs/assets/en/screen-chat-room-light.svg" width="318" align="absmiddle" alt="Interactive chat room showing message bubbles, inline collapsible turn cards, and composer bar" /></picture></a>
</p>

**Immersive conversation &amp; inline turn cards**　Entering a chat automatically hides the bottom navigation bar to maximize reading space. In-progress turns appear as inline collapsible cards between message bubbles, expanding live progress and folding away once finished. Below the composer sit shortcuts for images, **My stickers**, and file uploads (shown automatically when enabled on the server). The centered avatar identity pill opens settings to change your avatar, display nickname, message preview privacy, and avatar loading toggles.

<details>
<summary><strong>Preview the live chat stream monitor</strong></summary>

The live monitor turns server events into collapsible timeline cards placed directly between message bubbles: fold them for clean reading, or expand along the rail to inspect reasoning summaries, tool arguments, and return values per round with one-tap navigation to the matching reasoning record.

Open the top-bar menu to glance at inline stats, or launch the three-tab bottom sheet to switch among **Stats**, **Context**, and **Subagents**. The toolbar also provides quick jump to the previous reply and clear-screen actions.

<p align="center">
  <a href="docs/assets/en/screen-chat-observe-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-chat-observe-dark.svg" /><img src="docs/assets/en/screen-chat-observe-light.svg" width="336" alt="Live chat stream monitor showing message bubbles and collapsible event timeline cards" /></picture></a>
</p>

</details>

## <a name="logs"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/nav-logs-dark.svg" /><img src="docs/assets/en/nav-logs-light.svg" width="29" align="absmiddle" alt="" /></picture> MaiBot Logs &amp; Reasoning Process

**MaiBot Logs** renders live entries on a full-screen dark oscilloscope panel and automatically tunes module label contrast against the background. Scrolling up pauses auto-follow and fades in a jump-to-bottom button in the corner; scrolling back down resumes following. Open **Filters and layout** to narrow by minimum level, time range, replay count, and module checkboxes, and switch between three wrap modes live:

<p align="center">
  <a href="docs/assets/en/log-layout-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/log-layout-dark.svg" /><img src="docs/assets/en/log-layout-light.svg" width="432" align="absmiddle" alt="Console layout panel showing three text wrapping modes alongside font size and line spacing sliders" /></picture></a>
  <a href="docs/assets/en/screen-logs-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-logs-dark.svg" /><img src="docs/assets/en/screen-logs-light.svg" width="268" align="absmiddle" alt="Full-screen dark scope displaying timestamps, level badges, module names, and log text" /></picture></a>
</p>

- **Auto wrap**　Wraps full messages cleanly to screen width for continuous reading.
- **Compact 3-line preview**　Truncates each entry to three lines; tap an entry to inspect the full message.
- **No auto-wrap**　Preserves original line breaks with smooth vertical and horizontal scrolling.

Both **Font size** and **Line spacing** sliders include plus/minus stepper buttons for precise adjustments on mobile screens. Clearing the screen only hides current entries in view and can be restored anytime; if new entries arrive while paused in the background, a top banner offers one-tap catch-up sync.

<details>
<summary><strong>Inspect reasoning traces &amp; replay workbench</strong></summary>

Tap any turn linked to a reasoning record inside a chat stream, or filter in **Reasoning Process** by stage, session, and tool name. Detail pages show **Overview**, **Context**, **Tools**, **Plain Text**, and sandboxed read-only **HTML** tabs dynamically based on what each record contains. Long contexts support role filtering, keyword search, and expand/collapse all. When exporting or copying JSON from the top bar, toggle **Anonymize Nicknames** to replace user names with placeholders.

<p align="center">
  <a href="docs/assets/en/screen-reasoning-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-reasoning-dark.svg" /><img src="docs/assets/en/screen-reasoning-light.svg" width="300" alt="Reasoning record detail page with tabs, metric cards, and expanded output section" /></picture></a>
  <a href="docs/assets/en/screen-replay-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-replay-dark.svg" /><img src="docs/assets/en/screen-replay-light.svg" width="300" alt="Reasoning replay workbench organizing Context Compose, Tool Definitions, and Model &amp; Parameters" /></picture></a>
</p>

Tap **Replay** to open the structured replay workbench. In **Context Compose**, drag items to reorder, mute individual entries, and switch between form and JSON source views. In **Tool Definitions**, inherit source tools, customize tool sets, or disable all tools. On the main card, configure target model, temperature, max tokens, and batch runs (1–20); completed batches summarize success rate and average latency inside a scope panel. Tapping **Run Replay** performs live model calls billed by your provider.

</details>

## <a name="learning"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/nav-learning-dark.svg" /><img src="docs/assets/en/nav-learning-light.svg" width="29" align="absmiddle" alt="" /></picture> Mai Learning

Expression cards group situation title, recessed style box, source info, and curation star in one clean layout, with swipe-left to delete and long-press for batch actions. Open **Quick review** for a three-card stacked deck with live progress designed for fast one-handed triage:

<p align="center">
  <a href="docs/assets/en/screen-expressions-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-expressions-dark.svg" /><img src="docs/assets/en/screen-expressions-light.svg" width="318" align="absmiddle" alt="Expression list card showing situation, style, source, timestamp, and curation star" /></picture></a>
  <a href="docs/assets/en/screen-learning-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-learning-dark.svg" /><img src="docs/assets/en/screen-learning-light.svg" width="318" align="absmiddle" alt="Three-card stack in Quick review with swipe gestures, progress counter, and action buttons" /></picture></a>
</p>

**Swipe up** for the next item and **swipe down** to revisit the previous one. In the **Uncurated (Random)** queue, **swipe right** to curate and **swipe left** to reject and delete. Cards tilt as you drag with stamp feedback, inline editing sits in the top-right corner, and matching buttons live below. Switch to **Curated (Latest)** at the top to review approved entries.

<details>
<summary><strong>Explore the learning hub, jargon glossary &amp; sticker gallery</strong></summary>

<p align="center">
  <a href="docs/assets/en/screen-learning-hub-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-learning-hub-dark.svg" /><img src="docs/assets/en/screen-learning-hub-light.svg" width="300" alt="Mai Learning hub showing three domain tabs, metric readouts, and quick tool cards" /></picture></a>
  <a href="docs/assets/en/screen-emojis-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-emojis-dark.svg" /><img src="docs/assets/en/screen-emojis-light.svg" width="300" alt="Emoji three-column grid showing thumbnails, formats, tags, and usage counts" /></picture></a>
</p>

**Mai Learning** opens with three tabs (**Expressions**, **Jargon**, and **Emojis**) summarizing counts and quick tools. Jargon supports searching by term or meaning, multi-condition filtering, and long-press batch tagging. Emojis switch between **3-col grid** and **Detail list**, allow inline animated playback, open a pinch-zoom full-screen lightbox on tap, and save straight to your phone gallery from the detail sheet.

</details>

## <a name="memory"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/nav-memory-dark.svg" /><img src="docs/assets/en/nav-memory-light.svg" width="29" align="absmiddle" alt="" /></picture> Long-Term Memory

Open **Long-Term Memory → Graph** for a full-screen grid canvas supporting pinch-to-zoom, panning, and double-tap centering. High-weight nodes render as pill labels while dense clusters collapse into dots to keep lines readable. Tap any node to highlight direct neighbors and edges, surface a lightweight preview bar at the bottom, and step hop by hop across adjacent relationships.

<p align="center">
  <a href="docs/assets/en/screen-graph-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-graph-dark.svg" /><img src="docs/assets/en/screen-graph-light.svg" width="316" alt="Knowledge graph canvas with zoom and center controls at the bottom" /></picture></a>
  <a href="docs/assets/en/screen-graph-detail-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-graph-detail-dark.svg" /><img src="docs/assets/en/screen-graph-detail-light.svg" width="316" alt="Three-tier evidence subgraph layered by source snippets, relation triples, and linked terms" /></picture></a>
</p>

Open **Evidence subgraph** from the bottom preview to switch into a three-tier layered view and trace any relationship back to its source snippets. Zoom, center, and **Back to Graph** stay pinned along the bottom bar; switch to the ranked list from the top bar and tap any item's locate button to focus that node on the canvas.

<details>
<summary><strong>Browse person profiles &amp; memory timeline</strong></summary>

<p align="center">
  <a href="docs/assets/en/screen-person-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-person-dark.svg" /><img src="docs/assets/en/screen-person-light.svg" width="300" alt="Person detail screen with summary card and Profile, Override, Evidence, and Aliases tabs" /></picture></a>
  <a href="docs/assets/en/screen-memory-events-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-memory-events-dark.svg" /><img src="docs/assets/en/screen-memory-events-light.svg" width="300" alt="Date-grouped memory timeline marking added and removed entries inline" /></picture></a>
</p>

In **Long-Term Memory → Profiles**, each person detail page pairs a top identity card with four tabs (**Profile**, **Override**, **Evidence**, and **Aliases**), rendering profile notes in a dedicated document box. In **Long-Term Memory → Timeline**, a vertical timeline groups entries by date with chat, time, and category filters; cards mark additions and removals inline with `+` and `−` and expand to full diffs with direct links to the referenced objects.

</details>

## <a name="panel"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/nav-panel-dark.svg" /><img src="docs/assets/en/nav-panel-light.svg" width="29" align="absmiddle" alt="" /></picture> Panel settings

MaiPanel ships two visual styles, **Millennium** and **Original**, built on the same component library and five surface roles (Shell, Panel, Screen, Scope, Keycap). Switching updates icon contours, typography, motion timing, and touch feedback together:

- **Millennium**　Fine-speckled chassis and raised panels, recessed gridded input screens, dark oscilloscope readouts, segmented LED meters, and keycaps with physical depth. Pressing depresses the keycap top without ripple feedback, paired with square-corner icons, Departure Mono pixel headings, and JetBrains Mono text.
- **Original**　Material 3 rounded cards, subtle elevation, continuous progress bars, circular slider thumbs, rounded icons, and ripple feedback, plus optional wallpaper dynamic color on Android 12 and newer.

<p align="center">
  <a href="docs/assets/en/themes-materials-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/themes-materials-dark.svg" /><img src="docs/assets/en/themes-materials-light.svg" width="960" alt="Side-by-side comparison of Millennium and Original styles across cards, inputs, meters, sliders, bubbles, bottom navigation, and five surface roles" /></picture></a>
</p>

Open **Panel settings → Appearance** to switch styles with a live preview swatch at the top. Both styles support Light, Dark, Follow system, and automatic adaptation to Android high contrast. [Preview Maibot settings in Original style](docs/assets/en/screen-settings-original-light.svg)

### Background connection &amp; alerts

By default, MaiPanel pauses WebSocket in the background to conserve battery and reconnects immediately when you return. To keep receiving alerts while the screen is locked, open **Panel settings → Realtime and background** and follow the guided checklist:

1. Expand **System readiness** and complete **Notification permission**, **Disable battery optimization**, and **Allow background running**. Status re-checks automatically when you return to the app.
2. Once all three show **Ready**, **Keep WebSocket connected in background** unlocks below.
3. Under **Background subscriptions**, toggle **Chat with MaiBot Messages**, **MaiBot realtime logs**, or **Chat Stream Live Monitor** as needed.

<p align="center">
  <a href="docs/assets/en/screen-readiness-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/screen-readiness-dark.svg" /><img src="docs/assets/en/screen-readiness-light.svg" width="332" align="absmiddle" alt="System readiness checklist transitioning from Action needed to Ready and unlocking the background keep-alive switch" /></picture></a>
</p>

In **Panel settings → Notifications**, tune per-module system notification channels and the in-app top alert banner independently. In **Panel settings → App updates**, switch between **Stable** and **Nightly** channels, probe GitHub mirrors, and drag to reorder priority.

<details>
<summary><strong>Manage &amp; export local records</strong></summary>

Open the app menu and choose **Storage** to inspect device usage and per-instance storage domains, compact SQLite databases in one tap, and set retention days and record caps per domain. Filter by keyword, time range, or status and export as `JSON Lines (.jsonl)`, `JSON (.json)`, or `CSV (.csv)`.

</details>

<p><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/footer-brand-dark.svg" /><img src="docs/assets/en/footer-brand-light.svg" width="50%" alt="MaiPanel · Kotlin and Jetpack Compose" /></picture><a href="https://github.com/ChinoKou/MaiPanel/issues"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/footer-feedback-dark.svg" /><img src="docs/assets/en/footer-feedback-light.svg" width="25%" alt="Feedback" /></picture></a><a href="#top"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/en/footer-top-dark.svg" /><img src="docs/assets/en/footer-top-light.svg" width="25%" alt="Back to top" /></picture></a></p>

<sub>License　<a href="LICENSE">GNU GPL v3</a><br />Third-party　<a href="THIRD_PARTY_NOTICES.md">Open-source &amp; asset notices</a></sub>
