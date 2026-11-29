# 03 — Arquitetura

## Visão geral

```text
Main (admin check + modo GUI/headless)
      |
      v
HotkeyEngine  <---- Swing UI (MainFrame)
      |                 |
      |                 +--> applyConfig/save/reload/setArmed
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
                             +--> blacklist / combo / generationId
```

O callback do hook apenas converte o evento nativo e o coloca na fila. Nenhuma injeção acontece dentro do callback. A UI opera no engine por API thread-safe; o engine notifica listeners e a UI atualiza via EDT.

## Componentes

| Classe /_interface_ | Pacote | Responsabilidade |
| --- | --- | --- |
| `Main` | `org.example` | Bootstrap; exige admin, relança com UAC, seleciona GUI/headless |
| `HotkeyEngine` | `org.example.hk` | Engine controlável: start/shutdown, estado armado, applyConfig/save/reload, listeners |
| `HotkeyApplication` | `org.example.hk` | Modo headless/console |
| `MainFrame` | `org.example.hk.ui` | GUI Swing para status e configuração |
| `KeyListPanel`/`KeyCaptureDialog` | `org.example.hk.ui` | Edição e captura de listas de teclas |
| `AdminElevation` | `org.example.hk.win32` | Verifica elevação e relança processo como administrador |
| `Win32KeyboardHook` | `org.example.hk.win32` | Registra `WH_KEYBOARD_LL`, mantém message pump e traduz `KBDLLHOOKSTRUCT` |
| `KeyEvent` | `org.example.hk.model` | Registro imutável: `vk`, `scanCode`, `pressed`, `injected`, `timestamp` |
| `KeyStateTracker` | `org.example.hk.core` | Filtra injetados, aplica blacklist, combos, toggle e estado `ARMED` |
| `RepeatController` | `org.example.hk.core` | Inicia/cancela repetidores por tecla usando `generationId`; reconfigura scheduler quando necessário |
| `SoundFeedback` | `org.example.hk.audio` | Tons curtos gerados em memória para ativação/desativação |
| `InputSink` | `org.example.hk.input` | Interface para envio de teclas: `sendDown(scanCode, extended)` e `sendUp(...)` |
| `SendInputSink` | `org.example.hk.input` | Implementação Windows via `SendInput` com `KEYEVENTF_SCANCODE` |
| `HidSink` | `org.example.hk.input` | Evolução futura; não implementada |
| `NativeTimer` | `org.example.hk.win32` | `timeBeginPeriod(1)` / `timeEndPeriod(1)` via winmm |
| `ConfigLoader` | `org.example.hk.config` | Leitura, validação e salvamento de `config/hk.properties` |
| `KeyCodes` | `org.example.hk.win32` | Mapeamento de nomes de teclas para VK e lista de teclas estendidas |

## Threads

1. **main/bootstrap**: verifica/administra elevação, escolhe GUI/headless e cria o engine.
2. **EDT (Swing)**: renderiza GUI e dispara ações do usuário; aplica mudanças chamando o engine fora de bloqueios longos.
3. **HookThread**: thread com `GetMessage`/`TranslateMessage`/`DispatchMessage`. O callback faz `CallNextHookEx` e enfileira o evento.
4. **DispatcherThread**: consome a fila e chama `KeyStateTracker`.
5. **Scheduler**: `ScheduledExecutorService` dimensionado por `max.concurrent.keys`. Pode ser recriado em `applyConfig` quando esse valor muda. Cada tarefa verifica `generationId` antes de enviar.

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

1. `AdminElevation.isProcessElevated()`; se não, relança com UAC e encerra a instância atual.
2. `ConfigLoader.load()` — lê `config/hk.properties` ou usa padrões.
3. `HotkeyEngine.start()`: `NativeTimer.begin(1)`, cria sink/controller/tracker/hook, inicia dispatcher.
4. GUI padrão: `MainFrame.launch(engine)`; headless: aguarda sinal de shutdown.
5. `applyConfig/save/reload` podem ocorrer em runtime.
6. Shutdown: `RepeatController.shutdown()` (stopAll + sendUp pendentes), fecha som, remove hook, encerra dispatcher, `NativeTimer.end(1)`.

## Decisões de implementação

- O hook nunca chama `SendInput` diretamente.
- `generationId` é um `long` atômico por tecla; incrementado a cada novo `down`.
- O jitter é aplicado ao intervalo, não à duração de pressão.
- `SendInputSink` é a única implementação de `InputSink` na v1; a interface existe para permitir `HidSink` depois sem mudar o core.
