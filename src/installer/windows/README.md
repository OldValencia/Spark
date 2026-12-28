# Windows installer

`createInstaller` packs the application image into `build/installer/Spark-<version>.exe` with Inno Setup. The build
fetches the compiler and Microsoft's WebView2 setup itself (`gradle/windows-setup.gradle`), and signs the installer in its last lines when `~/.spark/release-key` is here. Without
the key the file is named `-unsigned`, and Spark does not take it as an update.

- `spark.iss`: what is installed and where; it includes the other scripts.
- `parts.iss`, `scenes.iss`: the window, and what each of its scenes says.
- `wizard.iss`, `remover.iss`: the steps of the setup and of the uninstaller.
- `closing.iss`: closes the running Spark, first with `Spark.exe --quit`, then by ending it.
- `previous.iss`: finds the installed Spark and uninstalls the MSI of 0.4.3 and older.
- `webview.iss`: installs WebView2 where it is missing.
- `data.iss`: removes the auto start entry and, when asked, the user's data.

Things that must not change without a thought:

- `SetupId` and `MsiUpgradeCode` in `spark.iss`: updates find the installed Spark by them.
- `TimeStampsInUTC` and `TimeStampRounding`: Java refuses the AOT cache when the time of a `.jar` is not the one at
  training. The MSIs rounded it, so an installed Spark started without its cache.
- `/UPDATE=1`, which Spark passes when the user has agreed to an update: the setup asks nothing and starts Spark.

## Trying it

`py tools/installer.py test` takes the setup through replacing an old MSI, an update and the uninstall, with a stand-in for Spark
and on a hidden desktop, in under half a minute. `py tools/installer.py install` builds Spark and installs it for real.

`.\gradlew.bat createInstaller "-Pspark.setup.preview=true"` makes `build/installer-preview/Spark-<version>.exe`. It installs
as SparkSetupPreview, beside the real Spark. With `/SCENE=<name>` it only shows one scene: `install`, `taken`, `update`,
`again`, `older`, `progress`, `done`, `webview`, `failed`, `remove`, `removing`, `removed` or `kept`.

The preview has its own folder and entry in Windows, but the Spark inside uses your real settings: quit your own first.

## Artwork

`marks` holds Sparky, drawn from `src/main/resources/app-icons/icon.svg` for each display scale. Regenerate it after changing
that SVG (requires ImageMagick):

```sh
node src/installer/windows/generate-art.mjs
```
