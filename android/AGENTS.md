# Android

- `app/` owns the Compose activity, app configuration, and wiring. Each capability lives in
  `modules/<cap>/` and exposes one public screen composable.
- Tests use Kotest `FunSpec`. Run `just screenshot` to record Paparazzi goldens and `just check`
  to verify them. Review golden changes before committing them.
- Build with Android SDK Platform 37.1. The emulator defaults are `http://10.0.2.2:8081` for the
  server and `http://10.0.2.2:8080` for PowerSync. `GYST_SERVER_PORT` and `GYST_POWERSYNC_PORT`
  override those ports. For a LAN build, set `SERVER_URL` and `POWERSYNC_URL` as environment
  variables or pass `-PSERVER_URL=...` and `-PPOWERSYNC_URL=...`; Gradle properties take precedence.
