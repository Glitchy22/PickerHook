# PickerHook

An LSPosed module that redirects Android file-picker intents (especially DocumentsUI flows) to a user-selected file manager, loading config live from "/data/local/tmp/pickerhook.conf" with fallback to "/data/data/io.github.glitchy22.pickerhook/files/pickerhook.conf".

## Features

- File-picker redirection: Intercepting "startActivity" and "startActivityForResult" intent flows ("GET_CONTENT", "OPEN_DOCUMENT", "OPEN_DOCUMENT_TREE", "CREATE_DOCUMENT", "ACTION_CHOOSER", and DocumentsUI targets) through the chosen file manager.
- Config & off states: Supports comma-separated "targets=" via "PackageManager" (no hardcoded default), "bypass=1" to skip image/video pickers unless explicitly targeting DocumentsUI, and off states ("targets=none", "off", "disabled", "null", empty "targets=", or "enabled=0" / "false" / "off").
- Lightweight layout: Clean Java sources ("MainActivity", "PickerHookMain") under "app/" plus the Xposed entry point ("assets/xposed_init").
- LSPosed compatibility: Module definition via "api-82.jar" and "module.toml".
- Root / ROM friendly: Built to sit alongside custom ROMs and root modules without bloat.

## Project Structure

```text
app/
├── libs/"api-82.jar"
├── "module.toml"
├── "proguard-rules.pro"
└── src/main/
    ├── "AndroidManifest.xml"
    ├── assets/"xposed_init"
    ├── java/io/github/glitchy22/pickerhook/
    │   ├── "MainActivity.java"
    │   └── "PickerHookMain.java"
    └── res/
```

## Installation & Usage

1. Build the module or download an APK from Releases (https://github.com/Xposed-Modules-Repo/io.github.glitchy22.pickerhook/releases).
2. Enable "PickerHook" in your LSPosed / Vector.
3. Add only the source apps where you want file-picker redirection to run (e.g., Chrome, WhatsApp) to the "PickerHook" scope in LSPosed / Vector; keep the target file manager out of scope.
4. Open "PickerHook" and choose the target file manager you want to redirect to.
5. Trigger a file picker in the selected app (e.g., Chrome, WhatsApp) and verify that your target file manager handles it; if it does not work right away, force-stop that app (not the target file manager) and try again. If it still does not work, reboot once, and if it still fails, contact me with logcat or at "254030268+Glitchy22@users.noreply.github.com".

## Troubleshooting

- Intents are not caught: Verify that source apps (e.g., Telegram, Signal, or system apps if needed) are checked in the module scope, the target file manager is selected inside "PickerHook", and the target file manager itself is not added to the scope; toggle the module off and on if needed.
- Bootloops or crashes: Disable the module from recovery or your manager and capture logcat.
- Conflicts: Disable other file-manager or intent-hook modules one by one to isolate the clash.

## Roadmap

- Cleaner filtering for target packages.
- Fallback behavior when the selected file manager is unavailable.
- Broader testing across ROMs and Android versions.
- Release notes and downloads in Releases (https://github.com/Glitchy22/PickerHook/releases/tag/1-1.0).

## Notes

- Requires root (the app-private config fallback did not work on my setup, so feel free to test it), and has only been tested on Android 16 with Vector and Zygisk-Next.
- Low-level intent and hook experiments can behave differently across devices, ROMs, and Android versions; hook skips, config/permission glitches, and unexpected behavior can still occur.
- Adding DocumentsUI or system packages to the scope is generally discouraged unless a specific flow explicitly requires it.
- Include logcat output when opening an issue for bugs or conflicts.

## Contact

- Report issues or feedback via GitHub Issues or 254030268+Glitchy22@users.noreply.github.com.

## License

This repository is currently an early open-source draft; update this section once a LICENSE file is added.
