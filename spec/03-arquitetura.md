# 03 — Arquitetura

## Visão geral

```text
Teclado físico
      |
      v
WH_KEYBOARD_LL (JNA / user32.dll)  -->  HookThread (message pump)
      |
      v
BlockingQueue<KeyEvent>
      |
      v
DispatcherThread  -->  KeyStateTracker  -->  RepeatController
                             |                     |
                             |                     v
                             |              SchedulerThreads --> InputSink --> SendInput
                             |
                             +--> blacklist / generationId
```

O callback do hook apenas converte o evento nativo e o coloca na fila. Nenhuma injeção acontece dentro do callback, pois hooks de baixo nível têm limite de tempo e não devem fazer trabalho pesado.

## Componentes

| Classe /_interface_ | Pacote | Responsabilidade |
| --- | --- | --- |
| `Main` | `org.example` | Ponto de entrada existente; delega para `HotkeyApplication.run()` |
| `HotkeyApplication` | `org.example.hk` | Inicialização, configuração, instalação do hook, aguardo de shutdown e limpeza |
| `Win32KeyboardHook` | `org.example.hk.win32` | Registra `WH_KEYBOARD_LL`, mantém message pump e traduz `KBDLLHOOKSTRUCT` |
| `KeyEvent` | `org.example.hk.model` | Registro imutável: `vk`, `scanCode`, `pressed`, `injected`, `timestamp` |
| `KeyStateTracker` | `org.example.hk.core` | Filtra injetados, aplica blacklist, mantém `IDLE`/`HELD` e estado `ARMED` |
| `RepeatController` | `org.example.hk.core` | Inicia/cancela repetidores por tecla usando `generationId` |
| `SoundFeedback` | `org.example.hk.audio` | Tons curtos gerados em memória para ativação/desativação |
| `InputSink` | `org.example.hk.input` | Interface para envio de teclas: `sendDown(scanCode, extended)` e `sendUp(...)` |
| `SendInputSink` | `org.example.hk.input` | Implementação Windows via `SendInput` com `KEYEVENTF_SCANCODE` |
| `HidSink` | `org.example.hk.input` | Evolução futura; não implementada na v1 |
| `NativeTimer` | `org.example.hk.win32` | `timeBeginPeriod(1)` / `timeEndPeriod(1)` via winmm |
| `ConfigLoader` | `org.example.hk.config` | Leitura de `config/hk.properties` com valores padrão |
| `KeyCodes` | `org.example.hk.win32` | Mapeamento de nomes de teclas para VK e lista de teclas estendidas |

## Threads

1. **main**: carrega config, ajusta timer, instala hook e aguarda sinal de encerramento. Registra `shutdown hook` da JVM.
2. **HookThread**: unique thread com `GetMessage`/`TranslateMessage`/`DispatchMessage`. O callback `CallNextHookEx` e enfileira o evento.
3. **DispatcherThread**: consome a fila e chama `KeyStateTracker`.
4. **Scheduler**: `ScheduledExecutorService` com pool dimensionado ao número máximo de teclas simultâneas previstas (padrão: 4). Cada tarefa verifica `generationId` antes de enviar.

## Detalhes Win32 (JNA)

- `SetWindowsHookEx(WH_KEYBOARD_LL = 13, proc, hMod, 0)` com `hMod` obtido via `Kernel32.INSTANCE.GetModuleHandle(null)`.
- `KBDLLHOOKSTRUCT`: `vkCode`, `scanCode`, `flags`, `time`, `dwExtraInfo`. Em `flags`, `LLKHF_EXTENDED = 0x01` identifica teclas estendidas e `LLKHF_INJECTED = 0x10` identifica eventos sintéticos.
- `CallNextHookEx` é sempre chamado para não interferir no teclado do sistema.
- `SendInput` com `INPUT.type = INPUT_KEYBOARD (1)`, `KEYBDINPUT.wVk = 0`, `wScan = scanCode`, `dwFlags` contendo `KEYEVENTF_SCANCODE (0x0008)`, opcionalmente `KEYEVENTF_EXTENDEDKEY (0x0001)` e `KEYEVENTF_KEYUP (0x0002)`.
- Teclas estendidas (setas, Home/End, Insert/Delete, PageUp/PageDown, NumLock, etc.) recebem `KEYEVENTF_EXTENDEDKEY`.
- `MapVirtualKey` pode ser usado para obter o scan code quando o hook não fornecer um valor confiável.

## Dependências

Adicionar ao `pom.xml`:

```xml
<dependency>
  <groupId>net.java.dev.jna</groupId>
  <artifactId>jna</artifactId>
  <version>5.17.0</version>
</dependency>
<dependency>
  <groupId>net.java.dev.jna</groupId>
  <artifactId>jna-platform</artifactId>
  <version>5.17.0</version>
</dependency>
```

O `maven-jar-plugin` define a classe principal `org.example.Main`, que delega para `HotkeyApplication.run()`. O `maven-shade-plugin` gera o JAR executável com JNA incluído e o `exec-maven-plugin` permite `mvn exec:java`.

## Sequência de inicialização

1. `ConfigLoader.load()` — lê `config/hk.properties` ou usa padrões.
2. `NativeTimer.begin(1)`.
3. Instalar hook na `HookThread`.
4. Iniciar `DispatcherThread`.
5. Aguardar `Ctrl+C` / sinal de shutdown.
6. `RepeatController.stopAll()` — cancelar gerações e liberar teclas pendentes.
7. Remover hook, encerrar threads, `NativeTimer.end(1)`.

## Decisões de implementação

- O hook nunca chama `SendInput` diretamente.
- `generationId` é um `long` atômico por tecla; incrementado a cada novo `down`.
- O jitter é aplicado ao intervalo, não à duração de pressão.
- `SendInputSink` é a única implementação de `InputSink` na v1; a interface existe para permitir `HidSink` depois sem mudar o core.
