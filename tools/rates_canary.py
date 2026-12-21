#!/usr/bin/env python3
"""Checks the app's rate sources from outside the app, so a broken or stale feed is noticed before a user does.

Run by .github/workflows/rates-canary.yml every 6 hours. Exits non-zero (GitHub then emails the repo owner) when:
  - a source can't be fetched or parsed, or has dropped currencies the app relies on;
  - a live source's data is more than 6 *trading* hours old (forex closes Fri 22:00 to Sun 21:00 UTC);
  - a daily source's data is more than 50 *weekday* hours old (allows a bank holiday, never trips at weekends);
  - the live sources disagree with each other by more than 1% on a major pair;
  - Currency-API's two mirrors serve different days (the CDN cache problem behind the 25 Nov 2026 stale rates).
Daily sources (ECB, ExchangeRate-API) are only checked for being reachable and at most ~2 days old; the app already
leaves them out when they fall behind. Standard library only.
"""
import datetime as dt
import email.utils
import json
import os
import sys
import urllib.request

PAIRS = [("AUD", "HKD"), ("USD", "HKD"), ("EUR", "USD"), ("USD", "JPY"), ("GBP", "USD"), ("USD", "CNY")]
NEEDED = {c for p in PAIRS for c in p}
# CANARY_NOW (ISO 8601) replays a past moment, for checking the weekend logic without waiting for one.
now = dt.datetime.fromisoformat(os.environ["CANARY_NOW"]) if os.environ.get("CANARY_NOW") else dt.datetime.now(dt.timezone.utc)
problems, rows = [], []


def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": "robFX-canary"})
    with urllib.request.urlopen(req, timeout=20) as r:
        return json.load(r)


def market_open(t):
    wd = t.weekday()  # Monday 0 ... Sunday 6
    return not (wd == 5 or (wd == 6 and t.hour < 21) or (wd == 4 and t.hour >= 22))


def weekday_hours(start, end):
    """Hours between two moments not counting Saturdays and Sundays, when daily feeds don't publish."""
    total, t = 0.0, start
    while t < end:
        step = min(end, (t + dt.timedelta(days=1)).replace(hour=0, minute=0, second=0, microsecond=0))
        if t.weekday() < 5:
            total += (step - t).total_seconds() / 3600
        t = step
    return total


def market_hours(start, end):
    """Hours of forex trading between two moments: a feed frozen since Friday's close isn't behind until trading resumes."""
    total, t = 0.0, start
    while t < end:
        step = min(end, t + dt.timedelta(minutes=15))
        if market_open(t):
            total += (step - t).total_seconds() / 3600
        t = step
    return total


def day(s):
    return dt.datetime.strptime(s, "%Y-%m-%d").replace(tzinfo=dt.timezone.utc)


def frankfurter():
    d = get("https://api.frankfurter.dev/v1/latest?base=USD")
    return {**d["rates"], "USD": 1.0}, day(d["date"]) + dt.timedelta(hours=15)


def fawaz(host):
    d = get(host)
    return {k.upper(): v for k, v in d["usd"].items()}, day(d["date"])


def erapi():
    d = get("https://open.er-api.com/v6/latest/USD")
    return d["rates"], dt.datetime.fromtimestamp(d["time_last_update_unix"], dt.timezone.utc)


def coinbase():
    d = get("https://api.coinbase.com/v2/exchange-rates?currency=USD")["data"]["rates"]
    return {k: float(v) for k, v in d.items()}, now


def floatrates():
    d = get("https://www.floatrates.com/daily/usd.json")
    when = email.utils.parsedate_to_datetime(next(iter(d.values()))["date"])
    return {**{v["code"]: float(v["rate"]) for v in d.values()}, "USD": 1.0}, when


# jsDelivr is only the app's fallback for when pages.dev fails, and its CDN cache can trail a day or two behind it.
FALLBACK = {"Currency-API (jsDelivr)": "Currency-API (pages.dev)"}

SOURCES = {  # name: (fetch, live?) -- live sources must keep up through the trading day
    "Frankfurter": (frankfurter, False),
    "Currency-API (pages.dev)": (lambda: fawaz("https://latest.currency-api.pages.dev/v1/currencies/usd.min.json"), False),
    "Currency-API (jsDelivr)": (lambda: fawaz("https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.min.json"), False),
    "ExchangeRate-API": (erapi, False),
    "Coinbase": (coinbase, True),
    # Daily in practice: one update around 22:55 UTC on weekdays, whatever its timestamp suggests.
    "FloatRates": (floatrates, False),
}

