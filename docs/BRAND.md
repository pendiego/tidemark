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

## Ícone

Anel terracota (raio externo 32, interno 26) centrado em 54,54 numa viewport de 108. Dentro, clip circular de raio 22: água com onda em y 56 e a marca da maré (barra terracota) em y 42.5, altura 3.

| Plataforma | Fundo | Anel e marca | Água |
| --- | --- | --- | --- |
| Phone | `#F4EFE7` | `#C96442` | `#2B2118` |
| Wear | `#141413` | `#C96442` | `#FAF9F5` |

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
