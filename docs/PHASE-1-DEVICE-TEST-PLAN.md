# Phase 1 device test plan

Run on API 26, 31, 33, 34 and one current Android release. Record device model, OS build, test date, expected result, actual result and pass/fail for every row. No row is passed until observed on a real device/emulator.

| Area | Test | Expected result |
|---|---|---|
| Clock | Toggle 12/24-hour and seconds | Display changes correctly and survives app restart |
| Clock | Enable Bangla digits | Clock digits render as Bengali numerals |
| Theme | Toggle light/dark | All screens remain legible; selection survives restart |
| DataStore | Upgrade with existing SharedPreferences | Existing clock/theme preferences migrate without loss |
| Alarm | Schedule a future one-shot alarm | Room row appears and alarm notification is delivered |
| Alarm | Select weekdays and schedule repeat | Only selected local weekdays fire; next occurrence is scheduled after each firing |
| Alarm | Tap five-minute snooze notification action | A separate one-shot reminder fires five minutes later |
| Alarm | Reboot before scheduled alarm | Receiver restores the still-active alarm |
| Alarm | Change device time/time zone | Active alarm is recalculated to intended local clock time |
| Alarm | Deny exact-alarm access on API 31+ | Inexact fallback is used; no exactness claim is shown |
| Notification | Deny POST_NOTIFICATIONS on API 33+ | App remains usable and explains notification limitation |
| Timer | Start, pause, resume, reset | Remaining duration is correct at each transition |
| Timer | Use ongoing notification pause/stop actions | App UI, SharedPreferences and Room state stay consistent |
| Timer | Kill app process while running, reopen | Remaining time derives from persisted deadline/Room record |
| Timer | Reboot while running | Expiry is restored or expired state is handled once |
| Stopwatch | Start, lap, pause, resume, reset | Elapsed time and Room-backed lap ordering are correct |
| Stopwatch | Change wall clock while running | Elapsed time is unaffected |
| Stopwatch | Reboot while running | Stale monotonic session is safely stopped; accumulated time is retained |
| Database | Upgrade existing v1 database | Room migrations 1→2→3 preserve alarms/laps and add timer/repeat fields |
| Privacy | Inspect merged manifest | No INTERNET permission |
| Accessibility | TalkBack, 1.3x/2.0x font scale, reduced motion | Controls remain reachable/readable; no clipped critical controls |

Do not mark a row passed without recording the actual device result. This plan is not itself evidence that tests have passed.
