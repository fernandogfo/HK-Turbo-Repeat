# Especificação — HK Turbo-Repeat

Status: aprovado para implementação (modo build).

## Objetivo

Especificar a primeira versão de um programa Windows que repete automaticamente a tecla física que está sendo segurada, em jogos, com o input o mais próximo possível de um teclado real dentro das limitações do modo usuário.

## Índice

- [01 — Visão geral](01-visao-geral.md)
- [02 — Comportamento](02-comportamento.md)
- [03 — Arquitetura](03-arquitetura.md)
- [04 — Configuração](04-configuracao.md)
- [05 — Riscos](05-riscos.md)
- [06 — Plano de testes](06-plano-de-testes.md)
- [07 — Decisões registradas](07-decisoes.md)

## Premissas fixadas

- Windows, JDK 26 e Maven (projeto já existente na raiz).
- Jogos sem anti-cheat conhecido; o risco de detecção permanece registrado em `05-riscos.md`.
- Ativação por `F8`; a própria `F8` nunca é repetida.
- Intervalo padrão de 5 ms por repetição, configurável; jitter absoluto de ±1 ms.
- Teclas excluídas por padrão: `F8`, `CTRL`, `SHIFT`, `ALT`, `WIN`, `TAB`, `W`, `A`, `S`, `D`, `SPACE`.
- Exceção de combo: `D` repete quando um modificador está segurado (por exemplo, `CTRL + D`), mas não repete sozinho.
- `repeat.keys` permite restringir o turbo a uma lista específica de teclas; vazio significa todas as não excluídas.
- Input via `SendInput` com scan codes; a interface `InputSink` reserva espaço para uma implementação HID/driver no futuro.
- Nível de hardware real exige driver kernel ou dispositivo HID e fica fora da v1.

## Estado da implementação

A v1 já está implementada no projeto:

- `pom.xml`: JNA 5.17.0, JAR executável com shade, `exec:java`.
- `config/hk.properties`: configuração padrão.
- `src/main/java/org/example/Main.java`: ponto de entrada existente, agora delega para o HK.
- `src/main/java/org/example/hk/`: aplicação, core, input, win32, config, model e util.

Validação feita: `mvn package` e inicialização do JAR com hook instalado e timer ajustado.

## Convenções

- Tecla física: evento real do teclado capturado pelo hook.
- Tecla sintética / injetada: evento gerado pelo programa via `SendInput`.
- Modo turbo: estado em que as repetições sintéticas estão ativas.
- ARMED / DISARMED: estado global de ativação controlado por `F8`.
- Blacklist: lista de teclas que não entram no modo turbo.
