# Ludi Fortunae

*"Games of fortune."* An Android app for guessing what colour hoodie CaseOh wears on stream - and keeping your Geometry Dash vault codes in one place.

Alright, so here's the deal. CaseOh wears a different colour hoodie pretty much every stream, and on Twitch you can bet channel points on what colour it'll be. This app keeps the log of every colour he wore and works out what he's most likely to wear next, so you're not just guessing.

## What it does

- **The hoodie wheel** - the last colours he wore, round a wheel, with the newest in the middle
- **Log the hoodie** - one tap after he goes live: the colour, or "no hoodie". **Undo** if you tapped the wrong one
- **Chances next stream** - every colour with its chance, worked out from what usually follows the last colour he wore and who's "due" in his rotation. It shows the fair payout too (×N), so you know if a bet is worth it
- **Three ways to read it** - what follows his last colour, who's due, and the rotation - and whether they agree or it's a toss-up
- **By weekday** - his most worn colour on each day of the week
- **The cycle** - if he's in a fixed rotation, it finds it and shows what comes next
- **A reminder** - "Log CaseOh's hoodie" once a stream day, right after he goes live (pick when, or turn it off). It follows his stream time, so daylight saving doesn't mess it up
- **Twitch** - with your own Twitch keys it can show when he's live and his past broadcasts. You type the keys into the app once; they stay on your phone
- **Geometry Dash** - your vault codes, by vault: copy a code, mark it redeemed, add new ones
- **Swipe between the pages** - swipe left for Geometry Dash, right to go back to CaseOh

## Your files

Everything is plain text in a folder called **Ludi Fortunae** on your phone's storage:

- `hoodie_log.csv` - date, day, colour, note - one line a stream
- `geometry-dash-vault-codes.csv` - your codes

The app makes both the first time it runs, empty. It asks once for file access so it can read and write them. Nothing gets sent anywhere except to Twitch, and only if you put your keys in.

## Install

Grab the APK from the **Releases** page, open it, and allow installing from that app if Android asks. Updates install right over the top.

## Building it yourself

`bash tools/build-ci.sh` with the Android SDK and Java 17 - it makes `out/LudiFortunae-<version>.apk`. GitHub builds it the same way every time a version tag is pushed.

## Licence

GPL-3.0. The Inter and Latin Modern fonts are under their own licences in `assets/fonts`.
