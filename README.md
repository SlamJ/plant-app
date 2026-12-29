# Spira

An Android app that looks after your indoor plants. Spira is Swedish for sprout. There is no account and no server.

- **Your plants**, each with a photo, a spot, what kind it is, and a history of what you did.
- **194 kinds of plant**, each with how it likes to be looked after. Poison warnings follow the ASPCA's lists for cats and dogs where the plant is on them.
- **Watering** times suggested from the kind of plant, the season, the light and the pot. Say "Soil still wet" or "Was bone dry" and Spira learns. Feeding pauses in winter.
- **Anything else to do**: repot, turn, mist or your own, once or repeating.
- **Something wrong?** Tap what you see and how the soil is. Spira says what is most likely and why, and what to do.
- **Light meter**: the phone's light sensor gives a rough idea of whether a spot suits a plant.
- **Reminders** come from the to-do app [Klar](https://github.com/SlamJ/to-do-app): what your plants need shows up there as tasks. Ticking one off in either app ticks it in both.
- **Backup**: one file with the photos, for example in Google Drive, updated after every change.

The rules are in `Model.kt`, the care guide in `Guide.kt`, the diagnosis in `Diagnose.kt`.

The care guide and the diagnosis are rules of thumb, not expert advice. Seasons assume the northern hemisphere.

## Install

Download `spira.apk` from the newest release on GitHub and open it. It needs Android 13 or newer.

When there is a new version, the app says so and shows what is new. Nothing is downloaded before you tap Update, and Android asks once more before it installs. You can turn this off under Settings.

## The link with Klar

`CareProvider.kt` answers only Klar, checked by its signing key. Klar checks Spira's key in the same way (`Plants.kt` there). Nothing goes over the internet.

## Build

Needs Linux with podman.

```
tools/gradle.sh testDebugUnitTest
tools/build-apk.sh      # makes dist/spira.apk
tools/emulator.sh       # starts a test phone, needs /dev/kvm
```

**Back up `spira.keystore` and `keystore.properties`.** The first build creates them and git ignores them. Android only installs an update signed with the same key.

## Release

Commit first: the version is 1.0. and the number of commits. The tag must be `v1.0.<number>`, with one APK attached. Then run `./update.py` in `app-list`, as after a release of any other app.
