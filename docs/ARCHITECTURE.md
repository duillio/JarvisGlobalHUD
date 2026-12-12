# Arquitetura — JARVIS Global HUD

## Visão Geral dos 4 Módulos

```mermaid
flowchart LR
    APIs["APIs HTTPS\nBinance / CoinGecko\nAwesomeAPI / Open-Meteo"] --> Mobile["mobile-companion\n(Galaxy S25 Ultra)\nWorkManager + Alertas + Preview"]
    Mobile -->|"Wear OS Data Layer API\n/jarvis/telemetry\n/jarvis/config"| Wear["wear-companion\n(Galaxy Watch 8)\nDataStore + 7 Complications"]
    Wear -->|"ComplicationData\nSHORT_TEXT / LONG_TEXT / SMALL_IMAGE"| WF["watchface (WFF v2)\nXML Declarativo puro\nhasCode=false • 480x480"]
    Shared["shared (Kotlin JVM)\nModelos, Meeus Lunar,\nFormatadores, AlertEvaluator"] --> Mobile
    Shared --> Wear
```

## Decisões Arquiteturais

1. **Separação Estrita WFF (`watchface`):** O mostrador não contém código executável (`android:hasCode="false"`), seguindo rigorosamente a especificação do Watch Face Format v2 para Wear OS 5/6 (Galaxy Watch 8).
2. **Identidade Compatível para Data Layer:** Os módulos `mobile-companion` e `wear-companion` compartilham o mesmo `applicationId` (`com.duillio.jarvisglobalhud`) e a mesma assinatura, requisito obrigatório da Wear OS Data Layer API.
3. **Coloração Dinâmica em Tempo de Execução:** Em vez de duplicar bitmaps 480×480 para cada um dos 5 temas (o que quintuplicaria o uso de RAM), as camadas de brilho (`hud_glow_primary.png` e `hud_glow_secondary.png`) são geradas em luminância branca + alfa e tingidas dinamicamente via `tintColor="[CONFIGURATION.theme.0]"` e `[CONFIGURATION.theme.1]`.
4. **Resiliência Offline:** Todos os últimos dados válidos são persistidos em Jetpack DataStore em ambos os dispositivos, exibindo claramente o horário da última atualização (`HH:mm`) e status `OFFLINE` quando sem rede.
5. **Reaproveitamento sem Acoplamento:** O companion funciona de forma autônoma com APIs públicas HTTPS e oferece campos opcionais para apontar para instâncias próprias dos projetos `RadarTokens` e `VemChuva`.
