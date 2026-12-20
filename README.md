# PickerHook

An LSPosed module that redirects Android file-picker intents (especially `DocumentsUI` flows) to a user-selected file manager.

## Features

- **File-picker redirection:** Intercepting intent flows through the chosen file manager.
- **Lightweight layout:** Clean Java sources (`MainActivity`, `PickerHookMain`) under `app/` plus the Xposed entry point (`assets/xposed_init`).
- **LSPosed compatibility:** Module definition via `api-82.jar` and `module.toml`.
- **Root / ROM friendly:** Built to sit alongside custom ROMs and root modules without bloat.

## Project Structure

```text
PickerHook/
├── app/
│   ├── libs/api-82.jar
│   ├── module.toml
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/xposed_init
│       ├── java/com/glitchy/pickerhook/
│       │   ├── MainActivity.java
│       │   └── PickerHookMain.java
│       └── res/
└── README.md
```

## Installation & Usage

1. Build the module or download an APK from `Releases`.
2. Enable **PickerHook** in your LSPosed / APatch module manager.
3. Add target system or app packages to the scope and reboot.
4. Trigger a file picker and verify that your target file manager handles it.

## Troubleshooting

- **Intents are not caught:** Check that the target package is selected in scope; toggle the module off and on if needed.
- **Bootloops or crashes:** Disable the module from recovery or your manager and capture a `logcat`.
- **Conflicts:** Disable other file-manager or intent-hook modules one by one to isolate the clash.

## Roadmap

- [ ] Cleaner filtering for target packages
- [ ] Fallback behavior when the selected file manager is unavailable
- [ ] First stable APK and release notes under `Releases`

## Notes

- Low-level intent and hook experiments can behave differently across devices, ROMs, and Android versions; back up before testing.
- Include `logcat` output when opening an issue for bugs or conflicts.

## License

This repository is currently an early open-source draft; update this section once a license file is added.
