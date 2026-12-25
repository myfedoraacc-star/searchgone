# SearchGone

An Android app that blocks Instagram's Search and Explore section and locks Instagram when a daily time limit runs out.

## Install

1. Download [SearchGone.apk](SearchGone.apk) on your phone (Android 7 or later) and open it.
2. Accept the Terms of Service.
3. Turn on SearchGone in accessibility settings. If Android says "Restricted setting", open App info, tap the three dots, choose "Allow restricted settings" and try again.
4. Optional: set a daily limit in minutes.

## What it does

- **Search and Explore:** covers the Search button. If Explore or search opens any other way, it returns to the home feed, then presses Back, then closes Instagram.
- **Daily limit:** counts time while Instagram is in front. When it runs out, Instagram closes every time you open it until midnight. After you have used Instagram that day, the limit can only be lowered.
- **Privacy:** no internet permission. It saves only your agreement, limit and today's usage time.

## If Search is not blocked

Tap **Record screen IDs**, open Instagram Search, wait 3 seconds, return to SearchGone and tap **Copy report**. The report has view names and top and bottom bar labels. It stays in memory until you copy it.

## Known limits

- It works from outside Instagram, using Instagram's internal view names. An Instagram update can break that.
- Turning off the accessibility permission, uninstalling the app or changing the phone's date gets around it. So does Instagram in a browser.
- Android 17's Advanced Protection turns off accessibility for apps like this one.

Not affiliated with Instagram or Meta.

## Build

`./build.sh app SearchGone.apk` on Ubuntu 24.04. The packages it needs are listed in the script.
Every push also builds the app and runs `test/emulator_test.py` on an Android 14 emulator against a small fake Instagram.
CI builds are signed with a throwaway key, so they can't update an app installed from the APK in this repo.
