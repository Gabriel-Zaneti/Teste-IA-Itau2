package dio.budgeting.application;

import dio.budgeting.domain.DomainModel.Transaction;
import dio.budgeting.domain.DomainModel.TransactionRepository;
import dio.budgeting.domain.DomainModel.TransactionType;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class BudgetingUseCases {

    private final TransactionRepository repository;

    public BudgetingUseCases(TransactionRepository repository) {
        this.repository = repository;
    }

    public record TransactionDTO(String id, String description, BigDecimal amount, String type, String category) {
        public static TransactionDTO from(Transaction t) {
            return new TransactionDTO(
                t.getId().value().toString(),
                t.getDescription(),
                t.getAmount(),
                t.getType().name(),
                t.getCategory()
            );
        }
    }

    public record FinancialSummaryDTO(
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        BigDecimal balance,
        String filteredCategory,
        BigDecimal categoryExpenseTotal
    ) {}

    @Tool(description = "Registra uma nova transacao financeira (receita INCOME ou despesa EXPENSE) com descricao, valor e categoria.")
    public TransactionDTO registrarTransacao(
            @ToolParam(description = "Descricao da transacao, ex: Almoco, Salario, Uber") String description,
            @ToolParam(description = "Valor numerico positivo da transacao, ex: 45.50") BigDecimal amount,
            @ToolParam(description = "Tipo da transacao: INCOME para receita/ganho ou EXPENSE para despesa/gasto") String type,
            @ToolParam(description = "Categoria da transacao, ex: Alimentacao, Transporte, Lazer, Salario") String category) {

        TransactionType parsedType = TransactionType.valueOf(type.trim().toUpperCase());
        Transaction saved = repository.save(Transaction.create(description, amount, parsedType, category));
        return TransactionDTO.from(saved);
    }

    @Tool(description = "Lista todas as transacoes financeiras cadastradas ate o momento.")
    public List<TransactionDTO> listarTransacoes() {
        return repository.findAll().stream().map(TransactionDTO::from).toList();
    }

    @Tool(description = "Consulta o resumo financeiro: total de receitas, total de despesas, saldo atual e gasto opcional por categoria.")
    public FinancialSummaryDTO consultarResumoFinanceiro(
            @ToolParam(description = "Categoria opcional para filtrar despesas (ex: Alimentacao). Deixe vazio para resumo geral.") String category) {

        List<Transaction> all = repository.findAll();

        BigDecimal totalIncome = all.stream()
            .filter(t -> t.getType() == TransactionType.INCOME)
            .map(Transaction::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalExpense = all.stream()
            .filter(t -> t.getType() == TransactionType.EXPENSE)
            .map(Transaction::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal balance = totalIncome.subtract(totalExpense);

        BigDecimal categoryTotal = BigDecimal.ZERO;
        String appliedCategory = "Todas";
        if (category != null && !category.isBlank()) {
            appliedCategory = category.trim();
            categoryTotal = repository.findByCategoryIgnoreCase(appliedCategory).stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        return new FinancialSummaryDTO(totalIncome, totalExpense, balance, appliedCategory, categoryTotal);
    }
}
