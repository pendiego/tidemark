# Tidemark brand guide

## Nome

Tidemark: a "linha da maré alta", o pico de uso que fica marcado. Sempre `Tidemark` (T maiúsculo); o wordmark é minúsculo, `tidemark`.

## Tagline e descritores

| | EN | PT |
| --- | --- | --- |
| Tagline | Watch your limits rise and reset. | Veja seus limites subirem e renovarem. |
| Descritor | Claude Code & Codex usage limits on your Android phone, home-screen widget, Wear OS watch, Tile and complications. | Limites de uso do Claude Code e do Codex no celular Android, no widget, no relógio Wear OS, no Tile e nas complicações. |

## Uso de marcas de terceiros

- Claude, Claude Code, Codex e ChatGPT aparecem só como descritores (`for Claude Code and Codex`), nunca no nome, no ícone ou no título antes de "Tidemark".
- Logos dos provedores só dentro da UI, para identificar o serviço; nunca em ícone, OG image ou material de marketing.
- Disclaimer obrigatório: "Tidemark is unofficial and not affiliated with Anthropic or OpenAI. Claude and Claude Code are trademarks of Anthropic, PBC; Codex and ChatGPT are trademarks of OpenAI."

## Paleta

Paleta herdada do app original; a decisão foi mantê-la.

| Papel | Hex |
| --- | --- |
| Bg | `#F5F4ED` |
| SurfaceCream | `#FAF9F5` |
| SurfaceWarm | `#E8E6DC` |
| Ink | `#141413` |
| Ink2 | `#3D3D3A` |
| MutedInk | `#5E5D59` |
| PaperLine | `#DEDCD2` |
| ControlBorder | `#B0AEA5` |
| Accent | `#C96442` |
| AccentActive | `#A9502F` |
| DangerInk | `#B53333` |
| StatusInk | `#476044` |

Wear:

| Papel | Hex |
| --- | --- |
| WearInk | `#141413` |
| WearSurface | `#FAF9F5` |
| WearSecondaryText | `#E8E6DC` |
| WearTrack | `#3D3D3A` |
| WearMeta | `#87867F` |
| WearAccent | `#C96442` |

## Contraste

Mínimos (WCAG 2.2): texto 4.5:1; texto grande 3:1, sendo grande 18pt normal ou 14pt em negrito (cerca de 24sp e 18.7sp; na dúvida, use 4.5:1); bordas de controle, estados e preenchimentos de medidor 3:1. Linhas, contornos de cartão e logos dos provedores são decorativos e ficam fora da regra.

- `Accent` `#C96442` é cor de gráfico: medidor, ícone, indicador da aba, cursor e borda de foco. Mede 3.54:1 no `Bg`, 3.70:1 no `SurfaceCream` e 3.12:1 contra o trilho `SurfaceWarm`. Não serve para texto, a não ser texto grande.
- Texto e links em terracota usam `AccentActive` `#A9502F`: 4.91:1 no `Bg`, 5.14:1 no `SurfaceCream`. É também a cor do botão quando o texto for creme.
- Texto sobre `Bg`, `SurfaceCream` e `SurfaceWarm` usa `Ink`, `Ink2`, `MutedInk`, `DangerInk` ou `StatusInk`. O par mais fraco é `MutedInk` sobre `SurfaceWarm`, 5.27:1.
- Não escureça `SurfaceWarm`: o preenchimento em `Accent` cairia abaixo de 3:1 e o `MutedInk` sobre ele abaixo de 4.5:1.
- Wear: todo texto passa; o mais fraco é `WearAccent` sobre `WearInk`, 4.73:1, no percentual de 5 h e no `%` ao lado dele.

Pendências conhecidas:

