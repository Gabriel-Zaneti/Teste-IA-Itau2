package dio.budgeting.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class DomainModel {

    // Strong Typed Identifier (DDD)
    public record TransactionId(UUID value) {
        public TransactionId {
            Objects.requireNonNull(value, "O ID da transacao nao pode ser nulo.");
        }

        public static TransactionId generate() {
            return new TransactionId(UUID.randomUUID());
        }
    }

    public enum TransactionType {
        INCOME,
        EXPENSE
    }

    // Entidade de Dominio com validacao de invariantes
    public static class Transaction {
        private final TransactionId id;
        private final String description;
        private final BigDecimal amount;
        private final TransactionType type;
        private final String category;
        private final LocalDateTime createdAt;

        public Transaction(TransactionId id, String description, BigDecimal amount,
                           TransactionType type, String category, LocalDateTime createdAt) {
            if (description == null || description.isBlank()) {
                throw new IllegalArgumentException("A descricao da transacao e obrigatoria.");
            }
            if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("O valor da transacao deve ser maior que zero.");
            }
            if (type == null) {
                throw new IllegalArgumentException("O tipo da transacao (INCOME/EXPENSE) e obrigatorio.");
            }

            this.id = (id != null) ? id : TransactionId.generate();
            this.description = description.trim();
            this.amount = amount;
            this.type = type;
            this.category = (category == null || category.isBlank()) ? "Geral" : category.trim();
            this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
        }

        public static Transaction create(String description, BigDecimal amount, TransactionType type, String category) {
            return new Transaction(TransactionId.generate(), description, amount, type, category, LocalDateTime.now());
        }

        public TransactionId getId() { return id; }
        public String getDescription() { return description; }
        public BigDecimal getAmount() { return amount; }
        public TransactionType getType() { return type; }
        public String getCategory() { return category; }
        public LocalDateTime getCreatedAt() { return createdAt; }
    }

    // Contrato do Repositorio na camada de Dominio (DDD)
    public interface TransactionRepository {
        Transaction save(Transaction transaction);
        List<Transaction> findAll();
        List<Transaction> findByCategoryIgnoreCase(String category);
    }
}
