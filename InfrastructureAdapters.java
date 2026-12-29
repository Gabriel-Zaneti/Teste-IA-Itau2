package dio.budgeting.infrastructure;

import dio.budgeting.application.BudgetingUseCases;
import dio.budgeting.application.BudgetingUseCases.FinancialSummaryDTO;
import dio.budgeting.application.BudgetingUseCases.TransactionDTO;
import dio.budgeting.domain.DomainModel.Transaction;
import dio.budgeting.domain.DomainModel.TransactionId;
import dio.budgeting.domain.DomainModel.TransactionRepository;
import dio.budgeting.domain.DomainModel.TransactionType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.springframework.ai.audio.transcription.AudioTranscriptionPrompt;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiAudioSpeechModel;
import org.springframework.ai.openai.OpenAiAudioTranscriptionModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Repository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class InfrastructureAdapters {

    // 1. Entidade JPA (Adapter de Persistencia)
    @Entity
    @Table(name = "transactions")
    public static class TransactionJpaEntity {
        @Id
        private UUID id;
        private String description;
        private BigDecimal amount;
        @Enumerated(EnumType.STRING)
        private TransactionType type;
        private String category;
        private LocalDateTime createdAt;

        public TransactionJpaEntity() {}

        public static TransactionJpaEntity fromDomain(Transaction t) {
            TransactionJpaEntity e = new TransactionJpaEntity();
            e.id = t.getId().value();
            e.description = t.getDescription();
            e.amount = t.getAmount();
            e.type = t.getType();
            e.category = t.getCategory();
            e.createdAt = t.getCreatedAt();
            return e;
        }

        public Transaction toDomain() {
            return new Transaction(new TransactionId(id), description, amount, type, category, createdAt);
        }
    }

    public interface SpringDataTransactionJpa extends JpaRepository<TransactionJpaEntity, UUID> {
        List<TransactionJpaEntity> findByCategoryIgnoreCase(String category);
    }

    @Repository
    public static class JpaTransactionRepositoryAdapter implements TransactionRepository {
        private final SpringDataTransactionJpa jpa;

        public JpaTransactionRepositoryAdapter(SpringDataTransactionJpa jpa) {
            this.jpa = jpa;
        }

        @Override
        public Transaction save(Transaction transaction) {
            return jpa.save(TransactionJpaEntity.fromDomain(transaction)).toDomain();
        }

        @Override
        public List<Transaction> findAll() {
            return jpa.findAll().stream().map(TransactionJpaEntity::toDomain).toList();
        }

        @Override
        public List<Transaction> findByCategoryIgnoreCase(String category) {
            return jpa.findByCategoryIgnoreCase(category).stream().map(TransactionJpaEntity::toDomain).toList();
        }
    }

    // 2. Configuracao do ChatClient com System Prompt otimizado para TTS e Tools
    @Configuration
    public static class SpringAiConfig {
        @Bean
        public ChatClient chatClient(ChatClient.Builder builder, BudgetingUseCases tools) {
            return builder
                .defaultSystem("""
                    Voce e um assistente financeiro pessoal inteligente.
                    Responda sempre em portugues, de forma curta, clara e natural, pois sua resposta pode ser convertida em audio.
                    Evite markdown, asteriscos ou listas complexas.
                    Sempre utilize as ferramentas disponiveis para registrar ou consultar transacoes reais.
                    """)
                .defaultTools(tools)
                .build();
        }
    }

    // 3. Controller REST + Endpoints Multimodais (Texto e Voz STT/TTS)
    @RestController
    @RequestMapping("/api/budget")
    public static class BudgetController {
        private final ChatClient chatClient;
        private final BudgetingUseCases useCases;
        private final OpenAiAudioTranscriptionModel transcriptionModel;
        private final OpenAiAudioSpeechModel speechModel;

        public BudgetController(ChatClient chatClient,
                                BudgetingUseCases useCases,
                                OpenAiAudioTranscriptionModel transcriptionModel,
                                OpenAiAudioSpeechModel speechModel) {
            this.chatClient = chatClient;
            this.useCases = useCases;
            this.transcriptionModel = transcriptionModel;
            this.speechModel = speechModel;
        }

        public record ChatRequest(String message) {}
        public record ChatResponse(String reply) {}

        @PostMapping("/chat")
        public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
            String reply = chatClient.prompt()
                .user(request.message())
                .call()
                .content();
            return ResponseEntity.ok(new ChatResponse(reply));
        }

        @PostMapping(value = "/voice", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
        public ResponseEntity<byte[]> voiceCommand(@RequestParam("file") MultipartFile audioFile) {
            String transcribedText = transcriptionModel
                .call(new AudioTranscriptionPrompt(audioFile.getResource()))
                .getResult()
                .getOutput();

            String aiReply = chatClient.prompt()
                .user(transcribedText)
                .call()
                .content();

            byte[] audioResponse = speechModel.call(aiReply);

            return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=resposta.mp3")
                .contentType(MediaType.valueOf("audio/mpeg"))
                .body(audioResponse);
        }

        @GetMapping("/transactions")
        public ResponseEntity<List<TransactionDTO>> getAll() {
            return ResponseEntity.ok(useCases.listarTransacoes());
        }

        @GetMapping("/summary")
        public ResponseEntity<FinancialSummaryDTO> getSummary(@RequestParam(required = false) String category) {
            return ResponseEntity.ok(useCases.consultarResumoFinanceiro(category));
        }
    }
}
