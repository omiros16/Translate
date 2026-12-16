# Design contract (UI)

Written before the UI rewrite (anti-ui-slop). The screens follow it; change
this file first if the design changes.

## Who and what

- **User:** one person, on their own phone. They installed the app to stop
  endless short-video feeds and want to forget about it once it runs.
- **The one question every visit answers:** "Is protection running? If
  not, what do I tap?"
- **Not a goal:** gamification. No levels, XP, badges or achievements. The
  streak stays because it is a plain fact (days in a row with protection on).

## Screens

| Screen | Primary action | Content |
|---|---|---|
| Setup (first run, one page) | Allow accessibility | What it does; the disclosure; the accessibility step with live status and the phone's settings path; the "restricted setting" note for APKs installed outside a store; notifications; battery and (Xiaomi) Autostart. |
| Home | Fix protection when it is not running | Status card; today's blocks per app; streak; curtain time; 7-day chart; busiest hour; recent blocks. |
| Apps | Choose a mode per app | Per app: on/off, Balanced/Strict with a one-line summary, "What is covered", and for Instagram "Open in Messages". |
| Settings | Keep protection alive | Accessibility, notifications, battery, Autostart, troubleshooting log, about. |

Three tabs in a bottom navigation bar: Home, Apps, Settings.

## Required states

- Protection: **running**, **off**, **on in Settings but not running**
  (HyperOS), **disclosure not accepted yet**, **every app switched off**.
- App: **installed / not installed** (dimmed, no controls), **on / off**
  (turning off asks first, because it resets the streak).
- Stats: **no blocks yet** (empty state with what will appear), **data**.
- Permissions: granted / not granted for notifications (Android 13+) and
  battery; Autostart only on phones that have it.
- Troubleshooting log: **off**, **on and empty**, **on with entries**,
  **copying** (button disabled), **copied** (confirmation),
  **delete** (asks first).

## Tokens

Dark only, matching the splash screen and the curtains drawn over
Instagram and YouTube.

| Token | Value | Use |
|---|---|---|
| background | `#070A12` | window, splash, launcher icon |
| surface | `#121826` | cards |
| surfaceHigh | `#1A2233` | selected option, chips |
| outline | `#263043` | card borders, dividers |
| text | `#E8EDF5` | primary text |
| textMuted | `#9AA6B8` | secondary text |
| accent | `#5EE7F2` | buttons, links, selected state; same as the curtains' "still open" line |
| onAccent | `#04222A` | text on accent |
| good | `#4ADE80` | running (always with an icon and a word) |
| warning | `#F5B83D` | needs attention (always with an icon and a word) |
| bad | `#F87171` | off (always with an icon and a word) |
| chart | `#2AA9B8` | 7-day bars (passes the dataviz validator: dark band and 3:1 on surface) |

Type: Material 3 defaults (Roboto, Greek included). Hero number 44sp.
Cards: 16dp radius, 1dp outline, 16dp padding. Spacing scale 4/8/12/16/24.

## Copy

- Greek when the phone is in Greek, English otherwise.
- Say what happens, in plain words. No "shield", "cyber" or "zen".
- Curtain time is called curtain time, never "time saved".
