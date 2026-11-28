# 01 — Visão geral

## O que é o HK

HK é um programa que monitora o teclado globalmente. Enquanto uma tecla física estiver pressionada, ele simula ciclos de pressionar e soltar dessa mesma tecla em alta velocidade. Chamamos esse comportamento de **modo turbo**.

Exemplo: ao segurar `R`, o programa envia `R down` + `R up` repetidamente a cada 5 ms, com pequena variação de tempo, até que o usuário solte `R`.

## Objetivo

Oferecer repetição automática de teclas em jogos com o menor atraso possível e com sinal de input indistinguível de um teclado comum para a maioria dos aplicativos, sem exigir driver ou dispositivo adicional na v1.

## Escopo da v1

- Hook global de teclado no Windows (`WH_KEYBOARD_LL`).
- Hotkey `F8` para ligar e desligar o modo turbo.
- Lista configurável de teclas excluídas, com padrão `F8,CTRL,SHIFT,ALT,WIN,TAB,W,A,S,D,SPACE`.
- Repetidor por tecla com intervalo de 5 ms, duração de pressão de 2 ms e jitter de ±1 ms.
- Injeção via `SendInput` usando scan codes, com filtro de eventos injetados.
- Configuração em arquivo `.properties`.
- Execução em console, sem interface gráfica.
- Encerramento limpo: remover hook, restaurar resolução de timer e liberar teclas pendentes.

## Fora de escopo

- Sequências de teclas, macros com múltiplos passos ou delays entre teclas diferentes.
- Interface gráfica, ícone na bandeja ou configuração em tempo real por UI.
- Driver kernel-mode, filtro ou dispositivo HID.
- Linux e macOS.
- Tentativa de burlar anti-cheat.

## Definições

| Termo | Significado |
| --- | --- |
| HK | Programa de turbo-repeat descrito nesta especificação |
| Modo turbo | Estado em que uma tecla segurada gera repetições sintéticas |
| ARMED | Estado global em que o turbo está ativo |
| DISARMED | Estado global em que apenas a hotkey de toggle é observada |
| Blacklist | Teclas que nunca são repetidas, mas cujo estado físico é rastreado |
| Scan code | Código de varredura do teclado, mais próximo do sinal físico que o código virtual |
| Evento injetado | Evento criado pelo próprio programa, marcado com `LLKHF_INJECTED` |

## Critérios de sucesso

1. `F8` alterna o modo sem ser repetida.
2. Uma tecla comum segurada gera repetições enquanto estiver pressionada.
3. Modificadores da blacklist não são repetidos, mas continuam funcionando em combinações como `CTRL + 1`.
4. Soltar a tecla interrompe as repetições imediatamente.
5. Não há loop de eventos: os eventos sintéticos são descartados pelo hook.
6. O intervalo real medido fica próximo de 5 ms ±1 ms no Windows.
7. O programa encerra sem deixar tecla travada.
8. A taxa é alterável por arquivo de configuração sem recompilar.
