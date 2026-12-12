# APIs Externas e Integrações

Todas as consultas utilizam exclusivamente **HTTPS** (`android:usesCleartextTraffic="false"`), sem chaves de API embutidas no código-fonte.

| Domínio | Fonte Primária | Fallback | Dados Coletados | Intervalo Alvo |
| :--- | :--- | :--- | :--- | :--- |
| **Criptomoedas (BTC, ETH, SOL)** | Binance Public API (`/api/v3/ticker/24hr` e `/api/v3/klines`) | CoinGecko (`/api/v3/simple/price`) | Preço USD, variação 24h, volume 24h, série horária (16h) para sparkline e barras | 5–15 min (WorkManager + manual) |
| **Câmbio USD/BRL** | AwesomeAPI (`economia.awesomeapi.com.br/json/last/USD-BRL`) | Frankfurter (`api.frankfurter.app`) | Cotação `bid` e variação `%` | 15 min |
| **Meteorologia** | Open-Meteo (`api.open-meteo.com/v1/forecast`) | Cache local | Temp atual, mín/máx, prob. chuva `%`, precipitação mm, código WMO, risco de tempestade | 30 min |
| **Fase Lunar** | Cálculo astronômico local (`LunarCalculator`) | — | Fase PT-BR, iluminação `%`, idade lunar (100% offline) | Contínuo |

## Integração Opcional com Projetos Existentes

- **RadarTokens (`duillio/radartokens`):** Campo configurável na aba *APIs & Alertas* para informar a URL do backend FastAPI caso deseje centralizar consultas de mercado.
- **VemChuva (`duillio/vemchuva`):** Campo configurável na aba *APIs & Alertas* para apontar para o backend meteorológico existente.
- Nenhum arquivo dos repositórios `radartokens` ou `vemchuva` foi modificado.
