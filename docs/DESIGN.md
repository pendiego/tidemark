# Design system do Tidemark

Regras para celular, widget, relógio e Tile. A identidade é papel, terracota, serifa e maré. O site em `docs/` tem réplicas próprias (`site.css`, `tide.js`) e não usa este código.

## Princípios

1. **Terracota** quer dizer uso da janela de 5 horas, marca ou foco. Não use para outra coisa.
2. **Vermelho** quer dizer 90% ou mais, ou "vai acabar antes de renovar". Sempre vem com número ou texto: a cor nunca é o único sinal.
3. **Só a barra flutuante tem sombra.** O resto separa com fundo ou linha.
4. **Um gráfico, um significado.** O topo e o detalhe usam o mesmo `UsageChart`; água é uso, linha tracejada é a projeção, traço vertical é a renovação.
5. **Número acima do tanque.** A água nunca cruza texto.

## Cor

Fonte única: `brand/src/main/res/values/colors.xml` (claro), `values/palette_dark.xml` (`dark_*`, escuro) e `values-night/colors.xml` (só aponta para os `dark_*`). Celular e widget seguem o tema do sistema. O relógio é sempre escuro e usa `dark_*` sobre preto (`wear_bg`).

| Recurso | Claro | Escuro | Uso |
| --- | --- | --- | --- |
| `bg` | `#F5F4ED` | `#141413` | fundo da tela |
| `surface_cream` | `#FAF9F5` | `#1F1E1C` | cartão, folha, texto sobre `ink` |
| `surface_warm` | `#E8E6DC` | `#2C2B28` | trilho, barra, campo agrupado |
| `ink` | `#141413` | `#FAF9F5` | texto principal |
| `ink2` | `#3D3D3A` | `#CFCDC3` | texto de apoio, janelas longas |
| `muted_ink` | `#5E5D59` | `#B0AEA5` | legendas |
| `paper_line` | `#DEDCD2` | `#3D3D3A` | linhas decorativas |
| `control_border` | `#8E8D86` | `#87867F` | borda de controle, referência no gráfico |
| `accent` | `#C96442` | `#D9754F` | janela de 5h, marca, foco |
| `accent_active` | `#A9502F` | `#E8936F` | terracota em texto e ícone ativo |
| `danger_ink` | `#B53333` | `#F0857B` | 90% ou mais, erro |
| `status_ink` | `#476044` | `#9DBB98` | "Conectado" |
| `on_accent` | `#141413` | `#141413` | texto e marcas sobre `accent` |

Cor de uma janela de uso: 90% ou mais → `danger_ink`; 5 horas → `accent`; as outras → `ink2`. No celular e no widget: `WindowUsage.colorRes`, `windowColor()` e `onWindowColor()`. No relógio: `windowColor(kind, percent)`.

Contraste (WCAG 2.2): texto 4.5:1; gráfico e borda de controle 3:1. `PaletteContrastTest` confere os pares nos dois temas e no preto do relógio. `accent` não serve para texto comum sobre fundo claro: use `accent_active`. Logos de provedor, contornos de cartão e linhas são decorativos.

## Tipo

Celular (`AppTypography`):

| Estilo | Tamanho | Papel |
| --- | --- | --- |
| `displayMedium` | 44/48 | percentual grande do detalhe |
| `headlineMedium` | 28/36 serifa | título de tela e veredito do topo |
| `headlineSmall` | 28/34 | percentual do tanque, código de login |
| `titleLarge` | 20/28 serifa | conta, folha, seção |
| `titleMedium` | 16/24 | título de linha, botão |
| `bodyLarge` | 16/24 | texto corrido |
| `bodyMedium` | 14/20 | ajuda, legenda, rótulo de gráfico |
| `labelLarge` | 14/20 | valor curto, ação em texto, aba |

Números usam algarismos tabulares. Texto para copiar usa `.code()`.

Relógio (`WearType`): `Number` 36/40, `NumberUnit` 20, `Title` 15/18 serifa, `Body` 14/18, `Label` 14/18, `Caption` 12/16. Nada abaixo de 12sp.

Widget (`values/widget_styles.xml`): `Widget.Tidemark.Title`, `.Label` (12sp) e `.Percent`. O layout só declara `textSize` quando o tamanho difere.

## Espaço, forma e movimento

| Token | Valor |
| --- | --- |
| `Space.xs`, `s`, `m`, `l`, `xl`, `xxl` | 4, 8, 12, 16, 24, 32dp |
| `MaterialTheme.shapes.small`, `medium`, `large` | 8, 12, 16dp |
| `Motion.Exit`, `Fast`, `Base` | 90, 150, 220ms |
| `Motion.Water`, `Settle` | 900, 1800ms |

