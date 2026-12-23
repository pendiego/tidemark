<div align="center">

<br>

<img src="docs/favicon.svg" alt="Tidemark logo: a terracotta disc with a tide line and a wave" width="128">

# tidemark

### Watch your limits rise and reset.

Claude Code, Codex, OpenCode Go and GitHub Copilot usage limits<br>on your Android phone, home-screen widget, Wear OS watch and Tile.

<br>

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-C96442?style=flat-square&labelColor=2B2118&logo=android&logoColor=F4EFE7)
![Wear OS 3+](https://img.shields.io/badge/Wear%20OS-3%2B-C96442?style=flat-square&labelColor=2B2118&logo=wearos&logoColor=F4EFE7)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose-C96442?style=flat-square&labelColor=2B2118&logo=kotlin&logoColor=F4EFE7)
![JDK 17](https://img.shields.io/badge/JDK-17-C96442?style=flat-square&labelColor=2B2118)
![Languages](https://img.shields.io/badge/lang-EN%20%C2%B7%20PT--BR-C96442?style=flat-square&labelColor=2B2118)

[Features](#features) &nbsp;·&nbsp; [Screenshots](#screenshots) &nbsp;·&nbsp; [Quick start](#quick-start) &nbsp;·&nbsp; [How it works](#how-usage-is-read) &nbsp;·&nbsp; [Português](#português) &nbsp;·&nbsp; [Landing page](https://pendiego.github.io/tidemark/) &nbsp;·&nbsp; [Credits](#credits-and-license)

<br>

<img src="docs/images/phone-en-claude.png" alt="Usage tab: when the first limit runs out, with 5-hour and weekly tanks per account" width="230">&nbsp;&nbsp;
<img src="docs/images/phone-en-codex.png" alt="Codex account detail with its chart and daily history" width="230">&nbsp;&nbsp;
<img src="docs/images/wear-en-claude.png" alt="Wear OS app showing Claude usage" width="200">

<br>

</div>

Tidemark shows your Claude Code, Codex, OpenCode Go and GitHub Copilot usage windows, reset countdowns and renewal alerts. After setup, no desktop needed. Your credentials stay on the phone; the watch only receives usage snapshots.

> [!IMPORTANT]
> **Unofficial project.** Tidemark is an independent, unofficial project. It is not affiliated with, endorsed by or sponsored by Anthropic, OpenAI, OpenCode, GitHub or any other AI company.
>
> Based on [Claude Usage Companion](https://github.com/gahingwoo/claude-usage-companion) by [gahingwoo](https://github.com/gahingwoo) (Jiaxing Hu), published with the author's permission under the MIT license.

## Features

The **Usage** tab opens on the window that will stop you first: when it runs out or renews, drawn as a tide across the screen with its projection. Tap it, or an account, for the chart and daily history. A warning can also tell you when a window will run out before it resets.

<table>
<tr>
<td width="50%" valign="top">

**Four providers**<br>
Claude Code, Codex, OpenCode Go and GitHub Copilot side by side, each usage window as a tank of water with a mark for the time already passed.

</td>
<td width="50%" valign="top">

**Multiple accounts**<br>
Connect several accounts per provider, rename them, and choose which ones (up to four) appear on the widget and watch.

</td>
</tr>
<tr>
<td valign="top">

**Phone-first**<br>
Refreshes straight from the phone, independent of a desktop. Manual refresh button for instant updates.

</td>
<td valign="top">

**Home-screen widget**<br>
Resizable, with up to four accounts and reset times. With one or two, each shows up to two usage windows; with three or four, one row per account.

</td>
</tr>
<tr>
<td valign="top">

**Wear OS app**<br>
Edge rings for each usage window, local reset countdown, one page per connected account, and a stale-data hint. Tap 5h, 7d or Month on an account page to choose the window it highlights.

</td>
<td valign="top">

**Tile and complications**<br>
Tile for up to four accounts (tap to open the app) and watch-face complications for each of the four providers, plus one for whichever is closest to its limit.

</td>
</tr>
<tr>
<td valign="top">

**No surprises**<br>
A heads-up when a window reaches 90%, and a notification when a window you used returns to zero.

</td>
<td valign="top">

**Battery-aware**<br>
The phone pushes to the watch only when the shown usage changes, plus a non-urgent 15-minute heartbeat.

</td>
</tr>
<tr>
<td colspan="2" valign="top">

**Private**<br>
Tokens and API keys are stored encrypted on the phone. Codex uses its own sign-in, never the Codex CLI's tokens.

</td>
</tr>
</table>

<details>
<summary><b>Refresh and alert details</b></summary>

<br>

- Snapshots are cached and refreshed about once per minute while the app is open and about every 5 minutes in the background (inexact alarm, so Android may delay it further).
- The watch computes reset countdowns locally and flags data older than 20 minutes.
- Renewal alerts arm an alarm at the next reset time. It is exact only if you allow "Alarms &amp; reminders"; otherwise Android may deliver it up to an hour late. Alarms are re-armed after a reboot.
- The Tile shows one window per account: the first one, or the fullest once any window reaches 90%. One or two accounts get rings and reset times; three or four get a 2x2 grid. With a single account, the inner ring can show its next fullest window (a switch on the watch).
- Every connected account refreshes in the background and triggers its own alerts, named after the account (for example "Claude (Work): 5-hour limit renewed").
- Complications use a ranged value with short or long text; the watch face renders the reset countdown itself.

</details>

## Screenshots

<div align="center">

<table>
<tr>
<td align="center"><img src="docs/images/phone-en-accounts.png" alt="Accounts tab with Claude and Codex connected" width="210"><br><sub><b>Accounts</b></sub></td>
<td align="center"><img src="docs/images/phone-en-settings-more.png" alt="Settings tab: Tile, usage alerts and reset notifications" width="210"><br><sub><b>Settings and alerts</b></sub></td>
<td align="center"><img src="docs/images/wear-en-codex.png" alt="Wear OS app showing Codex usage" width="180"><br><sub><b>Watch, Codex page</b></sub></td>
<td align="center"><img src="docs/images/wear-en-settings.png" alt="Wear OS preferences for Tile and alerts" width="180"><br><sub><b>Watch settings</b></sub></td>
</tr>
</table>

</div>

The app is available in English and Portuguese (pt-BR). It follows the system language; on Android 13+ you can also pick System, Português or English in Settings, and the watch app follows that choice.

## Quick start

> You need **JDK 17** and either an Android phone (8.0+), a Wear OS watch (3+) or emulators. The Gradle wrapper is included. Build one module at a time; the examples use `./gradlew` (macOS/Linux), and the Windows equivalent is `cmd /c gradlew.bat ...`.

**1. Build**

```bash
./gradlew :app:assembleDebug
./gradlew :wear:assembleDebug
```

On Windows:

```bat
cmd /c gradlew.bat :app:assembleDebug
cmd /c gradlew.bat :wear:assembleDebug
```

**2. Run on emulators.** Start one phone emulator and one Wear OS emulator, then:

```bash
./gradlew runPhoneDebug
./gradlew runWearDebug
```

**3. Or run on real devices.** Enable ADB debugging, connect, then:

```bash
./gradlew runPhoneDeviceDebug
./gradlew runWearDeviceDebug
```

**4. Connect your accounts.** Open the Accounts tab and connect the ones you use: paste the token from `claude setup-token` for Claude or an API key for OpenCode Go, and sign in with a device code for Codex or GitHub Copilot. Use "Add account" to connect more than one account per service; the widget and Tile show the two you feature, and the watch app shows one page per account.

<details>
<summary><b>More run options</b></summary>

<br>

The run tasks auto-detect a phone and a Wear target. If more than one matches, pass the serial:

```bash
./gradlew runPhoneDebug -PphoneSerial=emulator-5554
./gradlew runWearDebug -PwearSerial=emulator-5556
./gradlew runPhoneDeviceDebug -PphoneSerial=<phone-serial>
./gradlew runWearDeviceDebug -PwearSerial=<wear-serial>
```

For daily use, install the release build: R8-shrunk (phone about 1.4 MB, watch about 3.3 MB instead of 10.5 / 35.7 MB) and not debuggable, so it starts and scrolls faster. It is signed with the local debug key, so it installs over a debug build and keeps the saved token:

```bash
./gradlew runPhoneDeviceRelease -PphoneSerial=<phone-serial>
./gradlew runWearDeviceRelease -PwearSerial=<wear-serial>
```

Shared Android Studio run configurations: `Phone Emulator`, `Wear Emulator`, `Phone Real Device`, `Wear Real Device`.

</details>

## How usage is read

```mermaid
flowchart LR
    subgraph Phone
        T[Encrypted credentials] --> R[Usage refresh]
        R --> S[Latest snapshot]
        S --> W[Widget]
        S --> U[App]
    end
    R -- Claude API headers --> C[(Claude)]
    R -- wham/usage --> X[(Codex)]
    R -- usage API --> O[(OpenCode Go)]
    R -- quota API --> G[(GitHub Copilot)]
    S -- usage snapshot only --> Watch[Wear OS app, Tile, complications]
```

| Source | How |
| --- | --- |
| **Claude** | The phone makes a lightweight API request with the saved OAuth token and reads the usage headers from the response. Only the latest snapshot is stored. |
| **Codex** | The phone signs in with the ChatGPT device-code flow (the same as `codex login --device-auth`), stores its own tokens encrypted, refreshes them itself, and reads `chatgpt.com/backend-api/wham/usage`. It never reuses the Codex CLI's tokens, because OpenAI refresh tokens are single-use. |
| **OpenCode Go** | You paste an API key from the OpenCode Console. The phone reads the 5-hour, weekly and monthly windows. |
| **GitHub Copilot** | GitHub device-code sign-in (profile read only). The phone reads the monthly premium request quota; plans without a limit are not shown. |
| **Watch** | Never gets a token or key, only usage numbers. |

## Project structure

| Path | What |
| --- | --- |
| `app/` | Android phone app and home-screen widget |
| `wear/` | Wear OS app, Tile service and complications |
| `docs/` | Landing page (GitHub Pages), brand guide and images |

Phone and watch sync through the Data Layer (`/accounts` carries every account). A new DataItem path needs both modules updated.

---

## Português

<div align="center">

**Limites de uso do Claude Code, Codex, OpenCode Go e GitHub Copilot no celular Android, no widget, no relógio Wear OS e no Tile.**

<br>

<img src="docs/images/phone-pt-claude.png" alt="Aba Uso: quando o primeiro limite acaba, com os tanques de 5 horas e semanal de cada conta" width="200">&nbsp;&nbsp;
<img src="docs/images/wear-pt-claude.png" alt="App Wear OS com o uso do Claude" width="170">&nbsp;&nbsp;
<img src="docs/images/wear-tile.png" alt="Tile Tidemark no Wear OS com dois anéis de uso" width="170">

</div>

<br>

> [!IMPORTANT]
> **Projeto não oficial.** O Tidemark é um projeto independente e não oficial. Não é afiliado, endossado nem patrocinado pela Anthropic, pela OpenAI, pela OpenCode, pelo GitHub ou por qualquer outra empresa de IA.
>
> Baseado no [Claude Usage Companion](https://github.com/gahingwoo/claude-usage-companion), de [gahingwoo](https://github.com/gahingwoo) (Jiaxing Hu), publicado com permissão do autor sob a licença MIT.

Veja seus limites subirem e renovarem. A aba Uso abre na janela que vai parar você primeiro, com a hora em que acaba ou renova e a curva do período; abaixo, cada conta tem um tanque por janela de uso (5 horas, semanal ou mensal) e um toque abre o gráfico e o histórico por dia. Há avisos quando uma janela vai acabar antes de renovar e quando volta a zero. Tokens e chaves ficam só no celular; o relógio recebe apenas snapshots de uso. Claude entra com token, OpenCode Go com chave de API, e Codex e GitHub Copilot por device code. Você pode conectar várias contas de cada serviço, renomeá-las e escolher as duas que aparecem no widget e no Tile (as complicações são só de Claude e Codex); o app do relógio mostra uma página por conta. O app segue o idioma do sistema (pt-BR ou inglês); no Android 13+ dá para escolher Sistema, Português ou English em Ajustes, e o relógio acompanha.

Para rodar, compile um módulo por vez: `./gradlew :app:assembleDebug` e `./gradlew :wear:assembleDebug` (no Windows, `cmd /c gradlew.bat :app:assembleDebug`). Depois use `runPhoneDebug` / `runWearDebug` (emuladores) ou `runPhoneDeviceDebug` / `runWearDeviceDebug` (aparelhos reais). Em Contas, cole o token de `claude setup-token` cole a chave do OpenCode Go ou entre no Codex e no GitHub Copilot com um device code, conforme o que você usa; use "Adicionar conta" para conectar mais de uma conta por serviço.

## Notes

- Tidemark reads usage with your own sign-ins and keys, outside the official apps. The providers may restrict this at any time; use it at your own risk.
- Usage availability depends on the providers' OAuth/API responses.
- Accounts are not de-duplicated: signing in to the same account twice creates two entries. Provider complications show the provider name, not the account name.

## Credits and license

- Tidemark is a modified version of [Claude Usage Companion](https://github.com/gahingwoo/claude-usage-companion) by [gahingwoo](https://github.com/gahingwoo) (Jiaxing Hu), who [agreed to its publication](https://github.com/gahingwoo/claude-usage-companion/issues/2). Thank you!
- Tidemark adds Codex, OpenCode Go and GitHub Copilot usage, multiple accounts, renewal alerts, watch-face complications, English and Portuguese, and a redesigned UI.
- Provider icons: [Lobe Icons](https://github.com/lobehub/lobe-icons) (MIT, LobeHub).
- Claude and Claude Code are trademarks of Anthropic, PBC; Codex and ChatGPT are trademarks of OpenAI; OpenCode and GitHub Copilot belong to their respective owners.
- License: [MIT](LICENSE). The original copyright notice is kept.
