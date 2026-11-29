# 05 — Riscos

| # | Risco | Impacto | Mitigação |
| --- | --- | --- | --- |
| R1 | Intervalo de 5 ms pode ser mais rápido que o polling do jogo (60–144 Hz, 7–16 ms por frame) | O jogo pode ver a tecla como segura o tempo todo e não ganhar velocidade | Manter taxa configurável; validar no jogo e comparar com 50 ms; documentar no plano de testes |
| R2 | Anti-cheat pode detectar input injetado mesmo em jogos sem anti-cheat conhecido | Bloqueio ou banimento | Aviso explícito na spec; nenhuma tentativa de evasão; `SendInput` é userland e indistinguível apenas para apps comuns |
| R3 | Granularidade padrão do timer do Windows (~15,6 ms) | Taxa efetiva cai de 200/s para ~60/s | `timeBeginPeriod(1)` na inicialização e `timeEndPeriod(1)` no shutdown |
| R4 | Eventos sintéticos podem alimentar o hook e criar loop | Duplicação exponencial de repetições | Descartar eventos com `LLKHF_INJECTED`; callback apenas enfileira |
| R5 | Repetição automática do Windows gera múltiplos `down` | Vários repetidores para a mesma tecla | Estado por tecla: `down` em `HELD` é ignorado |
| R6 | Tecla pode ficar travada ao sair | Jogo continua recebendo `down` após o programa fechar | No shutdown, cancelar gerações e enviar `up` para teclas pendentes; remover hook |
| R7 | Hook de baixo nível tem limite de tempo de execução | Sistema pode remover o hook | Callback mínimo: traduzir evento e enfileirar; sem I/O ou injeção dentro dele |
| R8 | Scan codes e teclas estendidas variam por layout | Tecla errada ou sem efeito | Usar scan code do hook, `KEYEVENTF_EXTENDEDKEY` quando aplicável e `MapVirtualKey` como fallback |
| R9 | `F8` pode ser usada pelo jogo | Efeito colateral indesejado | Tecla de toggle configurável; `F8` não é bloqueada, apenas observada |
| R10 | Múltiplas teclas seguradas aumentam carga | Mais threads e chamadas `SendInput` | Pool limitado; uma tarefa por tecla; documentar limite padrão de 4 simultâneas |
| R11 | Jogo exige execução como administrador enquanto o HK não | Hook pode não capturar eventos | HK exige admin: checa elevação, relança com UAC e não opera sem privilégio |
| R12 | Input verdadeiramente idêntico ao hardware é impossível em modo usuário | Expectativa de realismo não atendida | `InputSink` permite evolução futura para driver/HID; v1 usa `SendInput` com scan codes e jitter |
| R13 | UAC negado ou relaunch falha | App não inicia | Mensagem clara, sair com erro, não operar sem admin |
| R14 | Aplicar config em runtime altera scheduler | Repetições ativas interrompidas ao mudar `max.concurrent.keys` | Reinício seguro do controller com `stopAll`; avisar na GUI |
| R15 | UI/engine em threads diferentes | Estado inconsistente ou travamento | Config imutável + AtomicReference; updates Swing na EDT |

## Riscos fora do escopo

- **Driver kernel-mode**: pode criar dispositivo teclado virtual indistinguível do real, mas exige assinatura de driver e instalação privilegiada.
- **Dispositivo HID (Arduino/Teensy)**: gera eventos no nível de hardware; exigiria firmware e comunicação serial, além de aceitação pelo anti-cheat.
- **Evasão de anti-cheat**: não será implementada nem documentada como técnica.

## Aceitação de risco

Aceito com R1 e R2 presentes, desde que:

1. A taxa seja configurável sem recompilação.
2. O spec e o README deixem claro que o HK não burla anti-cheat.
3. O plano de testes inclua comparação entre 5 ms e 50 ms no jogo alvo.
4. O app não opere sem elevação de administrador.
