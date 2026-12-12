# Guia de Instalação — Samsung Galaxy Watch 8 & Galaxy S25 Ultra

## 1. Ativar Modo Desenvolvedor e Depuração Sem Fio no Galaxy Watch 8

1. No relógio, abra **Configurações → Sobre o relógio → Informações do software**.
2. Toque **7 vezes** em **Versão do software** até ver *"Modo de desenvolvedor ativado"*.
3. Volte para **Configurações → Opções do desenvolvedor**.
4. Ative **Depuração de ADB** e **Depuração por Wi-Fi**.
5. Toque em **Depuração por Wi-Fi → Parear novo dispositivo** e anote o **IP:PORTA_PAREAMENTO** e o **Código de 6 dígitos**.

## 2. Parear e Conectar via ADB (PC e Relógio no mesmo Wi-Fi)

```powershell
# 1. Parear (apenas na primeira vez)
adb pair <IP_DO_RELOGIO>:<PORTA_PAREAMENTO>
# Digite o código de 6 dígitos quando solicitado

# 2. Conectar usando a porta principal exibida em "Depuração por Wi-Fi"
adb connect <IP_DO_RELOGIO>:<PORTA_CONEXAO>

# 3. Confirmar os seriais exatos conectados
adb devices -l
```

## 3. Instalar os APKs com Segurança

### Windows (PowerShell)
```powershell
.\scripts\install-windows.ps1 -WatchSerial <IP_DO_RELOGIO>:<PORTA> -PhoneSerial <SERIAL_S25_ULTRA>
```

### Linux / macOS
```bash
chmod +x scripts/install-linux.sh
./scripts/install-linux.sh <IP_DO_RELOGIO>:<PORTA> <SERIAL_S25_ULTRA>
```

> Os scripts nunca removem aplicativos existentes nem restauram o dispositivo — utilizam apenas `adb -s <SERIAL> install -r`.

## 4. Selecionar o Mostrador e Validar Sincronização

1. No Galaxy Watch 8, pressione e segure o mostrador atual → deslize até **Adicionar mostrador** → selecione **JARVIS Global HUD**.
2. Toque em **Personalizar** no relógio para escolher entre os 5 temas (`JARVIS ORIGINAL`, `IRON MAN`, `CYBERPUNK`, `MILITARY`, `ICE`), nível de animação (`ECO`, `NORMAL`, `TURBO`), segundos, mapa AOD e fuso secundário (`UTC`, `NYC`, `LON`).
3. Abra o app **JARVIS Global HUD Companion** no Galaxy S25 Ultra e toque em **ATUALIZAR DADOS & SINCRONIZAR RELÓGIO**.
4. Verifique no relógio que os 7 slots de complications (Clima, USD/BRL, BTC, Sparkline, Gráfico Dinâmico, Telemetria Rotativa e Status de Sync) exibem os dados atualizados.
