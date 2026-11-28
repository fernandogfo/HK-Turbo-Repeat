# 06 — Plano de testes

## Preparação

- JDK 26 e Maven instalados.
- Windows com resolução de timer padrão (para validar `timeBeginPeriod`).
- Um editor de texto simples para testes básicos e o jogo alvo para testes reais.
- Configuração inicial: valores padrão de `04-configuracao.md`.
- Log habilitado: `log.enabled=true`.

## Casos de teste

| ID | Cenário | Passos | Resultado esperado |
| --- | --- | --- | --- |
| TC01 | Partida em `DISARMED` | Iniciar o programa e segurar `R` | Nenhuma repetição; nenhum log de repetidor |
| TC02 | Toggle | Pressionar `F8`, segurar `R`, soltar, pressionar `F8` de novo | Turbo liga e desliga; `F8` nunca é repetida |
| TC03 | Repetição básica | No jogo, segurar `R` por 1 s | Repetições contínuas; ao soltar, param |
| TC04 | Modificador | Segurar `CTRL` e depois `1`, mantendo ambos | `CTRL` não é repetido; `1` é repetido; jogo recebe `Ctrl+1` |
| TC05 | Blacklist | Segurar `SHIFT`, `ALT`, `WIN`, `TAB`, `W`, `A`, `S`, `D`, `SPACE` individualmente | Nenhuma dessas teclas é repetida |
| TC06 | Auto-repeat do Windows | Segurar uma tecla por 2 s sem soltar | Apenas um repetidor por tecla; sem aceleração dupla |
| TC07 | Soltura durante ciclo | Soltar a tecla logo após o `down` sintético | Nenhum ciclo novo começa; tecla não fica travada |
| TC08 | Duas teclas | Segurar `R` e `E` ao mesmo tempo | Ambas repetem independentemente |
| TC09 | Toggle com tecla segurada | Segurar `R`, pressionar `F8` para desarmar | Repetidor de `R` é cancelado imediatamente |
| TC10 | Jitter | Medir 200 intervalos com log/medição externa | Intervalos entre 4 ms e 6 ms, com média próxima de 5 ms |
| TC11 | Sem loop | Rodar 10 s com turbo ativo | Contador de eventos injetados descartados cresce, mas não há explosão de eventos |
| TC12 | Encerramento limpo | Sair com `Ctrl+C` enquanto `R` está segurada | Nenhuma tecla permanece pressionada no sistema |
| TC13 | Configuração | Mudar `interval.ms` para 50 e reiniciar | Taxa cai para ~20/s sem recompilar |
| TC14 | Taxa no jogo | Comparar 5 ms e 50 ms no jogo alvo | Registrar qual taxa dá resultado perceptível; ajustar config se necessário |
| TC15 | Teclas estendidas | Repetir `UP` e `DELETE` | Movimento/ação corretos; sem tecla estranha |
| TC16 | Combo com excluída | Segurar `CTRL + D`, depois soltar `CTRL` e pressionar `D` sozinho | `Ctrl+D` repete; `D` sozinho não repete |
| TC17 | Lista de permissão | Preencher `repeat.keys=R` e segurar `E` | `E` não repete; `R` repete |

## Critérios de aceite

- TC01 a TC12 e TC15 passam.
- TC10 apresenta média dentro da tolerância de ±1 ms após `timeBeginPeriod(1)`.
- TC13 confirma que a configuração é lida em tempo de execução.
- TC14 é registrado como resultado observacional; se 5 ms não trouxer ganho, o valor padrão pode ser revisado sem alterar a arquitetura.
- Nenhum teste produz tecla travada ou requer reinício do Windows.

## Registro de resultados

Sugestão de coluna de observações: data, jogo/app, taxa configurada, taxa medida, comportamento observado, decisão.

## Testes não automatizados

Todo o comportamento depende de input nativo e de um jogo real; a v1 não inclui testes unitários de integração com Win32. A lógica pura (blacklist, geração de intervalo com jitter, transições de estado) pode receber testes unitários simples se não exigir carregamento de JNA.
