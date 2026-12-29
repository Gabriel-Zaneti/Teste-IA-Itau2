# DIO Spring Boot - Projeto Final: API de Orçamento Inteligente com Spring AI

Projeto prático desenvolvido para o desafio final da trilha **Spring Boot + Spring AI (DIO)**, evoluindo uma API de controle financeiro pessoal com **Arquitetura em Camadas (DDD)**, **Tool Calling (`@Tool`)**, **Speech-to-Text (`TranscriptionModel`)** e **Text-to-Speech (`TextToSpeechModel`)**.

---

## O Que o Projeto Faz

A aplicação permite registrar receitas e despesas e consultar o resumo financeiro tanto por **endpoints REST tradicionais** quanto por **linguagem natural (texto ou comando de voz)**:

1. **Entrada Multimodal:** O cliente envia uma mensagem de texto (`POST /api/budget/chat`) ou um arquivo de áudio (`POST /api/budget/voice`).
2. **Transcrição (STT):** Quando recebe áudio, o `OpenAiAudioTranscriptionModel` (Whisper) transcreve a fala em texto.
3. **Interpretação + Tool Calling:** O `ChatClient` entende a intenção do usuário e aciona automaticamente as ferramentas (`@Tool`) ligadas aos casos de uso reais da aplicação.
4. **Regra de Negócio e Persistência:** O domínio valida os invariantes da transação e persiste via Spring Data JPA (H2 em memória).
5. **Resposta em Áudio (TTS):** No fluxo de voz, o `OpenAiAudioSpeechModel` converte a resposta final da IA em um arquivo `.mp3`.

---

## Melhorias Implementadas

Além do fluxo base de registro e listagem de transações, foram adicionadas as seguintes evoluções:

1. **Nova Tool de Resumo Financeiro (`consultarResumoFinanceiro`):** Permite perguntar por voz ou texto o **saldo atual**, **total de receitas**, **total de despesas** e **gastos filtrados por categoria** (ex.: *"Qual é o meu saldo atual e quanto gastei com alimentação?"*).
2. **Validação de Invariantes no Domínio (`DomainModel.Transaction`):** Bloqueia valores nulos, zerados ou negativos e descrições vazias diretamente na entidade de domínio, garantindo que nem a IA nem a API REST quebrem regras de negócio.
3. **Strong Typed Identifiers (`TransactionId`) & DDD:** Isolamento entre `domain`, `application` e `infrastructure`, mantendo o contrato `TransactionRepository` independente do JPA.
4. **System Prompt Otimizado para Voz (TTS):** Instruções no `ChatClient` para respostas curtas, naturais e sem formatação markdown, melhorando a qualidade da leitura em áudio.

---

## Estrutura do Projeto

```text
src/main/java/dio/budgeting/
├── BudgetingApplication.java
├── domain/
│   └── DomainModel.java             # Entidade Transaction, TransactionId, invariantes e contrato Repository
├── application/
│   └── BudgetingUseCases.java       # Casos de uso expostos como @Tool para o Spring AI
└── infrastructure/
    └── InfrastructureAdapters.java  # JPA Adapter, ChatClient Config e RestController (REST + STT/TTS)
```

---

## Tecnologias Utilizadas

* **Java 21** & **Spring Boot 3.4**
* **Spring AI** (`ChatClient`, `@Tool`, `OpenAiAudioTranscriptionModel`, `OpenAiAudioSpeechModel`)
* **Spring Web** & **Spring Data JPA** (Banco H2 em memória)
* **Arquitetura DDD** (*Domain*, *Application*, *Infrastructure*)

---

## Como Executar

1. Configure sua chave da OpenAI como variável de ambiente:
   ```bash
   export OPENAI_API_KEY="sua_chave_aqui"
   ```
2. Execute a aplicação com Maven:
   ```bash
   ./mvnw spring-boot:run
   ```
   *(Ou `mvn spring-boot:run` caso tenha o Maven instalado globalmente).*

---

## Como Testar o Fluxo Principal

### 1. Via Chat com Tool Calling (`POST /api/budget/chat`)
Registrar uma despesa em linguagem natural:
```bash
curl -X POST http://localhost:8080/api/budget/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "Recebi 3500 reais de salario hoje e gastei 85 reais com almoco na categoria Alimentacao"}'
```

Consultar o resumo financeiro pela nova `@Tool`:
```bash
curl -X POST http://localhost:8080/api/budget/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "Qual e o meu saldo atual e quanto gastei com Alimentacao?"}'
```

### 2. Via Comando de Voz Completo (`POST /api/budget/voice`)
```bash
curl -X POST http://localhost:8080/api/budget/voice \
  -F "file=@comando.mp3" \
  --output resposta.mp3
```

### 3. Consulta Direta REST (`GET /api/budget/summary`)
```bash
curl "http://localhost:8080/api/budget/summary?category=Alimentacao"
```

---

## O Que Aprendi Durante o Desafio

* Como integrar modelos de linguagem a regras de negócio reais usando **Tool Calling (`@Tool`)** sem acoplar o domínio ao framework.
* Como estruturar um fluxo multimodal completo (**Áudio → Texto → Tool Calling → Texto → Áudio**) com **Spring AI**.
* A importância de validar invariantes na camada de domínio antes de persistir dados gerados a partir de comandos em linguagem natural.
