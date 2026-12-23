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
- Disclaimer obrigatório: "Tidemark is an independent, unofficial project. It is not affiliated with, endorsed by or sponsored by Anthropic, OpenAI or any other AI company. Claude and Claude Code are trademarks of Anthropic, PBC; Codex and ChatGPT are trademarks of OpenAI."

## Paleta e contraste

Ver [`DESIGN.md`](DESIGN.md#cor). Ícone do app e site mantêm as cores abaixo.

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
- Descrição: `Tidemark: Claude Code & Codex usage limits on Android, Wear OS watch, widget, Tile and complications. 5-hour and weekly windows, reset alerts. Unofficial, not affiliated with Anthropic, OpenAI or any other AI company.`
- Website: `https://pendiego.github.io/tidemark/`
- Topics: `claude-code, codex, android, wear-os, wear-os-tile, android-widget, usage-tracker, usage-limits, rate-limit, ai-usage, kotlin, jetpack-compose, anthropic, chatgpt, smartwatch`
- Social preview: `docs/images/og-image.png`

## Checklist de publicação

1. Enviar `sitemap.xml` ao Google Search Console.
2. Subir a social preview em Settings (não há API para isso).
3. Criar uma Release com os APKs release (keystore real antes; hoje o release usa a debug key, ver `app/build.gradle.kts`).
