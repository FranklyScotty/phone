# Crossbar

An Android home screen with a cross-shaped menu: categories from left to right, their apps from
top to bottom, over a slow wave. Android 13 or newer. No libraries, no tracking; it goes online
only when you choose Settings > Update Crossbar.

Install `crossbar.apk` from the newest release, open it, and choose Settings > Default home app.

| | Touch | Controller | Keyboard |
|---|---|---|---|
| Move | swipe | stick or D-pad, L1/R1 | arrows, Page Up/Down |
| Open | tap | A | Enter |
| Options of an app or tab | hold | Y, or hold A (apps) | Menu, or hold Enter |
| Search | magnifier | X | start typing |
| Close the search | Back | B | Esc |

Hold a tab, or choose Settings > Tabs, to add tabs of your own with a name, an icon and the apps you
pick, and to rename, move or remove any tab. Only Settings and Apps cannot be removed. An app is in
one tab, and can be in Favorites as well.

Settings > Wallpaper puts a photo of yours behind the wave. The app keeps its own copy and needs no
access to your other photos.

Every push to `main` builds, tries it on an emulator, and makes a release. `key.p12` is in the
repository on purpose, so that there are no secrets to set up: anyone can sign with it, so only
install builds from this repository's releases.
