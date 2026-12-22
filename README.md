<div align="center">

<br>

# tidemark

### Watch your limits rise and reset.

Claude Code &amp; Codex usage limits on your Android phone, home-screen widget,<br>Wear OS watch, Tile and complications.

<br>

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Wear OS 3+](https://img.shields.io/badge/Wear%20OS-3%2B-4285F4?style=flat-square&logo=wearos&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![JDK 17](https://img.shields.io/badge/JDK-17-D97757?style=flat-square)
![Languages](https://img.shields.io/badge/lang-EN%20%C2%B7%20PT--BR-555?style=flat-square)

[Features](#features) &nbsp;·&nbsp; [Screenshots](#screenshots) &nbsp;·&nbsp; [Quick start](#quick-start) &nbsp;·&nbsp; [How it works](#how-usage-is-read) &nbsp;·&nbsp; [Português](#português) &nbsp;·&nbsp; [Landing page](https://pendiego.github.io/tidemark/) &nbsp;·&nbsp; [Credits](#credits-and-license)

<br>

<img src="docs/images/phone-en-claude.png" alt="Usage tab: when the first limit runs out, with 5-hour and weekly tanks per account" width="230">&nbsp;&nbsp;
<img src="docs/images/phone-en-codex.png" alt="Codex account detail with its chart and daily history" width="230">&nbsp;&nbsp;
<img src="docs/images/wear-en-claude.png" alt="Wear OS app showing Claude usage" width="200">

<br>

</div>

Tidemark shows your Claude Code and Codex 5-hour and weekly usage windows, reset countdowns and renewal alerts. After setup, no desktop needed. Your token stays on the phone; the watch only receives usage snapshots.

> [!IMPORTANT]
> **Unofficial project.** Tidemark is an independent, unofficial project. It is not affiliated with, endorsed by or sponsored by Anthropic, OpenAI or any other AI company.
>
> Based on [Claude Usage Companion](https://github.com/gahingwoo/claude-usage-companion) by [gahingwoo](https://github.com/gahingwoo) (Jiaxing Hu), published with the author's permission under the MIT license.

## Features

The **Usage** tab opens on the window that will stop you first: when it runs out or renews, drawn as a tide across the screen with its projection. Tap it, or an account, for the chart and daily history. A warning can also tell you when a window will run out before it resets.

<table>
<tr>
<td width="50%" valign="top">

**Both providers, both windows**<br>
Claude Code and Codex side by side: 5-hour and 7-day usage as tanks of water, with a mark for the time already passed.

</td>
<td width="50%" valign="top">

**Multiple accounts**<br>
Connect several Claude and Codex accounts, rename them, and pick which one the widget, Tile and complications show.

</td>
</tr>
<tr>
<td valign="top">

**Phone-first**<br>
Refreshes straight from the phone, independent of a desktop. Manual refresh button for instant updates.

</td>
<td valign="top">

**Home-screen widget**<br>
Resizable, with four meters (Claude and Codex, 5-hour and 7-day) and reset times.

</td>
</tr>
<tr>
<td valign="top">

**Wear OS app**<br>
Edge rings for both windows, local reset countdown, one page per connected account, and a stale-data hint.

</td>
<td valign="top">

**Tile and complications**<br>
Dual-ring Tile (tap to open the app) and watch-face complications for Claude and Codex usage.

</td>
</tr>
<tr>
<td valign="top">

**No surprises**<br>
A heads-up when a window reaches 90%, and a notification when a 5-hour or 7-day window you used returns to zero.

</td>
<td valign="top">

**Battery-aware**<br>
The phone pushes to the watch only when the shown usage changes, plus a non-urgent 15-minute heartbeat.

</td>
</tr>
<tr>
<td colspan="2" valign="top">

**Private**<br>
Tokens are stored encrypted on the phone. Codex uses its own sign-in, never the Codex CLI's tokens.

</td>
</tr>
</table>

<details>
<summary><b>Refresh and alert details</b></summary>

<br>

- Snapshots are cached and refreshed about once per minute while the app is open and about every 5 minutes in the background (inexact alarm, so Android may delay it further).
- The watch computes reset countdowns locally and flags data older than 20 minutes.
- Renewal alerts arm an alarm at the next reset time. It is exact only if you allow "Alarms &amp; reminders"; otherwise Android may deliver it up to an hour late. Alarms are re-armed after a reboot.
- The Tile shows the active Claude account's 5-hour usage on the outer ring and the active Codex account's 5-hour (or the Claude 7-day) on the inner ring. The watch has its own switches for the Tile 7-day ring and high-usage alerts.
- Every connected account refreshes in the background and triggers its own alerts, named after the account (for example "Claude (Work): 5-hour limit renewed"). The selected account per provider is the one shown on the widget, Tile and complications; the watch app has one page per account.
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

**4. Connect your accounts.** Open the Accounts tab: paste the token from `claude setup-token` for Claude, and sign in with a device code for Codex (optional). Use "Add account" to connect more than one account per service; the selected account is the one shown on the widget, Tile and complications, and the watch app shows one page per account.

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
        T[Encrypted tokens] --> R[Usage refresh]
        R --> S[Latest snapshot]
        S --> W[Widget]
        S --> U[App]
    end
    R -- Claude API headers --> C[(Claude)]
    R -- wham/usage --> X[(Codex)]
    S -- usage snapshot only --> Watch[Wear OS app, Tile, complications]
```

| Source | How |
| --- | --- |
| **Claude** | The phone makes a lightweight API request with the saved OAuth token and reads the usage headers from the response. Only the latest snapshot is stored. |
| **Codex** | The phone signs in with the ChatGPT device-code flow (the same as `codex login --device-auth`), stores its own tokens encrypted, refreshes them itself, and reads `chatgpt.com/backend-api/wham/usage`. It never reuses the Codex CLI's tokens, because OpenAI refresh tokens are single-use. |
| **Watch** | Never gets a token, only usage numbers. |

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

**Limites de uso do Claude Code e do Codex no celular Android, no widget, no relógio Wear OS, no Tile e nas complicações.**

<br>

<img src="docs/images/phone-pt-claude.png" alt="Aba Uso: quando o primeiro limite acaba, com os tanques de 5 horas e semanal de cada conta" width="200">&nbsp;&nbsp;
<img src="docs/images/wear-pt-claude.png" alt="App Wear OS com o uso do Claude" width="170">&nbsp;&nbsp;
<img src="docs/images/wear-tile.png" alt="Tile Tidemark no Wear OS com dois anéis de uso" width="170">

</div>

<br>

> [!IMPORTANT]
> **Projeto não oficial.** O Tidemark é um projeto independente e não oficial. Não é afiliado, endossado nem patrocinado pela Anthropic, pela OpenAI ou por qualquer outra empresa de IA.
>
> Baseado no [Claude Usage Companion](https://github.com/gahingwoo/claude-usage-companion), de [gahingwoo](https://github.com/gahingwoo) (Jiaxing Hu), publicado com permissão do autor sob a licença MIT.

Veja seus limites subirem e renovarem. A aba Uso abre na janela que vai parar você primeiro, com a hora em que acaba ou renova e a curva do período; abaixo, cada conta tem dois tanques (5 horas e semanal) e um toque abre o gráfico e o histórico por dia. Há avisos quando uma janela vai acabar antes de renovar e quando volta a zero. O token OAuth fica só no celular; o relógio recebe apenas snapshots de uso. O Codex é opcional e entra por device code, com tokens próprios. Você pode conectar várias contas de cada serviço, renomeá-las e escolher qual aparece no widget, no Tile e nas complicações; o app do relógio mostra uma página por conta. O app segue o idioma do sistema (pt-BR ou inglês); no Android 13+ dá para escolher Sistema, Português ou English em Ajustes, e o relógio acompanha.

Para rodar, compile um módulo por vez: `./gradlew :app:assembleDebug` e `./gradlew :wear:assembleDebug` (no Windows, `cmd /c gradlew.bat :app:assembleDebug`). Depois use `runPhoneDebug` / `runWearDebug` (emuladores) ou `runPhoneDeviceDebug` / `runWearDeviceDebug` (aparelhos reais). Em Contas, cole o token de `claude setup-token` e, se quiser, entre no Codex com um device code; use "Adicionar conta" para conectar mais de uma conta por serviço.

## Notes

- Tidemark reads usage with your own Claude and ChatGPT sign-ins, outside the official apps. The providers may restrict this at any time; use it at your own risk.
- Usage availability depends on the providers' OAuth/API responses.
- Accounts are not de-duplicated: signing in to the same account twice creates two entries. The Tile and complications show the provider name, not the account name.

## Credits and license

- Tidemark is a modified version of [Claude Usage Companion](https://github.com/gahingwoo/claude-usage-companion) by [gahingwoo](https://github.com/gahingwoo) (Jiaxing Hu), who [agreed to its publication](https://github.com/gahingwoo/claude-usage-companion/issues/2). Thank you!
- Tidemark adds Codex usage, multiple accounts, renewal alerts, watch-face complications, English and Portuguese, and a redesigned UI.
- Provider icons: [Lobe Icons](https://github.com/lobehub/lobe-icons) (MIT, LobeHub).
- Claude and Claude Code are trademarks of Anthropic, PBC; Codex and ChatGPT are trademarks of OpenAI.
- License: [MIT](LICENSE). The original copyright notice is kept.
