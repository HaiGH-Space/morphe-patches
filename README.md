# 👋🧩 Morphe Patches template

Template repository for Morphe Patches.

## ❓ About

Patches for apps I like.

<!-- TODO: Update this about section with a brief introduction/summary about this repo and what it offers. -->

### How to use these patches

Click the button below, or manually add this repo url to Morphe Manager: https://github.com/HaiGH-Space/morphe-patches

<a href="https://morphe.software/add-source?github=HaiGH-Space/morphe-patches">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

## 🩹 Patches list

<!-- PATCHES_START EXPANDED -->
> **[v1.1.0-dev.3](https://github.com/HaiGH-Space/morphe-patches/releases/tag/v1.1.0-dev.3)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`dev`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**6 patches** across **3 apps**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**Auto SMS**](PATCHES.md#auto-sms-comexampleauto_sms) | 1 | `0.1.65` | [`com.example.auto_sms`](https://play.google.com/store/apps/details?id=com.example.auto_sms) |
| 2 | [**Nova Launcher**](PATCHES.md#nova-launcher-comteslacoilswlauncher) | 2 | `90100 (9.0.1)` | [`com.teslacoilsw.launcher`](https://play.google.com/store/apps/details?id=com.teslacoilsw.launcher) |
| 3 | [**WPS Office**](PATCHES.md#wps-office-cnwpsmoffice_eng) | 3 | `26.11.2` | [`cn.wps.moffice_eng`](https://play.google.com/store/apps/details?id=cn.wps.moffice_eng) |
<!-- PATCHES_END -->

### 🛠️ Building locally

- Run `./gradlew buildAndroid`
- The built patches .mpp file is found in `patches/build/libs/patches-*.mpp`
- Patch the mpp file using [Morphe-Desktop](https://github.com/MorpheApp/morphe-desktop)
  like any other patch bundle.

See the [Morphe documentation](https://github.com/MorpheApp/morphe-documentation) for more information.

## 📜 License

HaiGH-Space Patches are licensed under the [GNU General Public License v3.0](LICENSE)
