# HK Turbo-Repeat

Programa Windows que monitora o teclado globalmente e repete automaticamente a tecla física que está sendo segurada. Enquanto `R`, por exemplo, estiver pressionada, o HK envia ciclos de `key down` + `key up` sintéticos em alta velocidade (padrão: a cada 5 ms, cerca de 200 ciclos/s) até a tecla ser solta.

O projeto usa JNA + Win32 (`WH_KEYBOARD_LL` e `SendInput`). A execução padrão abre uma interface gráfica Swing para configurar e controlar o turbo; também há modo console/headless.

> **Aviso:** o HK não burla anti-cheat. Input injetado via `SendInput` é indistinguível de um teclado real apenas para aplicativos comuns. Use por sua conta e risco, preferencialmente em jogos sem anti-cheat conhecido.
> 
> **Administrador obrigatório:** o HK sempre deve iniciar como administrador. Se não estiver elevado, ele solicita UAC e relança o próprio processo; se a elevação for negada, não inicia.

## Funcionalidades

- Interface gráfica para configurar e controlar o turbo em tempo real.
- Hook global de teclado (`WH_KEYBOARD_LL`) com filtro de eventos injetados (`LLKHF_INJECTED`), evitando loops de repetição.
- Ativação/desativação pela GUI ou pela tecla de toggle configurada (padrão `F8`), com feedback sonoro curto ao ativar/desativar.
- Repetidor independente por tecla, com `generationId` para cancelamento seguro ao soltar a tecla ou ao desativar o turbo.
- Injeção via `SendInput` usando **scan codes**, com suporte a teclas estendidas (setas, `Delete`, teclado numérico, etc.).
- Blacklist configurável: teclas excluídas têm o estado físico rastreado, mas não são repetidas nem injetadas. Assim, `CTRL + 1` gera apenas o `1` repetido, mantendo o `CTRL` físico.
- Exceção de combo: teclas excluídas listadas em `modifier.combo.keys` (padrão: `D`) repetem somente enquanto um modificador estiver segurado — `CTRL + D` repete, `D` sozinho não.
- Lista de permissão `repeat.keys` para restringir o turbo a teclas específicas. Vazio = todas as não excluídas.
- Jitter absoluto padrão de ±1 ms no intervalo e ajuste da resolução do timer do Windows (`timeBeginPeriod(1)` / `timeEndPeriod(1)`).
- Encerramento limpo: cancela repetidores, libera teclas pendentes, remove o hook e restaura o timer.

Fora de escopo: macros sequenciais, driver kernel-mode/HID, Linux/macOS e evasão de anti-cheat.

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

Por padrão, o HK abre a **interface gráfica**. Para o modo antigo de console:

```powershell
java --enable-native-access=ALL-UNNAMED -jar target\hotkey-1.0-SNAPSHOT.jar --headless
```

O programa inicia em estado `DISARMED` (turbo desligado). Use a GUI ou a tecla de toggle configurada para ligar/desligar. No modo GUI, fechar a janela encerra o app; no headless, use `Ctrl+C`.

## Gerar executável (.exe)

### App-image (pasta portátil, não é um único exe)

Pré-requisito: JDK 26 com `jpackage` disponível no `PATH`. Para `--type app-image`, o WiX não é necessário.

```powershell
mvn clean package

# staging limpo: evita copiar target inteiro para dentro do app-image
Remove-Item -Recurse -Force .\dist\staging -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force .\dist\staging | Out-Null
Copy-Item .\target\hotkey-1.0-SNAPSHOT.jar .\dist\staging\

Remove-Item -Recurse -Force .\dist\HK-Turbo-Repeat -ErrorAction SilentlyContinue
jpackage `
  --type app-image `
  --name HK-Turbo-Repeat `
  --app-version 1.0.0 `
  --input dist/staging `
  --main-jar hotkey-1.0-SNAPSHOT.jar `
  --main-class org.example.Main `
  --dest dist `
  --java-options "--enable-native-access=ALL-UNNAMED"
```

O executável será gerado em `dist\HK-Turbo-Repeat\HK-Turbo-Repeat.exe`. A pasta `dist\HK-Turbo-Repeat` inclui o runtime embutido; **não distribua só o `.exe`**, distribua a pasta inteira (ou um `.zip` dela).

### Instalador Windows (um único arquivo .exe)

