# MathLab for Galaxy Watch (Wear OS)

A standalone watch version of MathLab. It uses the same math engine as the phone app (`core/`), so results are identical:
exact fractions, surds, π multiples, equation/inequality solving with steps, simplify/expand/factor, derivatives and
integrals, number theory, `±`, variables (`a := 5`) for the session, live preview while typing.

Works on Galaxy Watch 4 and newer (Wear OS 3+, API 30+). No phone app and no internet needed.

## Getting the APK (no Android Studio)

1. Put this project on GitHub (the same repository as the phone app is fine).
2. Open the **Actions** tab, choose **Build Watch APK**, click **Run workflow**.
3. When it is green, open the run and download the **MathLab-Watch-apk** artifact. Unzip it: `wear-release.apk`.

The workflow runs the tests first (`:core:test` and `:wear:testDebugUnitTest`) and only then builds the APK.
If it fails, open the failed step and copy the red error lines.

## Installing on the watch

On the watch: Settings → About watch → Software → tap *Software version* 7 times, then Developer options →
turn on *ADB debugging* and *Debug over Wi-Fi*, and pair the watch from the computer.

```
adb connect <watch-ip>:<port>
adb install -r wear-release.apk
```

## Using it

- The top shows the expression and, below it, a live preview or the result. Tap it to open the full result with steps.
- The keypad scrolls (swipe, or turn the bezel/crown): numbers and `=` first, then functions, algebra, calculus and
  number theory, and finally the DEG/RAD and Exact/Decimal/Sci toggles (remembered between runs).
- After a result, an operator key continues from `ans`; any other key starts a new calculation.
- `AC` also stops a calculation that is still running.
- Swipe right on the screen to leave the app, or to leave the details view.

## Not on the watch

Graphing, history, saved variables across restarts, photo scanning and the Tools screens stay on the phone.
