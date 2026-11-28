# HK Turbo-Repeat

Programa Windows (console) que monitora o teclado globalmente e repete automaticamente a tecla física que está sendo segurada. Enquanto `R`, por exemplo, estiver pressionada, o HK envia ciclos de `key down` + `key up` sintéticos em alta velocidade (padrão: a cada 5 ms, cerca de 200 ciclos/s) até a tecla ser solta.

O projeto usa JNA + Win32 (`WH_KEYBOARD_LL` e `SendInput`) e roda sem interface gráfica, sem driver e sem dispositivo adicional.

> **Aviso:** o HK não burla anti-cheat. Input injetado via `SendInput` é indistinguível de um teclado real apenas para aplicativos comuns. Use por sua conta e risco, preferencialmente em jogos sem anti-cheat conhecido, e com o mesmo nível de privilégio do jogo (por exemplo, executar como administrador se o jogo exigir).

## Funcionalidades

- Hook global de teclado (`WH_KEYBOARD_LL`) com filtro de eventos injetados (`LLKHF_INJECTED`), evitando loops de repetição.
- Ativação/desativação por `F8` (alterna apenas no `key down`; a tecla de toggle nunca é repetida), com feedback sonoro curto ao ativar/desativar.
- Repetidor independente por tecla, com `generationId` para cancelamento seguro ao soltar a tecla ou ao desativar o turbo.
- Injeção via `SendInput` usando **scan codes**, com suporte a teclas estendidas (setas, `Delete`, teclado numérico, etc.).
- Blacklist configurável: teclas excluídas têm o estado físico rastreado, mas não são repetidas nem injetadas. Assim, `CTRL + 1` gera apenas o `1` repetido, mantendo o `CTRL` físico.
- Exceção de combo: teclas excluídas listadas em `modifier.combo.keys` (padrão: `D`) repetem somente enquanto um modificador estiver segurado — `CTRL + D` repete, `D` sozinho não.
- Lista de permissão `repeat.keys` para restringir o turbo a teclas específicas.
- Jitter absoluto de ±1 ms no intervalo e ajuste da resolução do timer do Windows (`timeBeginPeriod(1)` / `timeEndPeriod(1)`) para intervalos de 5 ms reais.
- Encerramento limpo com `Ctrl+C`: cancela repetidores, libera teclas pendentes, remove o hook e restaura o timer.

Fora de escopo: macros sequenciais, interface gráfica, configuração em tempo real, driver kernel-mode/HID, Linux/macOS e evasão de anti-cheat.

## Requisitos

- Windows
- JDK 26
- Maven

## Build e execução

```powershell
mvn package
java --enable-native-access=ALL-UNNAMED -jar target\hotkey-1.0-SNAPSHOT.jar
```

A flag `--enable-native-access=ALL-UNNAMED` evita o aviso de acesso nativo do JNA no Java 26. Também é possível executar sem gerar o JAR:

```powershell
mvn exec:java
```

O programa inicia em estado `DISARMED` (turbo desligado). Pressione `F8` para ativar; `F8` novamente desativa. Encerre com `Ctrl+C`.

## Configuração

As configurações ficam em `config/hk.properties`, na raiz do projeto (diretório de execução). Se o arquivo não existir, os valores padrão são usados. Alterações exigem reiniciar o programa.

| Propriedade | Padrão | Descrição |
| --- | --- | --- |
| `toggle.key` | `F8` | Tecla que liga/desliga o turbo. É sempre adicionada à blacklist. |
| `excluded.keys` | `F8,CTRL,SHIFT,ALT,WIN,TAB,W,A,S,D,SPACE` | Teclas que não são repetidas. |
| `modifier.combo.keys` | `D` | Teclas excluídas que podem repetir enquanto um modificador estiver segurado. |
| `repeat.keys` | `1,2,3,4,5,6,q,e,r,t,f,c,v,g,h,NUM 7,NUM 8,NUM 5,NUM 4,D` | Teclas permitidas. Vazio = todas as não excluídas. |
| `interval.ms` | `5` | Intervalo entre ciclos (1–1000 ms). |
| `hold.ms` | `2` | Duração do `key down` sintético. |
| `jitter.ms` | `1` | Variação absoluta aplicada ao intervalo; o efetivo nunca fica abaixo de 1 ms. |
| `log.enabled` | `false` | Log de eventos relevantes no console. |
| `sound.enabled` | `true` | Tom curto ao ativar/desativar. |
| `max.concurrent.keys` | `4` | Máximo de teclas repetidas simultaneamente (1–32). |

Nomes aceitos para teclas: `A`–`Z`, `0`–`9`, `F1`–`F12`, `CTRL`, `SHIFT`, `ALT`, `WIN`, `SPACE`, `ENTER`, `TAB`, `ESC`, `INSERT`, `DELETE`, `HOME`, `END`, `PAGEUP`, `PAGEDOWN`, `UP`, `DOWN`, `LEFT`, `RIGHT` e `NUM0`–`NUM9` (também `NUM 7`, `NUMPAD7`, `NUMPAD 7`). Valores inválidos são ignorados com aviso e substituídos pelo padrão.

Exemplo — taxa mais lenta, para jogos com polling baixo:

```properties
interval.ms=50
hold.ms=20
jitter.ms=5
```

## Como funciona

```text
Teclado físico
      v
WH_KEYBOARD_LL (JNA) --> BlockingQueue<KeyEvent> --> DispatcherThread
                                                          |
                                                          v
                                              KeyStateTracker (toggle, blacklist,
                                              IDLE/HELD, combos, generationId)
                                                          |
                                                          v
                                              RepeatController --> ScheduledExecutor
                                                          |          (uma tarefa por tecla)
                                                          v
                                                     SendInputSink
```

O callback do hook apenas traduz o evento e o enfileira — nenhuma injeção acontece nele, pois hooks de baixo nível têm limite de tempo de execução. `InputSink` é uma interface, reservada para uma futura implementação HID/driver sem alterar o núcleo.

### Estrutura do código

```
src/main/java/org/example/
├── Main.java                     # ponto de entrada: delega para HotkeyApplication.run()
└── hk/
    ├── HotkeyApplication.java    # inicialização, shutdown hook e limpeza
    ├── core/
    │   ├── KeyStateTracker.java  # estados ARMED/DISARMED, IDLE/HELD, blacklist e combos
    │   └── RepeatController.java # repetidores por tecla e jitter
    ├── input/
    │   ├── InputSink.java        # interface de envio de teclas
    │   └── SendInputSink.java    # implementação Win32 com scan codes
    ├── win32/
    │   ├── Win32KeyboardHook.java # WH_KEYBOARD_LL + message pump
    │   ├── NativeTimer.java       # timeBeginPeriod / timeEndPeriod
    │   └── KeyCodes.java          # nomes -> VK e teclas estendidas
    ├── config/
    │   ├── Config.java            # configuração imutável
    │   └── ConfigLoader.java      # leitura de config/hk.properties com fallback
    ├── model/KeyEvent.java        # evento imutável (vk, scanCode, pressed, injected...)
    ├── audio/SoundFeedback.java   # tons de ativação/desativação
    └── util/Log.java              # log opcional
```

## Documentação

A especificação completa está em [`spec/`](spec/README.md): visão geral, comportamento, arquitetura, configuração, riscos, plano de testes e decisões registradas.
