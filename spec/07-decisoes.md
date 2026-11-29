# 07 — Decisões registradas

Registro das escolhas feitas durante o planejamento, com as alternativas consideradas.

| # | Decisão | Alternativa considerada | Justificativa |
| --- | --- | --- | --- |
| D1 | HK = programa que executa ações quando uma tecla é pressionada | Interpretação genérica de atalho | Confirmação do usuário; levou ao comportamento de turbo-repeat |
| D2 | Repetir a mesma tecla enquanto ela estiver segurada | Repetir apenas uma tecla fixa | Exemplo dado pelo usuário com a tecla `R` |
| D3 | Input o mais próximo possível do sinal real do teclado | `Robot` simples | Usuário priorizou realismo; levou a scan codes e `SendInput` |
| D4 | Alvo: jogos | Uso geral / apps comuns | Confirmado pelo usuário; elevou o risco de anti-cheat no spec |
| D5 | Lista de teclas que não devem ser afetadas | Repetir qualquer tecla | Usuário citou `CTRL + 1`: `CTRL` preservado, `1` repetido |
| D6 | Modificadores da blacklist são rastreados, não injetados | Injetar combinacao completa | Evita duplicar `CTRL`; combinação depende do modificador físico |
| D7 | Nível de hardware se possível, senão `SendInput` | Apenas `SendInput` | Hardware real exige driver/HID; registrado como evolução futura via `InputSink` |
| D8 | Jogos sem anti-cheat conhecido | Jogos com anti-cheat específico | Usuário não informou jogos com anti-cheat; risco genérico mantido |
| D9 | Intervalo padrão de 5 ms | 50 ms | Pedido explícito do usuário; configurável para ajuste prático |
| D10 | Jitter absoluto de ±1 ms | ±10% (0,5 ms) ou sem jitter | Valor pedido pelo usuário; perceptível e acima da resolução efetiva |
| D11 | Hotkey `F8` para ligar/desligar | `F9`, `Insert`, sempre ativo | Escolha do usuário; `F8` entra na blacklist |
| D12 | Estrutura de spec em vários arquivos numerados | Documento único | Facilita localizar comportamento, arquitetura, riscos e testes |
| D13 | JNA + Win32 direto | JNativeHook + `Robot` | Controle sobre `LLKHF_INJECTED`, scan codes e timer de alta resolução |

## Decisões de implementação já aplicadas

- JNA 5.17.0 confirmado no `pom.xml`.
- Empacotamento: `maven-shade-plugin` gera `target/hotkey-1.0-SNAPSHOT.jar` executável com JNA incluído; `mvn exec:java` também funciona.
- Limite padrão de 4 teclas simultâneas via `max.concurrent.keys`; o agendador usa `ScheduledExecutorService`.
- Ponto de entrada mantido em `org.example.Main`, que chama `HotkeyApplication.run()`; o core fica em `org.example.hk` e subpacotes.
- `LLKHF_INJECTED = 0x10` e `LLKHF_EXTENDED = 0x01`, conforme a API Win32 (correção aplicada à spec).
- GUI Swing por padrão; `--headless/--console` mantém modo console.
- App exige administrador: `AdminElevation` verifica e relança com UAC antes de iniciar engine/UI.
- `HotkeyEngine` expõe API para GUI/headless; config é aplicável em runtime. `max.concurrent.keys` reinicia controller com segurança.
- `jitter.ms` padrão 1 ms permanece no config e é preservado ao salvar pela GUI, sem campo dedicado.
- `ConfigLoader.save()` usa `Properties.store`; comentários/ordem podem não ser preservados.
