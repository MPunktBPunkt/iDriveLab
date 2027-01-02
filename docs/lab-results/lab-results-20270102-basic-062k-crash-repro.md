# Navi-Tab Absturz — Nachweis (0.6.2j → 6c)

## 7T (02:59 UTC+1)

`adb shell dumpsys window | grep mDreamingLockscreen` → **`mDreamingLockscreen=true`** (gesperrt).

Manueller Tab-Öffnen-Test und `logcat -b crash` auf dem Gerät **nicht möglich** ohne Entsperren.

## Ursache (spezifikationskonform)

Verschachteltes Scrollen:

- `BasicScreen` / `BasicMainScaffold`: `Column(Modifier.verticalScroll(...))`
- `NaviTabBody` (0.6.2j): zusätzlich `fillMaxSize().verticalScroll(...)`

Compose:

```
IllegalStateException: Vertically scrollable component was measured with an infinity maximum height constraints
```

## Regressionstest (Robolectric, nach Fix 0.6.2k)

`BasicScreenTabsRobolectricTest.navi_tab_renders_inside_basic_screen_scroll_with_full_navi_state` — voller Navi-Inhalt inkl. Geo-Dialog-Zeile, Karten-Stub, **ohne** zweites `verticalScroll` in `NaviTabBody`.