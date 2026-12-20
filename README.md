# PickerHook

An LSPosed module that redirects Android file-picker intents (especially DocumentsUI flows) to a user-selected file manager.

## Features

- File-picker redirection: Intercepting intent flows through the chosen file manager.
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

1. Build the module or download an APK from [Releases](https://github.com/Glitchy22/PickerHook/releases/tag/PickerHook-26.12).
2. Enable PickerHook in your LSPosed / Vector.
3. Add the apps where you want file-picker redirection to run (plus DocumentsUI or system packages if needed) to the PickerHook scope in LSPosed / Vector.
4. Open PickerHook and choose the target file manager you want to redirect to.
5. Trigger a file picker in the selected app (e.g., Chrome, WhatsApp) and verify that your target file manager handles it; if it does not work right away, force-stop that app (do not force-stop the target file manager) and try again. If it still does not work, reboot once, and if it still fails, contact me with a logcat.

## Troubleshooting

- Intents are not caught: Verify that source apps (e.g., Telegram, Signal, or system apps if needed) are checked in the module scope, the target file manager is selected inside PickerHook, and the target file manager itself is not added to the scope; toggle the module off and on if needed.
- Bootloops or crashes: Disable the module from recovery or your manager and capture a logcat.
- Conflicts: Disable other file-manager or intent-hook modules one by one to isolate the clash.

## Roadmap

- [ ] Cleaner filtering for target packages.
- [ ] Fallback behavior when the selected file manager is unavailable.
- [ ] Release notes and downloads in [Releases.](https://github.com/Glitchy22/PickerHook/releases/tag/PickerHook-26.12)

## Notes

- Low-level intent and hook experiments can behave differently across devices, ROMs, and Android versions.
- Adding DocumentsUI or system packages to the scope is generally discouraged unless a specific flow explicitly requires it.
- Include logcat output when opening an issue for bugs or conflicts.

## License

This repository is currently an early open-source draft; update this section once a license file is added.
