# Conformidade Watch Face Format (WFF v2) & Consumo de Recursos

## Validação Automatizada (`WffMemoryValidator`)

| Métrica | Valor Medido | Limite Oficial Wear OS | Status |
| :--- | :--- | :--- | :--- |
| Resolução e Formato | `480×480` (`CIRCLE`) | 480×480 (Galaxy Watch 8 44mm) | ✅ Aprovado |
| Versão WFF | `2` (`minSdk 34`, compatível Wear OS 5 & 6) | WFF v2+ | ✅ Aprovado |
| Código Executável no WatchFace | `android:hasCode="false"` (0 classes) | Obrigatório `false` | ✅ Aprovado |
| Memória Modo Interativo | **4,69 MB** (24 drawables) | ≤ 100,00 MB | ✅ 95,3% de folga |
| Memória Modo Ambiente (AOD) | **0,19 MB** (1 drawable) | ≤ 10,00 MB | ✅ 98,1% de folga |
| Pixels Iluminados no AOD | **2,81%** | ≤ 15,0% (anti burn-in OLED) | ✅ Aprovado |

## Limitações Técnicas do WFF e Alternativas Implementadas

1. **Rotação automática de 10 s em Complications:** O Wear OS limita a frequência mínima de atualização periódica de `ComplicationDataSourceService` em segundo plano para proteger a bateria (intervalos de minutos, não 10 segundos contínuos). **Alternativa implementada:** a complication `RotatingTelemetryComplicationService` alterna a métrica a cada atualização do sistema e também sob demanda pelo toque/sincronização, enquanto o usuário pode escolher exatamente quais métricas entram na rotação.
2. **Gráficos financeiros em tempo real no WFF:** O XML declarativo não realiza chamadas HTTP nem desenha séries dinâmicas arbitrárias. **Alternativa implementada:** o `mobile-companion` coleta os klines reais da Binance e transmite ao `wear-companion`, que renderiza bitmaps nítidos (`HudChartBitmapRenderer`) fornecidos via complications `SMALL_IMAGE`.
3. **Frequência de atualização em segundo plano (WorkManager):** O Android impõe intervalo mínimo de **15 minutos** para tarefas periódicas `WorkManager` em segundo plano (Doze/App Standby). O botão de atualização manual no smartphone e no relógio permite sincronização imediata a qualquer momento.
4. **Animação de inicialização (wake-up):** O `PartAnimatedImage` usa `play="ON_VISIBLE"` para iniciar suavemente toda vez que a tela acorda, parando automaticamente ao entrar no modo `AMBIENT`.
5. **Conexões do mapa-múndi:** São estritamente efeitos visuais holográficos decorativos e a faixa Dia/Noite é calculada a partir do horário solar UTC via expressão declarativa WFF.
