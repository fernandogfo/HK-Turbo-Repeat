# Especificação — HK Turbo-Repeat

Status: implementado e em evolução (GUI + runtime configurável).

## Objetivo

Especificar um programa Windows que repete automaticamente a tecla física que está sendo segurada, em jogos, com o input o mais próximo possível de um teclado real dentro das limitações do modo usuário.

## Índice

- [01 — Visão geral](01-visao-geral.md)
- [02 — Comportamento](02-comportamento.md)
- [03 — Arquitetura](03-arquitetura.md)
- [04 — Configuração](04-configuracao.md)
- [05 — Riscos](05-riscos.md)
- [06 — Plano de testes](06-plano-de-testes.md)
- [07 — Decisões registradas](07-decisoes.md)

## Premissas fixadas

- Windows, JDK 26 e Maven.
- Jogos sem anti-cheat conhecido; risco de detecção permanece registrado em `05-riscos.md`.
- O app **deve iniciar como administrador**; sem elevação, solicita UAC e não opera em modo não-admin.
- GUI Swing por padrão; modo headless/console disponível por `--headless`/`--console`.
- Ativação por tecla de toggle configurável (padrão `F8`), pela GUI ou pelo teclado.
- Intervalo padrão de 5 ms, configurável; jitter padrão de ±1 ms (preservado no config; não exposto na GUI).
- Teclas excluídas por padrão: `F8`, `CTRL`, `SHIFT`, `ALT`, `WIN`, `TAB`, `W`, `A`, `S`, `D`, `SPACE`.
- Exceção de combo: `D` repete quando um modificador está segurado (por exemplo, `CTRL + D`), mas não repete sozinho.
- `repeat.keys` permite restringir o turbo a uma lista específica de teclas; vazio significa todas as não excluídas.
- Input via `SendInput` com scan codes; `InputSink` reserva espaço para implementação HID/driver no futuro.
- Nível de hardware real exige driver kernel ou dispositivo HID e fica fora do escopo.

## Estado da implementação

- `pom.xml`: JNA 5.17.0, JUnit 5, shade, `exec:java`, surefire.
- `config/hk.properties`: configuração padrão.
- `src/main/java/org/example/Main.java`: bootstrap com elevação obrigatória e seleção GUI/headless.
- `src/main/java/org/example/hk/HotkeyEngine.java`: engine controlável com apply/save/reload em runtime.
- `src/main/java/org/example/hk/ui/`: interface gráfica Swing.
- `src/main/java/org/example/hk/core|input|win32|config|model|audio|util/`: núcleo.

## Convenções

- Tecla física: evento real do teclado capturado pelo hook.
- Tecla sintética / injetada: evento gerado pelo programa via `SendInput`.
- Modo turbo: estado em que as repetições sintéticas estão ativas.
- ARMED / DISARMED: estado global de ativação controlado pela GUI ou pela tecla de toggle.
- Blacklist: lista de teclas que não entram no modo turbo, exceto regras de combo.
