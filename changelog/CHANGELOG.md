# robFX changelog

Newest first. Each "## version" section is used for that version's GitHub release notes
and for "What's new" on the app's About tab, so write it for people, not for developers.

## 1.10.0
- Fixed: opening another pair could briefly draw its rate on the end of the previous pair's chart, and on a slow connection the wrong chart could stay.
- Fixed: the weekly change in Markets and on widgets stopped at yesterday's rate. It now includes today's move, like the converter.
- Fixed: the week lines and the chart went stale if the app stayed open for days or was started offline.
- Fixed: an update could install, and close the app, while you were using it. It now waits until you've left.
- Fixed: typing after "=" starts a new number instead of adding digits to the result.
- The chart now leads with how far the rate has moved, in percent and in money. Touch the line to see any day's rate.
- Markets: pull down to refresh, and put pairs in your own order with the arrows in edit mode.
- Alerts can be set for any pair in Markets without opening it first, show how far they have to go, and tell you if notifications are off.
- Tap the rate line in the converter to read it the other way round.

## 1.9.8
- FloatRates now counts as a once-a-day source, like the ECB. It turned out to update only once a day, so treating it as live could pull the rate back towards yesterday's after a move.

## 1.9.7
- Widgets: make a single-pair widget taller and it shows a full chart with values, dates and the starting line, following Settings → Chart.
- Updates install more reliably in the background: a download that gets interrupted starts again instead of sticking at 100%, and from Android 12 most updates need no tap at all.
- After an update installs in the background, a notification tells you which version you're now on.
- A downloaded update is checked against robFX's own signing key before it's installed.

## 1.9.6
- The chart now has dates along the bottom: days for a week, weeks for a month, months for 3 and 6 months, quarters for a year and years for 5 years, each with a faint guide line.
- A dashed line marks where the range started, so you can see how far the rate has moved from it.
- New Chart section in Settings to switch value labels, date labels and the starting line on or off.

## 1.9.5
- The chart now has labelled gridlines at round values (for example 0.64, 0.66, 0.68), so you can read a rate off the line at a glance. The small chart keeps its high and low labels.

## 1.9.4
- Fixed: after a sharp move during the day, the rate could lag the market. On 10 Dec AUD fell 1% in the afternoon, and the once-a-day sources outvoted the live ones, leaving AUD/HKD about 0.5% high. While at least two live sources are current, they now decide the rate on their own.
- Settings → Data sources marks a daily source as "not used while live sources are current".

## 1.9.3
- Added Wise's live mid-market rate as a sixth source. It updates every minute and counts as one vote among several, for the pairs you use: the converter, Markets and your alerts.

## 1.9.2
- Added FloatRates as a fifth source, so two sources follow the market through the day.
- New amber "Delayed" status when even the newest rates are over 6 hours old while markets are open (not at weekends, when Friday's close is the latest rate).
- Settings → Data sources shows how old each source's numbers are, and marks a source left out for being behind.

## 1.9.1
- Fixed: rates could be a day behind. Two of the three sources were still serving the previous day's rates while AUD/HKD had moved 1%, and the app showed their median (5.20 instead of 5.15) while saying the sources agreed.
- Added Coinbase as a fourth source. It follows the market through the day, unlike the once-a-day feeds.
- A source whose data is more than 18 hours behind the freshest one is now left out of the rate, and the update time shows when the numbers were set, not just when they were downloaded.
- Currency-API is read from its own always-fresh mirror first, not a CDN copy that could be a day old.
- The chart now ends at the live rate, so its last point and change match the rate above it.

## 1.9.0
- In other currencies: from the converter's ⋮ menu, see your amount in a list of currencies at once. Add or remove currencies; tap one to convert into it.
- Export rate history: daily ECB rates for the pair as a CSV file, for the past month, quarter or year, calendar years, and Australian (Jul–Jun) and Hong Kong (Apr–Mar) financial years. Weekends and holidays use the last published rate and say which day it came from.
- Move alerts: get notified when a pair moves a set percentage either way.
- Keep watching: an alert can stay on after it fires. A target alert fires again once the rate has come back and crosses again; a move alert watches for the next move from where it ended.
- Markets shows a banner when no rate source can be reached, with how old the rates are and a Retry.
- The converter's settings button now lives in the ⋮ menu, which keeps the top bar uncluttered.

## 1.8.0
- Rate alerts: a target the rate has already passed is no longer accepted (it used to fire on the very next check). The direction follows the target you type, and comma decimals work.
- Alerts are now also checked whenever the app refreshes rates, not only every 30 minutes in the background.
- A fired alert shows the rate and date it hit; one you switched off by hand says "paused". Re-arming clears it.
- Tapping an alert notification opens that pair; tapping the update notification opens the update, ready to install.
- Saved rates are written safely, so a crash mid-save can't lose them.

## 1.7.5
- Tapping the "update available" banner now opens straight to the update: it is the first thing on the screen, titled "Update available", and the Update button pulses so the next step is obvious.

## 1.7.4
- Chart high and low labels now sit on the side away from the line, so they never cover it.
- Slightly shorter keypad keys on phones, giving the chart about 25dp more height.

## 1.7.3
- Small charts are easier to read: the line is coloured green or red by direction, and the high and low are labelled on the chart itself.
- With the keypad open, the chart header takes one line instead of two, giving the line more height.
- Update times now include the date ("21 Nov 2026 10:07"), so a screenshot always shows when it was taken.

## 1.7.2
- Tapping a field selects it: the next number you type replaces what was there. The selected value is highlighted.
- Operators and backspace still carry on from the existing value, so 5 then + 2 works as before.
- Unit price: tap a unit price to change the currency everything is compared in (same as "In ..." at the top).

## 1.7.1
- Unit price, Count: size defaults to 1, so a price alone is enough to compare.
- Unit price: "Clear" is now "Save & Clear", which is what it does.

## 1.7.0
- New About tab: what robFX does, what's new, and how to get in touch.
- Releases now publish themselves, with these notes, whenever a new version lands.

## 1.6.0
- Decimals settings for rates, converted amounts and unit prices (Settings, Decimals).

## 1.5.1
- Widgets: choose how many decimals each widget shows (2 by default).

## 1.5.0
- Three widgets, each configured on its own: Single pair, Watchlist and Quick convert.
- Per widget: theme, transparency, flags, change, updated time, change period and tap action.

## 1.4.0
- Every screen adapts to small phones, large fonts and landscape.
- Tapping an amount in the converter brings back a folded keypad.

## 1.3.2
- Recently used names and tags are always offered when naming items.

## 1.3.0
- Unit price: name each item, for example by shop, and see it in the verdict.

## 1.2.2
- Unit price: tapping a field opens the keypad.

## 1.2.1
- Fixed a freeze when opening Unit price on a slow connection.
- Diagnostic report in Settings for bug reports.

## 1.2.0
- Unit price: tag comparisons and find them again in history.

## 1.1.0
- New Unit price tab: compare shop items by price per unit across weight, volume, length and count.

## 1.0.4
- Targets Android 17. Markets sorting. Layout for tablets and landscape.

## 1.0.3
- Automatic updates from GitHub releases.

## 1.0.0
- First release: currency converter with rates cross-checked across three sources, charts, alerts and a widget.
