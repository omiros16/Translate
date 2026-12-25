# Design contract (UI)

The screens follow this file; change it first if the design changes.

## Idea

The app draws a curtain over endless feeds, so the app looks like a curtain.
Home and Setup open with one: drawn while protection runs, half open when
Android stopped it, pulled aside with the feed showing when it is off. It moves
only when that state changes. It is the only decoration; the words under it say
the same thing. Everything else is plain text on the wall colour, set apart by
space. A panel is used only for something that asks for a decision (battery,
the lock).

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
| Home | Fix protection when it is not running | Curtain and status; today's blocks per app; streak; curtain time; 7-day chart; busiest hour; recent blocks. |
| Apps | Choose a mode per app | Per app: on/off, Balanced/Strict each with what it does, "What is covered", and for Instagram "Open in Messages". The lock. |
| Settings | Keep protection alive | Accessibility, notifications, battery, Autostart, troubleshooting log, about. |

Three tabs in a bottom navigation bar: Home, Apps, Settings.

## Required states

- Protection: **running**, **off**, **on in Settings but not running**
  (HyperOS), **disclosure not accepted yet**, **every app switched off**.
- App: **installed / not installed** (dimmed, no controls), **on / off**
  (turning off asks first, because it resets the streak).
- Lock: **off**, **asks first** (says it cannot be undone and what it cannot
  lock), **on** (a lock replaces both switches; modes can still change).
- Stats: **no blocks yet** (empty state with what will appear), **data**.
- Permissions: granted / not granted for notifications (Android 13+) and
  battery; Autostart only on phones that have it.
- Troubleshooting log: **off**, **on and empty**, **on with entries**,
  **copying** (button disabled), **copied** (confirmation),
  **delete** (asks first).

## Tokens

Dark only: it is opened at night and over black curtains.

| Token | Value | Use |
|---|---|---|
| background | `#0F2A26` | wall: window, splash, launcher icon |
| raised | `#1B3D36` | panels, dialogs, selected tab, the feed behind the curtain |
| outline | `#3B6056` | curtain rail, chart baseline |
| text | `#F1EFE4` | primary text |
| textMuted | `#ABC0B6` | secondary text |
| accent | `#E3A93C` | curtain fabric, buttons, links, selected state; "still open" line on the curtains over Instagram and YouTube |
| accentDim | `#A07A34` | button outlines, days not selected in the chart |
| onAccent | `#14211B` | text on accent |
| good / warning / bad | `#8FD9AC` / `#FFBE98` / `#FF8D75` | state, always with an icon and a word |

Type: Commissioner (Greek and Latin drawn together, OFL), bundled. Titles use its
flared bold; text uses regular and semibold. Sizes 31/20/17/15/13.
Spacing 32 between sections, 12 inside, 20 at the sides. Everything is left
aligned.

## Copy

- Greek when the phone is in Greek, English otherwise.
- Say what happens, in plain words. No "shield", "cyber" or "zen".
- Curtain time is called curtain time, never "time saved".
