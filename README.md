# Orçamento por Voz

API REST de orçamento pessoal para o desafio de Spring AI da DIO. Aceita comandos em português por texto ou por arquivo de áudio e registra receitas e despesas em reais. O lançamento é um registro local de orçamento.

## Minha evolução

Adicionei um resumo mensal com receitas, despesas e saldo. A mesma consulta está disponível por HTTP e como ferramenta do assistente. O SQL soma apenas os lançamentos do mês selecionado e usa valores decimais de duas casas. Meses sem movimentos retornam zero.

## Como funciona

1. A API recebe um comando de texto ou transcreve o áudio com Whisper.
2. O ChatClient interpreta o comando e pode chamar `registrarTransacao` ou `consultarResumo`.
3. O serviço Java valida os dados e consulta ou grava no H2 via Spring JDBC.
4. A API retorna a transcrição e a resposta em JSON. Um endpoint separado pode converter a resposta em MP3, permitindo repetir a síntese sem repetir o lançamento.

Tecnologias: Java 21, Maven, Spring Boot, Spring AI, OpenAI, Spring JDBC, H2 e JUnit 5.

## Executar

Instale Java 21 e Maven 3.9+. Execute os comandos na raiz do projeto. A API fica em `http://127.0.0.1:8080` e o banco local é criado em `data/`.

Para testar as rotas de orçamento sem credenciais:

```powershell
mvn spring-boot:run '-Dspring-boot.run.profiles=local'
```

Para ativar texto, transcrição e síntese de voz, pare a execução anterior e defina sua chave na sessão do terminal:

```powershell
$env:SPRING_AI_OPENAI_API_KEY = 'sua-chave'
mvn spring-boot:run
```

Os comandos e áudios de demonstração são enviados à OpenAI. Use dados fictícios nos exemplos e mantenha a chave fora dos arquivos do projeto.

## Testar o orçamento sem chave

```powershell
$api = 'http://127.0.0.1:8080/api'
Invoke-RestMethod "$api/transacoes" -Method Post -ContentType 'application/json' -Body '{"tipo":"RECEITA","descricao":"Freelance","valor":500.00,"data":"2026-12-01"}'
Invoke-RestMethod "$api/transacoes" -Method Post -ContentType 'application/json' -Body '{"tipo":"DESPESA","descricao":"Mercado","valor":75.50,"data":"2026-12-05"}'
Invoke-RestMethod "$api/transacoes?mes=2026-12"
Invoke-RestMethod "$api/transacoes/resumo?mes=2026-12"
```

Em um banco vazio, a resposta do resumo tem receitas de R$ 500,00, despesas de R$ 75,50 e saldo de R$ 424,50. Um valor negativo deve retornar HTTP 400.

## Testar o fluxo com áudio

Grave um arquivo `comando.mp3` dizendo “Registre uma despesa de 35 reais com transporte em 8 de dezembro de 2026”. Execute com a integração da OpenAI ativa:

```powershell
$api = 'http://127.0.0.1:8080/api'
$envio = curl.exe --fail-with-body -sS -F 'arquivo=@comando.mp3' "$api/assistente/audio"
$resposta = $envio | ConvertFrom-Json
$resposta
Invoke-RestMethod "$api/transacoes/resumo?mes=2026-12"

$voz = @{ texto = $resposta.resposta } | ConvertTo-Json -Compress
Invoke-WebRequest "$api/assistente/voz" -Method Post -ContentType 'application/json; charset=utf-8' -Body $voz -OutFile resposta.mp3

$consulta = @{ texto = 'Qual foi o resumo de dezembro de 2026?' } | ConvertTo-Json -Compress
Invoke-RestMethod "$api/assistente/texto" -Method Post -ContentType 'application/json; charset=utf-8' -Body $consulta
```

Confira o ID do novo registro no JSON e abra o arquivo `resposta.mp3`. Cada novo envio de um comando de lançamento pode gravar uma nova transação.

## Testes automatizados

```powershell
mvn test
```

Os testes de integração usam H2 em memória e o perfil local. Cobrem a soma mensal, a separação entre meses e a rejeição de valores inválidos.

## Aprendizados

O Tool Calling conecta o modelo às operações já disponíveis no backend. A IA interpreta o comando, enquanto o Java valida os argumentos e executa a aplicação. O resumo mensal mostra como reaproveitar a mesma regra por HTTP e por voz e manter o cálculo financeiro no banco.

## Referência

Implementação própria inspirada no [projeto final de Spring AI da DIO, apresentado por Thiago Poiani](https://github.com/digitalinnovationone/dio-spring-boot-learning-track/blob/main/05-spring-ai/README.md).