Alvo de toque: 48dp. O desenho, e não a área de toque, alinha com a margem (ver a seta de voltar e `TextAction(alignStart = true)`). O onboarding tem coreografia própria de durações.

## Componentes do celular (`design/`)

| Componente | Quando usar |
| --- | --- |
| `TidemarkTheme` | raiz de qualquer tela |
| `ScreenColumn` | corpo rolável de uma tela, já livre da barra inferior |
| `ViewHeading`, `SectionTitle` | título de tela e de seção |
| `PaperCard`, `HorizontalRule` | agrupar e separar |
| `PrimaryButton` | a ação principal da tela |
| `SecondaryButton` | ação alternativa |
| `DangerButton` | ação que apaga algo |
| `TextAction` | ação leve dentro de um texto ou cartão |
| `SettingRow`, `AppToggle` | liga/desliga |
| `SegmentedSwitch` | escolher entre 2 ou 3 visões |
| `AppTextField` | qualquer campo de texto |
| `AppSheet`, `SheetTitle`, `SheetOption` | folha inferior |
| `ErrorText`, `CenteredNote` | erro (anunciado pelo leitor de tela) e nota |
| `Tank`, `UsageChart`, `ChartTimes`, `RollingPercent`, `TideIcon` | visualização de uso |
| `BrandIcon`, `Wordmark`, `AppIcons` | ícones |

## Relógio

- Texto de 12sp ou mais; alvo de toque de 48dp; fundo preto.
- Tudo cabe em 192dp. Abaixo de 225dp de largura as margens diminuem e só a janela secundária mais cheia aparece; com fonte acima de 1.1 também, e os dois juntos escondem as secundárias.
- O número grande segue a cor do anel de fora, porque o anel não tem rótulo.
- No Tile, a primeira leitura é `accent` no anel e no número; a segunda é `ink2` no anel e `ink` no número; 90% ou mais é `danger_ink` nos dois.
- A legenda de uma janela vem de `windowCaption`, no app e no Tile.

## Exceções

- Widget `wide` e `full`: legendas em 11sp. Com 12sp o texto era cortado no tamanho mínimo.
- Abaixo da API 31 a barra do widget segue a posição (`widget_meter_five`, `widget_meter_week`), não a janela nem o limite de 90%.
- Tile: tamanhos em sp declarados no próprio serviço, porque ProtoLayout não usa `WearType`.

## Testes de imagem

As imagens ficam em `app/src/test/screenshots/` e `wear/src/test/screenshots/`. Rode um módulo por vez, na raiz:

```bat
gradlew.bat :app:verifyRoborazziDebug     :: confere
gradlew.bat :app:recordRoborazziDebug     :: regrava
```

Ao mudar UI: rode o `verify`, abra as diferenças em `build/outputs/roborazzi/`, regrave só o que for intencional e olhe cada imagem antes de commitar. A conferência é local: a renderização pode variar entre Windows e Linux, então a CI roda os testes sem comparar imagens. O Tile não tem teste de imagem: confira no emulador.

## Receitas

**Nova tela.** `ScreenColumn` dentro de `AppFrame`; título com `ViewHeading`; só tokens (`Space`, `shapes`, cores de `design`). Adicione um caso claro e um escuro em `ScreensTest`.

**Novo provedor.** Entrada em `Provider`; ícone `ic_brand_<id>.xml` em `brand/src/main/res/drawable/`; ramos em `Provider.icon` (celular), `brandRes` e recursos do Tile (relógio, suba `RESOURCES_VERSION`); textos de conexão em `AccountsScreen`.

**Nova janela de uso.** Entrada em `WindowKind` e em `windowLabel` do relógio; a cor vem de `colorRes`/`windowColor`, sem escolher outra; confira três janelas lado a lado no celular e em 192dp no relógio.

**Nova cor.** Claro em `values/colors.xml`, escuro em `palette_dark.xml`, ponteiro em `values-night/colors.xml`, acessor em `design/Color.kt` e par em `PaletteContrastTest`.

## Referências

| Regra | Fonte |
| --- | --- |
| Estender `MaterialTheme` | https://developer.android.com/develop/ui/compose/designsystems/custom |
| Qualidade no relógio (texto, toque, fundo, 192dp) | https://developer.android.com/docs/quality-guidelines/wear-app-quality |
| Ponto de corte de 225dp | https://developer.android.com/training/wearables/compose/screen-size |
| Tiles | https://developer.android.com/design/ui/wear/guides/surfaces/tiles/bestpractices |
| Widgets | https://developer.android.com/develop/ui/views/appwidgets/enhance |
| Contraste e uso de cor (SC 1.4.1, 1.4.3, 1.4.11) | https://www.w3.org/WAI/WCAG22/Understanding/ |
| Um gráfico, um significado | https://developer.apple.com/design/human-interface-guidelines/activity-rings |
