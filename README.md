# MonoGlass
Native Kotlin + Compose editor with RemoteViews home-screen widgets.

## Install
Download MonoGlass.apk from [Releases](https://github.com/larroldxii/MonoGlass/releases/latest). Android 8.0+. Automated development releases are not intended for Play Store distribution. A persistent signing key must be configured in private repository secrets; without it, upgrades may require reinstalling and remove local presets.

## Gallery and appearance
Search is at the top of the gallery, and the filter button changes gallery density or previews cover and unfolded layouts together. Add to home screen places a design as it is. Designs that need something first, such as a photo, a date or calendar access, open in the editor and say what is missing. Tap a widget to edit it, tap a heart to save a favorite, and use the ⋯ menu to preview or compare.

Settings is split into sections: Appearance, Widgets, Calendar, Music and home, Backups, Updates, Help and Advanced. Search looks through all of them. Appearance lets you choose a preview wallpaper, default gallery style, and adaptive contrast for new templates. Widgets has the preferred Fold display. Original keeps each template’s finish. Preview scenes stay inside the app. Your saved designs and installed widgets keep their existing settings.

Choose Nocturne in the gallery for eight widgets on deep black glass, each with separate square and wide layouts. Nocturne is also a surface preset, so you can apply it to any design.

The main gallery widgets use the Flat look: plain near-black cards with small corners, one bold reading, white line icons and open space. Flat is also a surface preset.

App list shows four apps with their names, or up to six in its other designs, and App grid shows nine icons, or ten when the widget is wide. Choose the apps together under Content. Apps with a themed icon show it in white, and other icons are shown without color. Under Icons you can switch to Phone icons, which uses the icons your phone gives to apps, or to an installed icon pack. On Samsung phones, Phone icons should include icons applied with Theme Park.

The gallery opens on 83 selected designs. The rest are in Archive, the last category, and search looks through every template. Collections stay complete, and your favorites and recent templates still include archived designs.

New widgets choose their layout by shape. A wide, short widget uses the wide layout at ordinary phone widths, and a widget one row tall gets a one-row layout with full-size text. Widgets you already placed keep their layout. To change this for a widget, open Compare layouts under Layout in the quick editor and use Fit short landscape widgets or One-row layout.

New widgets are set in DM Sans, which ships with the app under the [SIL Open Font License](app/src/main/assets/licenses/DM-Sans-OFL.txt). Placed widgets keep their font, and you can pick any font per layer. Live clocks are the exception: Android does not let a home screen load another app's fonts, so clocks use the phone's own font there and in previews.

Previews use the size a widget has on the home screen. Launchers often give a 2×2 widget a space taller than it is wide, so its card is drawn square in the middle of that space. New designs open at 2×2, and editing a placed widget shows **On home screen**, its real size.

The quick editor has four tabs. Style has the ten surface presets, corners, transparency and personal styles, with less common settings under Fine tuning. Content edits widget data. Layout has size previews and the element list. More has stacks and automatic changes. Undo, Compare, Versions and Live on home are in the row under the preview.

The clock that opens the gallery has its own layout for 2×1, 2×2, 4×1, 4×2 and 4×4 widgets. Under Content, **Clock design** switches between Week, Column and Split. Resize the widget and the layout follows. The weather widget does the same with Now, Hours and Range under **Weather design**, and the battery widget with Level, Ring and Cells under **Battery design**. Orbit, the analog clock, has Hands, Orbit and Numbers under **Clock design**. System monitor has Lines, Rings and Tanks under **Monitor design**, and Month at a glance has Grid, Today and Dots under **Month design**. Until then, the countdown, has Number, Ring and Fill under **Countdown design**, and its ring or fill starts on the day you choose the date. Photo frame keeps its original look as Frame and adds Full, Print and Date under **Photo design**. The Vinyl player keeps its look as Classic and adds Deck, Sleeve and Close-up under **Player design**. The Daily dashboard keeps its look as Classic and adds Tiles, Headline and Morning under **Dashboard design**. The Upcoming agenda keeps its look as Classic and adds Next up, List and Day plan under **Agenda design**. Today's checklist keeps its look as Classic and adds Big list, Ring and One thing under **List design**. Across the world keeps its look as Classic and adds Home first, Dials (Android 12 and later) and Day lines under **Clock design**. Photo mosaic has Classic, an even grid or a filmstrip, and Lead, with one large photo, under **Mosaic design**. Usage today keeps its look as Classic and adds Total, Apps and Week under **Screen time design**. Quick controls keeps its look as Classic and adds Tiles, Round and Main under **Button design**, with room for up to six settings pages. Room dashboard keeps its look as Classic and adds Tiles, Climate and Lights under **Room design**. App list keeps its look as Classic and adds Names, Cards and Main under **List design**, with room for up to six apps. App grid keeps its look as Classic and adds Tiles, Labels and Main under **Grid design**, with room for up to twelve. Text, under Create, keeps its look as Classic and adds Centered, Bar and Card under **Text design**. Now playing and Turntable share Cover, Record and Wave under **Player design**. While music plays, the record turns and the wave moves on the home screen in a short loop, which you can turn off with Home screen motion. Larger battery layouts show one paired Bluetooth LE accessory that shares its charge, chosen under Content, and memory or storage when there is none. If you move a layer in the editor, your positions are used at every size instead. Widgets you already placed keep their design.

## Taps and updates
A tap on a widget opens the app that matches what you tapped: alarms for a clock, battery settings for the battery, your calendar for a date or month, your player for album art, and screen time for usage. Anything you chose yourself under Tap action still comes first, and photos and text open the editor. Turn this off for a widget with Tap opens the matching app under Content. To edit a widget, open it from Library.

Battery widgets update when you plug in, and calendar widgets update when an event changes. While the app is running, battery widgets also follow the charge level and unplugging. Android does not wake a closed app for those two, so otherwise they update on the regular schedule.

Under Calendar in Settings you can choose which calendars widgets show and the day the week starts. Both apply to every widget.

## Create
Create starts a widget by type. Each of the twelve types shows a preview in the Flat look and opens in the quick editor. A new widget becomes a draft once you change something, and a discarded draft can be brought back with Undo until you leave the page. The earlier glass widgets, including the app grid with up to 12 apps, are under Classic widgets.

## Backups
Library shows the widgets on your home screen and every saved design with a preview. Search looks at names, folders and what a design contains, such as weather or music. The ⋯ menu on a design adds it to the home screen, duplicates, moves, shares or deletes it. Moving, restyling in bulk and deleting can be undone until you leave the page. Recently deleted keeps designs until you restore or erase them.

MonoGlass keeps two automatic backups inside the app, which are removed if you uninstall it. In Settings, open Backups and choose a backup folder to also save a copy outside the app after changes. It keeps the last three days. To restore on another phone, import the newest file from Settings.

## Editor
Templates for clocks, photos, battery, weather, music, app lists and grids. Custom canvas with up to 24 movable/resizable layers, undo/redo, zoom, pan, snapping, alignment, grouping, independent properties and local font/icon imports. Save, duplicate, import/export and manage installed widgets. If direct adding fails, long-press your launcher home screen, choose Widgets → MonoGlass and select a saved preset.

## Phase 7: advanced visuals
- Canvas Studio → Widget → Glass effects: reflection highlight, simulated frost grain, inner shadow, adjustable colored edge glow. This does not read or blur the live wallpaper.
- Shape layers: six geometries, gradient fills, outlines, shadows and glow. Text layers support shadows, glow and outlines. Photo, artwork, GIF and icon layers support masks, crop zoom/offset and outlines.
- Icon layers: 24 built-in monochrome icons, tint and tile backgrounds, individual PNG/SVG imports and reusable local icon sets (up to 128 icons). Supported self-contained SVGs are rasterized to PNG; scripts, external resources and unsupported SVG structures are rejected. Installed third-party Android icon-pack APKs are not supported.
- GIF layers: import animated GIFs up to 512×512, 8 MB and 120 seconds. The editor animates at up to 8 preview frames per second; the launcher uses the first frame. GIF files referenced by designs are included in archive backups/shares.
- Album art: optional circular mask and spinning editor preview. Music bars provide a decorative playback-state animation, not audio-reactive measurements. Home-screen animation is static.
- New Glass reflections and Vinyl player templates. The regression suite covers new visual setting persistence and GIF validation.
- Backups contain referenced imported assets, not the unused local icon library. True wallpaper blur, live audio spectrum and continuous home-screen animation remain outside this implementation.

## Phase 5: library and portability
- Create, Gallery, Library and Settings tabs. Nine editable templates covering clocks, music, calendar, system metrics, weather, photo and smart-home controls.
- Filter by folder; move designs from Library or set a folder in the editor. Four studio themes and optional widget palettes.
- Share a design as a ZIP archive with referenced images, slideshow photos, fonts and icons. Shared copies remove weather coordinates, URL actions and HA entity IDs; inspect text and images before sharing.
- Settings → Create backup saves the library, separate installed designs, referenced assets and theme. Restore merges designs as new copies; it does not recreate launcher positions or restore HA tokens. Import shared archives via Library → Import. Maximum 250 designs and 128 MB of assets per archive.
- Screens at least 600 dp wide use a side-by-side canvas and properties layout plus a three-column gallery. Narrow displays retain stacked layout. This is width-responsive, not hinge-aware.
- [Persistent APK signing setup](SIGNING.md) requires repository owner to set the two Actions secrets once.

## Phase 4: advanced elements
In Custom → Add layer:
- Analog clock: native hour/minute hands; custom tint on Android 12 or newer.
- Calendar: current month, today highlighted. The week starts on the day chosen in Settings.
- Countdown: pick the target date on a calendar.
- Ring: battery, track progress, RAM or internal storage usage; adjustable thickness and optional percent label.
- System info: RAM, internal storage, battery level/temperature, charging status, uptime. No root permissions required.
- Weather: search for a city or enter coordinates, then choose temperature, feels like, condition, humidity, wind, high/low or rain chance. New weather widgets start with your last location. Units follow your region, or pick °F or °C yourself. A reading more than two hours old is dimmed and marked with its age. Data and city search from Open-Meteo; review service terms before commercial use.
- Slideshow: choose up to 20 local images, reorder and select 15–120 minute interval.
- Artwork accent: enable per rendered layer in Style. Requires a media session with album art and notification access.
- HA control: select light/switch toggle, script or scene and entity ID. Open Home Assistant connection, enter HTTPS origin and long-lived access token. Token encrypted via Android Keystore and excluded from JSON. Tapping the installed widget opens a confirmation dialog before sending a REST service call. No plain HTTP or self-signed TLS support.

Native clock layers update in the launcher. Other data and slideshows refresh periodically through WorkManager, subject to Android battery restrictions; music progress also refreshes via the notification listener. Layout exports exclude image and font bytes and credentials. The preview approximates launcher sizing. Device testing is required; true wallpaper blur, calendar events, SVG and full icon packs are not implemented.

Clocks, agendas, forecasts and world clocks follow the phone's 12 or 24-hour setting.

Merging to main publishes a release only after the unit tests, both emulator display sizes and a launch check of the optimized APK pass. `gradle :app:assembleRelease` builds that APK.

Build locally with Android SDK 35, JDK 17 and Gradle 8.11.1.
