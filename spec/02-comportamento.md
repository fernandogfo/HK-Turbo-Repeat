# 02 — Comportamento

## Estados globais

| Estado | Descrição |
| --- | --- |
| `DISARMED` | Estado inicial. Somente a tecla de toggle é observada; nenhuma repetição ocorre. |
| `ARMED` | Modo turbo ativo. Teclas permitidas geram repetições enquanto seguradas. |

A tecla de toggle configurada (`toggle.key`, padrão `F8`) alterna entre os dois estados **apenas na transição de `key down`**; o `key up` não alterna novamente, e a repetição automática do Windows enquanto estiver segurada é ignorada. A GUI também pode armar/desarmar o estado diretamente. Cada alternância produz feedback sonoro curto quando `sound.enabled=true`: tom agudo ao ativar e tom grave ao desativar. A tecla de toggle entra automaticamente na blacklist efetiva, portanto nunca é repetida. Se uma tecla estiver sendo repetida no momento do toggle para `DISARMED`, todos os repetidores ativos são cancelados.

## Estados por tecla

| Estado | Descrição |
| --- | --- |
| `IDLE` | Tecla não está pressionada fisicamente. |
| `HELD` | Tecla está pressionada fisicamente e possui um repetidor ativo, salvo se estiver na blacklist. |

A transição é `IDLE → HELD → IDLE`. Um `down` recebido quando a tecla já está `HELD` é tratado como repetição automática do Windows e **não** inicia um novo repetidor.

## Fluxo de processamento de eventos

1. O hook recebe um evento nativo de teclado.
2. Se o evento estiver marcado como injetado (`LLKHF_INJECTED`), ele é descartado. Isso evita que o próprio `SendInput` alimente o hook e crie um loop.
3. Se a tecla for a de toggle (`F8`), alterna `ARMED`/`DISARMED` e encerra o processamento. A tecla não é repetida.
4. Se o estado global for `DISARMED`, o evento é ignorado.
5. Se a tecla estiver na blacklist, atualiza-se apenas o estado físico `IDLE`/`HELD` dela. Nenhum repetidor é iniciado. Isso permite que `CTRL` físico continue ativo em combinações como `CTRL + 1`.
6. Para `down` de uma tecla permitida em `IDLE`: marca `HELD`, cria um novo `generationId` e inicia o repetidor.
7. Para `down` de uma tecla permitida em `HELD`: ignora (repetição automática do Windows).
8. Para `up` físico de qualquer tecla rastreada: marca `IDLE` e cancela o `generationId` ativo daquela tecla.

## Ciclo de repetição

Cada repetidor executa, enquanto não cancelado:

1. Envia `key down` sintético com o scan code da tecla.
2. Aguarda `hold.ms` (padrão: 2 ms).
3. Envia `key up` sintético com o mesmo scan code.
4. Calcula o próximo intervalo: `interval.ms + random(-jitter.ms, +jitter.ms)`, limitado ao mínimo de 1 ms.
5. Aguarda esse intervalo e repete.

Antes de cada envio, o repetidor verifica se o `generationId` ainda é o atual. Se o `up` físico ou o toggle tiver cancelado a geração, o envio é abortado. Um ciclo já em andamento pode terminar; isso é aceito e documentado.

Valores padrão:

| Parâmetro | Valor |
| --- | --- |
| `interval.ms` | 5 |
| `hold.ms` | 2 |
| `jitter.ms` | 1 |
| Taxa resultante | cerca de 200 ciclos/s |

## Blacklist e modificadores

A blacklist padrão é `F8,CTRL,SHIFT,ALT,WIN,TAB,W,A,S,D,SPACE`. Teclas nela:

- não geram repetidor;
- têm seu estado físico rastreado;
- não são enviadas sinteticamente pelo repetidor de outras teclas.

Assim, ao segurar `CTRL + 1`, o programa injeta apenas o `1`. O Windows combina o `CTRL` físico com o `1` injetado, e o jogo percebe `Ctrl+1`. Isso evita duplicação do modificador e mantém o comportamento normal dele.

Após soltar `CTRL`, `SHIFT`, `ALT` ou `WIN`, o início de um novo repetidor é atrasado em até 50 ms. Isso cobre o caso em que o jogo ainda está processando o `key up` do modificador e poderia interpretar a próxima tecla como parte da combinação anterior.

### Combos com modificador

Teclas em `modifier.combo.keys` (padrão: `D`) são exceções dentro da blacklist: elas repetem **somente enquanto um modificador estiver segurado**. O repetidor injeta apenas a tecla do combo; o modificador continua físico, exatamente como em `CTRL + 1`. Assim, `CTRL + D` gera `Ctrl+D` repetido, enquanto `D` sozinho continua sem turbo.

O combo funciona em qualquer ordem de pressão (`CTRL` antes de `D` ou `D` antes de `CTRL`). Ao soltar o modificador, o repetidor do combo é cancelado imediatamente.

### Lista de permissão

`repeat.keys` define exatamente quais teclas podem entrar no modo turbo. Com a lista vazia, qualquer tecla não excluída repete (comportamento original). Com a lista preenchida, teclas fora dela são ignoradas mesmo estando `ARMED`. Para uma tecla excluída repetir em combo, ela precisa estar simultaneamente em `repeat.keys` e `modifier.combo.keys`.

## Resolução de timer

O timer padrão do Windows tem granularidade em torno de 15,6 ms. Para que intervalos de 5 ms sejam reais, a aplicação chama `timeBeginPeriod(1)` na inicialização e `timeEndPeriod(1)` no encerramento. Sem isso, a taxa efetiva ficaria próxima de 60/s, não 200/s.

## Casos-limite

- **Repetição automática do Windows**: não deve criar repetidores adicionais; o estado `HELD` já cobre isso.
- **Duas teclas seguradas ao mesmo tempo**: cada uma possui seu próprio repetidor e `generationId`.
- **Soltura durante um ciclo**: o ciclo em voo pode concluir; nenhum novo ciclo começa.
- **Toggle para `DISARMED` com teclas seguradas**: todos os repetidores são cancelados.
- **Saída do programa com tecla segurada**: enviar `key up` sintético para toda tecla possivelmente pendente, remover o hook e restaurar o timer.
- **Foco em outro aplicativo**: o hook é global; o comportamento não muda. Isso é intencional para funcionar em jogos em segundo plano ou em janela.
- **Conflito de `F8` com o jogo**: a tecla é observada, não bloqueada. Se o jogo também usar `F8`, pode haver efeito colateral; a tecla de toggle é configurável.
- **Eventos injetados por outros programas**: com `LLKHF_INJECTED` eles são descartados, evitando disparos indevidos.

## Configuração em tempo real

A GUI permite aplicar configuração no engine em execução. `ConfigLoader.save()` grava `config/hk.properties`; o formato `Properties` pode não preservar comentários/ordem.

- `toggle.key`, listas de teclas, `interval.ms`, `hold.ms`, `sound.enabled`, `log.enabled`: aplicam em runtime.
- `jitter.ms`: preservado no arquivo/config; não exposto na GUI. Padrão 1 ms.
- `max.concurrent.keys`: aplicar em runtime reinicia o `RepeatController` com segurança; repetições ativas são interrompidas antes do reinício do scheduler.
- Captura de tecla na GUI ativa modo de captura para evitar que o hook dispare toggle/repetição durante a seleção.

## Registro de eventos

O log é opcional (`log.enabled`). Quando ativado, registra: toggle de estado, `down`/`up` físico aceito, início/fim de repetidor e eventos injetados descartados. Não registra cada ciclo de 5 ms para não gerar volume excessivo.
