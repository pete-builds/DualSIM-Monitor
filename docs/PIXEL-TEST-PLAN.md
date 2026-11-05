# Pixel dual-eSIM test plan

Goal: confirm on a real phone (Google Fi + Red Pocket on AT&T) what the emulator cannot. Takes about 15 minutes. Note pass or fail for each step; screenshots of the status bar help.

## Setup
1. `adb install -r app-debug.apk`, open the app, tap **Grant** (phone state and notifications).
2. Add the **Data SIM** tile.
3. In the app, confirm there are two cards. Expected: one named *Google Fi* (blue) and one named *AT&T* (green) with the carrier line showing *Red Pocket* if Android reports it.
   - If a card is grey with a different name, recognition missed. Tap **Rename**, set the name and letter (F or A), and tell me the "carrier" line text so I can add it to the matcher.

## Cases
| # | Do this | Expect |
|---|---|---|
| 1 | Settings > Network > SIMs > set mobile data to **Google Fi** | Status bar shows **F**; notification turns blue; tile subtitle "Google Fi"; the Fi card says "Carrying data (preferred)" |
| 2 | Switch mobile data to **Red Pocket** | Status bar changes to **A** within a few seconds; notification green; the AT&T card says "Carrying data (preferred)" |
| 3 | Turn Wi-Fi on | Dashboard "Internet right now" says Wi-Fi; the letter does not change (the data SIM is still the active one) |
| 4 | Turn Wi-Fi off | Internet shows cellular with the SIM name |
| 5 | Turn mobile data off | Letter becomes **?** and the title says no SIM is carrying data (record what Android reports) |
| 6 | Enable "Use mobile data from other SIM when no signal" if offered, then weaken the preferred SIM (airplane mode on, then Wi-Fi off, or a dead spot) | If Android switches, the letter follows the active SIM and the dashboard says the preferred SIM differs |
| 7 | Disable one eSIM | One card only, no crash; the dashboard says only one SIM is active |
| 8 | Re-enable it | Second card returns without restarting the app |
| 9 | Reboot, do not open the app | The notification returns on its own within about a minute |
| 10 | Revoke Phone permission in App settings, reopen | A "Permissions needed" card; the letter is **?** |
| 11 | Swipe the notification away, then switch data SIM | The notification reappears with the new letter |
| 12 | Check signal bars and 5G/LTE on each card against the system status bar | Roughly matches; blank values read "not reported" |
| 13 | Check battery use after a day (Settings > Battery > DualSIM Monitor) | Negligible (callbacks only) |

## Report back
Which cases failed, plus the text of the *carrier* line on each card.
