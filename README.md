<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="brand/src/logo-dark.svg">
    <img alt="" src="brand/src/logo-light.svg" height="96">
  </picture>
</p>

<h1 align="center">Lino Keyboard</h1>

<p align="center"><a href="#en-español">En español</a></p>

A lightweight Android keyboard for typing in Spanish and English, with zero telemetry. It doesn't have the internet permission, so nothing you type can leave your device.

> **Beta.** Versions `0.x` are betas: usable every day, with rough edges. Please report problems in [Issues](https://github.com/acdc14/lino-keyboard/issues).

<p align="center">
  <img alt="Spanish keyboard in the light theme, with word and emoji suggestions" src="docs/images/keyboard-es-light.png" width="32%">
  <img alt="English keyboard in the dark theme" src="docs/images/keyboard-en-dark.png" width="32%">
  <img alt="Emoji panel with recents and categories" src="docs/images/emoji-en-light.png" width="32%">
</p>

- Spanish and English layouts; hold the comma to switch
- Suggestions that also offer the right word after a typo, and autocorrect if you turn it on
- Emoji with search and recents
- Light and dark themes, nine palettes with an optional linen texture, and your wallpaper's colors on Android 12+; try a style by typing before you save it
- Learns words only if you ask it to; you can see, export and delete them

## Install

Android 10 or later.

1. Download the `.apk` from the latest entry in [Releases](https://github.com/acdc14/lino-keyboard/releases).
2. Open it and allow the installation if Android asks.
3. Open Lino Keyboard and follow the two steps to enable and choose it.

### Check the download

Each release lists the SHA-256 of its APK. Every APK is signed with the same certificate, whose SHA-256 is also in the notes of each release:

```
93821120ca4c854e5ad34656cc0d6474b9545f9f06f291e0f177eed3469fa52b
```

To see the certificate of the APK you downloaded:

```
apksigner verify --print-certs lino-keyboard-v0.5.0.apk
```

## En español

Lino es un teclado ligero para Android, para escribir en español y en inglés, sin telemetría. No tiene permiso de internet: nada de lo que escribes puede salir de tu dispositivo.

Está en beta: sirve para el día a día, aunque quedan detalles por pulir. Para instalarlo (Android 10 o posterior), descarga el `.apk` de la última versión en [Releases](https://github.com/acdc14/lino-keyboard/releases), ábrelo y sigue los dos pasos de la app. Si algo falla, cuéntalo en [Issues](https://github.com/acdc14/lino-keyboard/issues), también en español.

## Build

Only Docker is needed.

```
docker compose run --rm app ./gradlew assembleDebug
.setout/run-check.sh
```

`tools/e2e.sh` runs the end-to-end tests on an emulator (needs KVM).

## Built with

<a href="https://github.com/acdc14/setout">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/acdc14/setout/main/identity/logo-dark.svg">
    <img alt="Setout" src="https://raw.githubusercontent.com/acdc14/setout/main/identity/logo-light.svg" height="28">
  </picture>
</a>

Mark out the work before you build it: a spec-driven development method for Claude Code.

## License and policies

- [Apache License 2.0](LICENSE), with the [NOTICE](NOTICE) to keep in copies and derived works. Bundled libraries and data keep their own licenses, listed in the app (Settings, About).
- [Privacy notice](PRIVACY.md)
- [Security policy](SECURITY.md)
