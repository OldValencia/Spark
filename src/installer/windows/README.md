# Windows installer

`prepareInstallerResources` in `build.gradle` changes the JDK's `main.wxs` before jpackage uses it:

- the artwork below replaces the WiX bitmaps;
- another build of the same version replaces the installed one;
- the default folder is `%LOCALAPPDATA%\Programs\Spark`, where Windows keeps programs of one user. jpackage's
  `--install-dir Programs\Spark` does not work: WiX refuses the package with ICE64;
- Spark is closed before its files are replaced, as Windows cannot replace a running program. This step uses
  `WixQuietExec` from WiX 3; WiX 4 and newer name it differently.

## Artwork

- `banner.bmp` (493 × 58): the top strip of the inner installer pages.
- `dialog.bmp` (493 × 312): the welcome and finish pages.

WiX draws its own black text over both bitmaps, so the areas behind the text stay white.
`createInstaller` passes them to jpackage through a copy of the JDK's `main.wxs` with two
`WixVariable` lines (see `prepareInstallerResources` in `build.gradle`).

The mascot artwork uses the approved app icon from `src/main/resources/app-icons/icon.svg`.
Regenerate after changing that SVG or `generate-art.mjs` (requires ImageMagick):

```sh
node src/installer/windows/generate-art.mjs
```