Pré-requisito: JDK 26 com `jpackage` no `PATH` e [WiX Toolset](https://wixtoolset.org/) instalado (gratuito).

```powershell
mvn clean package

# staging limpo
Remove-Item -Recurse -Force .\dist\staging -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force .\dist\staging | Out-Null
Copy-Item .\target\hotkey-1.0-SNAPSHOT.jar .\dist\staging\

Remove-Item -Recurse -Force .\dist-installer -ErrorAction SilentlyContinue
jpackage `
  --type exe `
  --name HK-Turbo-Repeat `
  --app-version 1.0.0 `
  --input dist/staging `
  --main-jar hotkey-1.0-SNAPSHOT.jar `
  --main-class org.example.Main `
  --dest dist-installer `
  --java-options "--enable-native-access=ALL-UNNAMED" `
  --win-menu `
  --win-shortcut `
  --win-per-user-install
```

O instalador será gerado em `dist-installer\` (ex.: `HK-Turbo-Repeat-1.0.0.exe`). Antes de distribuir, desinstale versões antigas e teste a instalação limpa. O config do usuário fica em `Documents\HK-Turbo-Repeat\hk.properties` e não é embutido no instalador.

## Configuração

Por padrão, as configurações são salvas em `Documents\HK-Turbo-Repeat\hk.properties` (pasta criada automaticamente). Se existir um `config\hk.properties` no diretório de execução, ele é usado para compatibilidade. A GUI pode aplicar alterações em tempo real e salvar nesse arquivo. O formato é reescrito pelo Java `Properties` (comentários/ordem podem não ser preservados).

| Propriedade | Padrão | Descrição | GUI |
| --- | --- | --- | --- |
| `toggle.key` | `F8` | Tecla que liga/desliga o turbo. É sempre adicionada à blacklist. | Sim |
| `excluded.keys` | `F8,CTRL,SHIFT,ALT,WIN,TAB,W,A,S,D,SPACE` | Teclas que não são repetidas. | Sim |
| `modifier.combo.keys` | `D` | Teclas excluídas que podem repetir enquanto um modificador estiver segurado. | Sim |
| `repeat.keys` | `1,2,3,4,5,6,q,e,r,t,f,c,v,g,h,NUM 7,NUM 8,NUM 5,NUM 4,D` | Teclas permitidas. Vazio = todas as não excluídas. | Sim |
| `interval.ms` | `5` | Intervalo entre ciclos (1–1000 ms). | Sim |
| `hold.ms` | `2` | Duração do `key down` sintético. | Sim |
| `jitter.ms` | `1` | Variação absoluta aplicada ao intervalo; o efetivo nunca fica abaixo de 1 ms. | Não (preservado ao salvar) |
| `log.enabled` | `false` | Log de eventos relevantes no console. | Sim |
| `sound.enabled` | `true` | Tom curto ao ativar/desativar. | Sim |
| `max.concurrent.keys` | `4` | Máximo de teclas repetidas simultaneamente (1–32). | Sim (reinicia controller) |

Nomes aceitos para teclas: `A`–`Z`, `0`–`9`, `F1`–`F12`, `CTRL`, `SHIFT`, `ALT`, `WIN`, `SPACE`, `ENTER`, `TAB`, `ESC`, `INSERT`, `DELETE`, `HOME`, `END`, `PAGEUP`, `PAGEDOWN`, `UP`, `DOWN`, `LEFT`, `RIGHT` e `NUM0`–`NUM9` (também `NUM 7`, `NUMPAD7`, `NUMPAD 7`). Valores inválidos são rejeitados na GUI ou ignorados com aviso no carregamento.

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
├── Main.java                     # bootstrap: admin obrigatório, GUI padrão, --headless
└── hk/
    ├── HotkeyEngine.java         # engine controlável: start/shutdown/apply/save/reload
    ├── HotkeyApplication.java    # modo headless/console
    ├── ui/
    │   ├── MainFrame.java        # janela Swing
    │   ├── KeyListPanel.java     # editor de listas de teclas
    │   ├── KeyCaptureDialog.java # captura de tecla
    │   └── SimpleDocumentListener.java
    ├── core/
    │   ├── KeyStateTracker.java  # estados ARMED/DISARMED, IDLE/HELD, blacklist e combos
    │   └── RepeatController.java # repetidores por tecla, jitter e reconfiguração
    ├── input/
    │   ├── InputSink.java        # interface de envio de teclas
    │   └── SendInputSink.java    # implementação Win32 com scan codes
    ├── win32/
    │   ├── AdminElevation.java    # checagem UAC/relaunch como administrador
    │   ├── Win32KeyboardHook.java # WH_KEYBOARD_LL + message pump
    │   ├── NativeTimer.java       # timeBeginPeriod / timeEndPeriod
    │   └── KeyCodes.java          # nomes -> VK e teclas estendidas
    ├── config/
    │   ├── Config.java            # configuração imutável
    │   └── ConfigLoader.java      # leitura/salvamento/validação de hk.properties
    ├── model/KeyEvent.java        # evento imutável (vk, scanCode, pressed, injected...)
    ├── audio/SoundFeedback.java   # tons de ativação/desativação
    └── util/Log.java              # log opcional
```

## Documentação

A especificação completa está em [`spec/`](spec/README.md): visão geral, comportamento, arquitetura, configuração, riscos, plano de testes e decisões registradas.
