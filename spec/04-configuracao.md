# 04 — Configuração

## Arquivo

Local padrão: `Documents\HK-Turbo-Repeat\hk.properties` (criado automaticamente). Para compatibilidade, se existir `config\hk.properties` no diretório de execução, ele tem prioridade. A GUI pode aplicar e salvar configurações; o arquivo é reescrito com `Properties.store` (comentários/ordem podem ser perdidos). Se o arquivo não existir, a aplicação usa os valores abaixo e continua funcionando.

```properties
# Hotkey que liga/desliga o modo turbo
toggle.key=F8

# Teclas que não devem ser repetidas (separadas por vírgula)
excluded.keys=F8,CTRL,SHIFT,ALT,WIN,TAB,W,A,S,D,SPACE

# Intervalo entre ciclos, em milissegundos
interval.ms=5

# Duração do key down sintético, em milissegundos
hold.ms=2

# Variação absoluta aplicada ao intervalo, em milissegundos
jitter.ms=1

# Log de eventos relevantes (false para silencioso)
log.enabled=false

# Som ao ativar/desativar o turbo
sound.enabled=true

# Numero maximo de teclas repetidas simultaneamente
max.concurrent.keys=4

# Teclas excluidas que podem repetir enquanto um modificador estiver segurado
modifier.combo.keys=D

# Teclas permitidas para repetir. Vazio = todas as nao excluidas.
repeat.keys=1,2,3,4,5,6,Q,E,R,T,F,C,V,G,H,NUM 7,NUM 8,NUM 5,NUM 4,D
```

## Regras de validação

- `interval.ms` deve ser inteiro ≥ 1.
- `hold.ms` deve ser inteiro ≥ 1 e menor que `interval.ms` após descontar o jitter.
- `jitter.ms` deve ser inteiro ≥ 0; o intervalo efetivo nunca fica abaixo de 1 ms.
- `toggle.key` deve ser um nome reconhecido (por exemplo `F8`, `F9`, `INSERT`) e é sempre adicionada à blacklist, mesmo que não apareça em `excluded.keys`.
- `max.concurrent.keys` deve ser inteiro entre 1 e 32.
- `modifier.combo.keys` define quais teclas da blacklist podem repetir com modificador; valores desconhecidos são ignorados com aviso.
- `repeat.keys` restringe o turbo às teclas listadas. Lista vazia mantém o comportamento de repetir todas as teclas não excluídas. Uma tecla da blacklist só repete se também estiver em `repeat.keys` e, quando aplicável, em `modifier.combo.keys`.
- Nomes de teclas aceitos: `A`–`Z`, `0`–`9`, `F1`–`F12`, `CTRL`, `SHIFT`, `ALT`, `WIN`, `SPACE`, `ENTER`, `TAB`, `ESC`, `INSERT`, `DELETE`, `HOME`, `END`, `PAGEUP`, `PAGEDOWN`, `UP`, `DOWN`, `LEFT`, `RIGHT` e teclado numérico `NUM0`–`NUM9` (também aceito como `NUM 7`, `NUMPAD7` ou `NUMPAD 7`).
- Valores inválidos são ignorados com aviso no log e substituídos pelo padrão; a aplicação não aborta por configuração parcialmente inválida.

## Exemplos

Turbo mais lento, para jogos com polling baixo:

```properties
interval.ms=50
hold.ms=20
jitter.ms=5
```

Sem jitter, para medições determinísticas:

```properties
jitter.ms=0
```

Outra tecla de toggle (a antiga `F8` pode voltar a ser repetida se removida da blacklist):

```properties
toggle.key=F9
excluded.keys=F9,CTRL,SHIFT,ALT,WIN,TAB,W,A,S,D,SPACE
```

## Build e execução

Pré-requisito: JDK 26 instalado e `mvn` disponível.

```powershell
mvn package
java -jar target\hotkey-1.0-SNAPSHOT.jar
```

No Java 26, o JNA emite um aviso de acesso nativo. Para evitá-lo e manter compatibilidade com versões futuras, execute com:

```powershell
java --enable-native-access=ALL-UNNAMED -jar target\hotkey-1.0-SNAPSHOT.jar
```

Alternativa sem gerar JAR executável:

```powershell
mvn exec:java -Dexec.mainClass=org.example.Main
```

O programa roda em console e termina com `Ctrl+C`. O estado do turbo é volátil: ao reiniciar, começa em `DISARMED`.

## Observações

- A resolução de timer é ajustada automaticamente; não há chave de configuração para isso.
- `jitter.ms` tem padrão 1 ms e é preservado ao salvar pela GUI, mesmo sem campo na interface.
- Alterar pela GUI pode aplicar em tempo real; alterar `max.concurrent.keys` reinicia o controller de repetição com segurança.
- Alterar o arquivo manualmente pode exigir recarregar/reiniciar, conforme o modo de uso.
- O arquivo de configuração pode ser criado/sobrescrito pela GUI ao salvar.