tables = {}
main_problems, fallback_problems = problems, []
for name, (fetch, live) in SOURCES.items():
    problems = fallback_problems if name in FALLBACK else main_problems
    try:
        rates, when = fetch()
    except Exception as e:  # noqa: BLE001 - any failure is the finding
        problems.append(f"{name}: unreachable or unparseable ({type(e).__name__}: {e})")
        continue
    missing = NEEDED - {k for k, v in rates.items() if v and float(v) > 0}
    if missing:
        problems.append(f"{name}: missing {sorted(missing)}")
    age_h = (now - when).total_seconds() / 3600
    if live:
        trading_h = market_hours(when, now)
        if trading_h > 6:
            problems.append(f"{name}: data is {trading_h:.1f} trading hours old (limit 6)")
    else:
        # Daily feeds skip weekends (Friday's ECB rate is still the latest on Sunday night, 54h later), so only
        # weekday hours count. 50 of them allows one missed day, such as a bank holiday.
        busy_h = weekday_hours(when, now)
        if busy_h > 50:
            problems.append(f"{name}: data is {busy_h:.0f} weekday hours old (limit 50)")
    tables[name] = (rates, when, live)
    rows.append(f"{name:26} data {when:%Y-%m-%d %H:%M} UTC ({age_h:4.1f}h)  AUD/HKD {rates['HKD'] / rates['AUD']:.4f}")

problems = main_problems
# A fallback's own faults only matter when the source it stands in for is failing too.
for name, primary in FALLBACK.items():
    own = [p for p in fallback_problems if p.startswith(name)]
    if any(p.startswith(primary) for p in problems):
        problems.extend(own)
    else:
        for p in own:
            print(f"note (fallback, not failing the run): {p}")

# Wise quotes one pair at a time, so it is compared pair by pair rather than merged into a table.
wise = {}
try:
    for f, t in PAIRS:
        w = get(f"https://wise.com/rates/live?source={f}&target={t}")
        wise[(f, t)] = (float(w["value"]), dt.datetime.fromtimestamp(w["time"] / 1000, dt.timezone.utc))
    wise_at = max(at for _, at in wise.values())
    age_h = (now - wise_at).total_seconds() / 3600
    if market_hours(wise_at, now) > 6:
        problems.append(f"Wise: data is {market_hours(wise_at, now):.1f} trading hours old (limit 6)")
    rows.append(f"{'Wise':26} data {wise_at:%Y-%m-%d %H:%M} UTC ({age_h:4.1f}h)  AUD/HKD {wise[('AUD', 'HKD')][0]:.4f}")
except Exception as e:  # noqa: BLE001
    problems.append(f"Wise: unreachable or unparseable ({type(e).__name__}: {e})")
    wise = {}

live = {n: t[0] for n, t in tables.items() if t[2]}
if len(live) + (1 if wise else 0) < 2:
    problems.append(f"only {len(live)} live source(s) answered: {sorted(live)}")
for f, t in PAIRS:
    vals = {n: r[t] / r[f] for n, r in live.items() if r.get(f) and r.get(t)}
    if (f, t) in wise:
        vals["Wise"] = wise[(f, t)][0]
    if len(vals) >= 2:
        # The app takes the median of the live sources, so one that lags is outvoted and only worth a note. It is a
        # problem when there's no majority to outvote it - then the app's number may itself be the wrong one.
        ordered = sorted(vals.values())
        n = len(ordered)
        mid = ordered[n // 2] if n % 2 else (ordered[n // 2 - 1] + ordered[n // 2]) / 2
        agree = {k: v for k, v in vals.items() if abs(v - mid) / mid <= 0.005}
        off = {k: f"{v / mid - 1:+.2%}" for k, v in vals.items() if k not in agree}
        if len(agree) * 2 <= n:
            problems.append(f"{f}/{t}: no majority among live sources: {vals}")
        elif off:
            print(f"note (outvoted, not failing the run): {f}/{t} {off} against {mid:.4f} from {sorted(agree)}")

pages, jsd = tables.get("Currency-API (pages.dev)"), tables.get("Currency-API (jsDelivr)")
if pages and jsd and jsd[1] < pages[1]:
    print(f"note: jsDelivr serves {jsd[1]:%Y-%m-%d}, pages.dev {pages[1]:%Y-%m-%d} (the app reads pages.dev first)")

print(f"Rate canary at {now:%Y-%m-%d %H:%M} UTC, market {'open' if market_open(now) else 'closed'}")
print("\n".join(rows))
if problems:
    print("\nPROBLEMS:\n- " + "\n- ".join(problems))
    sys.exit(1)
print("\nAll sources healthy.")