| Onde | Hoje | Correção |
| --- | --- | --- |
| `ControlBorder` (campo de texto, botão secundário, toggle desligado) | `#B0AEA5`, 2.11:1 | `#8E8D86`, 3.16:1 no `SurfaceCream` |
| Pílula selecionada dos seletores de provedor, conta e idioma | `#FAF9F5` sobre `#E8E6DC`, 1.19:1 | borda de 1dp em `MutedInk`, 5.27:1 |
| Rótulo do campo de texto focado | `Accent`, 3.70:1 | `AccentActive`, 5.14:1 |
| Ícones da barra de navegação | brancos sobre fundo claro, 1.14:1 (a confirmar em aparelho, o edge-to-edge decide o fundo) | `windowLightNavigationBar` (API 27+) |
| Wear: anel de 5 h preenchido contra o trilho | `WearAccent` sobre `WearTrack`, 2.79:1 | cor própria para o trilho dos anéis, `#2C2B28` (3.63:1); `WearTrack` segue como fundo das configurações |
| Wear: toggle ligado | `WearAccent` sobre `WearTrack`, 2.79:1 | borda clara no toggle ligado (medir antes) |
| Wear: borda do toggle desligado | `WearMeta` sobre `WearTrack`, 2.98:1 | `#8E8D86`, 3.27:1 |

## Ícone

High Water: disco de raio 32 centrado em 54,54 numa viewport de 108, cortado em três faixas. De cima para baixo: calota terracota até y 40.29, a marca da maré (vão reto de 4.57, de 40.29 a 44.86), faixa terracota até a onda, vão ondulado de 4.57 e a água. A onda tem linha base em y 59.14, amplitude 3.43 e comprimento 36.57, com crista no centro (x 54) para ficar simétrica nas bordas do disco. Os vãos mostram o fundo; em uma cor, o disco inteiro vira a cor e os vãos continuam vazios.

| Plataforma | Fundo | Calota e faixa | Água |
| --- | --- | --- | --- |
| Phone | `#F4EFE7` | `#C96442` | `#2B2118` |
| Wear | `#141413` | `#C96442` | `#FAF9F5` |

Fontes: `app/` e `wear/` `res/drawable/ic_launcher_foreground.xml`, `docs/favicon.svg` (água `#FAF9F5` no modo escuro), o logo do cabeçalho em `docs/index.html` e `docs/pt/index.html` e o ícone na `docs/images/og-image.png`.

## Voz

App em pt-BR, "você", frases curtas e diretas, sem jargão. Amostra: "Já pode voltar a usar."

## SEO

| Palavra-chave | Onde |
| --- | --- |
| Claude Code usage limit | title, H1, descrição |
| Claude usage tracker Android | descrição, FAQ |
| Codex usage limit | title, FAQ |
| Claude Wear OS | title |
| Claude 5-hour limit widget | descrição, recursos |
| limite de uso Claude Code | H1 PT, FAQ PT |
| uso do Claude no celular | title PT, descrição PT |
| limite do Codex | FAQ PT |

## Metadados do GitHub (aplicar na publicação)

- Repo: `tidemark`
- Descrição: `Tidemark: Claude Code & Codex usage limits on Android, Wear OS watch, widget, Tile and complications. 5-hour and weekly windows, reset alerts. Unofficial.`
- Website: `https://pendiego.github.io/tidemark/`
- Topics: `claude-code, codex, android, wear-os, wear-os-tile, android-widget, usage-tracker, usage-limits, rate-limit, ai-usage, kotlin, jetpack-compose, anthropic, chatgpt, smartwatch`
- Social preview: `docs/images/og-image.png`

## Checklist de publicação (BLOQUEADO até haver licença do upstream)

1. Obter do gahingwoo uma LICENSE (MIT/Apache-2.0) ou uma permissão escrita.
2. Adicionar `LICENSE` e o crédito.
3. Criar `pendiego/tidemark` e dar push.
4. Settings -> Pages -> branch `main`, `/docs`.
5. Aplicar os metadados acima.
6. Enviar `sitemap.xml` ao Google Search Console.
7. Criar uma Release com os APKs release (keystore real antes; hoje o release usa a debug key, ver `app/build.gradle.kts`).
