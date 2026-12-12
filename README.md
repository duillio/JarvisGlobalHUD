# JARVIS Global HUD — Galaxy Watch 8 (Wear OS)

Mostrador futurista interativo e animado desenvolvido especificamente para o **Samsung Galaxy Watch 8 (44 mm • 480×480 Super AMOLED • Wear OS)**, construído sobre **Watch Face Format (WFF v2)** em camadas independentes e integrado aos aplicativos auxiliares **Wear OS Companion** e **Android Mobile Companion** (Samsung Galaxy S25 Ultra).

<p align="center">
  <img src="assets/previews/preview_jarvis_original.png" alt="JARVIS Global HUD - Tema Original" width="320" />
  <img src="assets/previews/jarvis_hud_animated.gif" alt="JARVIS Global HUD - Animações" width="320" />
</p>

## Temas Visuais & Modo Always-On Display (AOD)

<p align="center">
  <img src="assets/previews/preview_themes_and_aod.png" alt="5 Temas + AOD" width="760" />
</p>

1. **JARVIS ORIGINAL** — Dourado/Laranja, Ciano e Azul Elétrico (padrão).
2. **IRON MAN** — Vermelho e Dourado.
3. **CYBERPUNK** — Rosa/Magenta, Roxo e Azul.
4. **MILITARY** — Verde Militar e Âmbar.
5. **ICE** — Branco Gelo e Azul Claro.
6. **AOD Burn-in Safe** — Fundo 100% preto OLED, apenas **2,81% de pixels iluminados**, **0,19 MB** de memória e mapa opcional atenuado.

---

## Principais Recursos

- **Watch Face Format v2 Puro (`hasCode="false"`):** Zero código executável no APK do mostrador, total conformidade com Wear OS 5/6 e Galaxy Watch 8.
- **Horário & Data em PT-BR (24h):** Relógio digital de alto contraste com segundos opcionais e data formatada (`SÁB 12 DEZ`).
- **Telemetria Real do Relógio:**
  - **Bateria:** Percentual real + barra dinâmica de 3 níveis (Verde `>50%`, Amarelo `20–50%`, Vermelho `<20%`).
  - **Frequência Cardíaca:** BPM real com pulsação decorativa e indicação `FC --` quando indisponível.
  - **Passos:** Progresso real sobre meta configurável (padrão 10.000 passos).
- **Mapa-Múndi Holográfico Central:** Continentes em dot-matrix luminoso com destaque ao **Brasil (São Paulo)**, conexões holográficas decorativas entre **São Paulo, Nova York, Londres, Dubai, Tóquio, Singapura e Sydney**, radar rotativo declarativo, partículas de energia e faixa dinâmica Dia/Noite sincronizada com o horário solar UTC.
- **3 Níveis de Animação:** `ECO` (máxima autonomia), `NORMAL` (equilíbrio) e `TURBO` (radar rápido + pulso no hub Brasil).
- **Dados Reais via Smartphone Companion (Wear OS Data Layer API):**
  - **Criptomoedas (Binance + fallback CoinGecko):** BTC, ETH, SOL, variação 24h, volume, histórico 24h e minigráfico sparkline.
  - **Câmbio (AwesomeAPI + fallback Frankfurter):** Cotação USD/BRL e variação percentual.
  - **Meteorologia (Open-Meteo):** Temperatura, mín/máx, probabilidade de chuva e risco de tempestade (padrão: **Assis-SP**, configurável).
  - **Fase da Lua:** Cálculo astronômico offline (Meeus).
  - **Integração Opcional:** Campos de URL para reutilização dos seus backends `RadarTokens` e `VemChuva` sem modificar esses repositórios.
- **Gráfico Inferior Dinâmico:** Selecionável entre *Volume BTC*, *Preço BTC*, *Histórico de Passos* ou *Equalizador HUD* (sem nunca exibir dados simulados como financeiros reais).
- **Notificações Inteligentes:** Alertas configuráveis com deduplicação por cooldown (variação BTC ±5%, limites de preço, chuva alta, tempestade, bateria `<20%` e falha de sincronização).

---

## Estrutura do Repositório

```text
JarvisGlobalHUD/
├── watchface/           # APK WFF v2 puro (JarvisGlobalHUD-WatchFace.apk)
├── wear-companion/      # App Wear OS + 7 ComplicationDataSourceServices
├── mobile-companion/    # App Android Companion (APIs HTTPS + Data Layer + Alertas)
├── shared/              # Modelos compartilhados, Meeus lunar, formatadores e motor de alertas
├── assets/              # Mapas, animações, ícones, temas e prévias (PNG + GIF)
├── scripts/             # Gerador de assets, validador de memória WFF, build e instaladores ADB
├── docs/                # Arquitetura, APIs, Instalação, Conformidade WFF, Roadmap, Changelog
└── .github/workflows/   # CI automatizado (validação WFF + testes + APKs)
```

---

## Compilação Rápida

```powershell
# Windows (PowerShell)
.\scripts\build-apks.ps1
```

Os três APKs serão gerados em `dist/`:
- `JarvisGlobalHUD-WatchFace.apk`
- `JarvisGlobalHUD-WearCompanion.apk`
- `JarvisGlobalHUD-MobileCompanion.apk`

---

## Instalação no Galaxy Watch 8 & Galaxy S25 Ultra

Consulte o guia completo passo a passo em [docs/INSTALLATION.md](docs/INSTALLATION.md) ou use os scripts seguros com seleção explícita de serial:

```powershell
# Listar seriais
adb devices -l

# Instalar especificando os seriais exatos
.\scripts\install-windows.ps1 -WatchSerial <SERIAL_WATCH8> -PhoneSerial <SERIAL_S25>
```

---

## Documentação Adicional

- [Arquitetura do Sistema](docs/ARCHITECTURE.md)
- [APIs Externas e Integrações](docs/APIS.md)
- [Guia Completo de Instalação (ADB / Sem Fio)](docs/INSTALLATION.md)
- [Conformidade Watch Face Format & Consumo de Memória](docs/WFF_COMPLIANCE.md)
- [Roadmap](docs/ROADMAP.md) • [Changelog](docs/CHANGELOG.md)

## Licença

Código-fonte original distribuído sob a licença **MIT** ([LICENSE](LICENSE)). Sem logotipos ou marcas registradas da Casio ou Marvel.
