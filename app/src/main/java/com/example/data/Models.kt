package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

enum class Modality(val label: String) {
    MUSCULACAO("Musculação"),
    FUNCIONAL("Funcional"),
    CROSS("Cross"),
    PILATES("Pilates"),
    PERSONAL("Personal"),
    LUTAS("Lutas");

    companion object {
        fun fromRaw(raw: String): Modality =
            entries.firstOrNull { it.name == raw } ?: MUSCULACAO
    }
}

enum class StudentStatus(val label: String) {
    ATIVO("Ativo"),
    PENDENTE("Pendente"),
    SUSPENSO("Suspenso"),
    INATIVO("Inativo");

    companion object {
        fun fromRaw(raw: String): StudentStatus =
            entries.firstOrNull { it.name == raw } ?: ATIVO
    }
}

enum class DayOfWeekBr(val label: String, val fullName: String) {
    SEG("Seg", "Segunda"),
    TER("Ter", "Terça"),
    QUA("Qua", "Quarta"),
    QUI("Qui", "Quinta"),
    SEX("Sex", "Sexta"),
    SAB("Sáb", "Sábado"),
    DOM("Dom", "Domingo");

    companion object {
        fun fromRaw(raw: String): DayOfWeekBr =
            entries.firstOrNull { it.name == raw } ?: SEG
    }
}

enum class TransactionCategory(val label: String) {
    MENSALIDADE("Mensalidade"),
    PLANO("Plano"),
    COMANDA("Comanda"),
    AVALIACAO("Avaliação"),
    DESPESA_FIXA("Despesa Fixa"),
    FOLHA("Folha / Professores"),
    MANUTENCAO("Manutenção"),
    EQUIPAMENTO("Equipamento"),
    OUTRO("Outro");

    companion object {
        fun fromRaw(raw: String): TransactionCategory =
            entries.firstOrNull { it.name == raw } ?: MENSALIDADE
    }
}

enum class TransactionType(val label: String) {
    RECEITA("Receita"),
    DESPESA("Despesa");

    companion object {
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.name == raw } ?: RECEITA
    }
}

enum class TransactionStatus(val label: String) {
    PAGO("Pago"),
    PENDENTE("Pendente");

    companion object {
        fun fromRaw(raw: String): TransactionStatus =
            entries.firstOrNull { it.name == raw } ?: PAGO
    }
}

enum class PaymentMethod(val label: String) {
    PIX("Pix"),
    CARTAO("Cartão"),
    DINHEIRO("Dinheiro"),
    BOLETO("Boleto");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: PIX
    }
}

enum class ComandaStatus(val label: String) {
    ABERTA("Aberta"),
    FECHADA("Fechada");

    companion object {
        fun fromRaw(raw: String): ComandaStatus =
            entries.firstOrNull { it.name == raw } ?: ABERTA
    }
}

enum class WorkoutModality(val label: String) {
    HIPERTROFIA("Hipertrofia"),
    FUNCIONAL("Funcional"),
    WOD("WOD"),
    REABILITACAO("Reabilitação"),
    HIIT("HIIT");

    companion object {
        fun fromRaw(raw: String): WorkoutModality =
            entries.firstOrNull { it.name == raw } ?: HIPERTROFIA
    }
}

enum class WorkoutLevel(val label: String) {
    INICIANTE("Iniciante"),
    INTERMEDIARIO("Intermediário"),
    AVANCADO("Avançado");

    companion object {
        fun fromRaw(raw: String): WorkoutLevel =
            entries.firstOrNull { it.name == raw } ?: INTERMEDIARIO
    }
}

const val MASTER_ADMIN_EMAIL = "rafaelkamp@gmail.com"

enum class UserRole(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    ADMIN_TOTAL(
        label = "Administrador Total",
        shortLabel = "Admin Total",
        description = "Acesso completo a todos os módulos, financeiro, relatórios e gestão de usuários."
    ),
    ADMIN_SEM_FINANCEIRO(
        label = "Administrativo (Sem Financeiro)",
        shortLabel = "Admin Operacional",
        description = "Acesso completo a alunos, agenda e treinos, com bloqueio total do módulo financeiro."
    ),
    PROFESSOR(
        label = "Professores e Profissionais",
        shortLabel = "Professor / Prof.",
        description = "Gerencia turmas, capacidade, check-in, prescrição de treinos e avaliações físicas."
    ),
    ALUNO(
        label = "Aluno",
        shortLabel = "Aluno",
        description = "Reserva vagas em aulas, acompanha seus treinos, avaliações e frequência."
    );

    val canAccessFinance: Boolean get() = this == ADMIN_TOTAL
    val canManageUsers: Boolean get() = this == ADMIN_TOTAL
    val canViewStudents: Boolean get() = this != ALUNO
    val canEditStudents: Boolean get() = this == ADMIN_TOTAL || this == ADMIN_SEM_FINANCEIRO
    val canManageSchedule: Boolean get() = this != ALUNO
    val canEditWorkouts: Boolean get() = this != ALUNO

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name == raw } ?: ALUNO
    }
}

@Keep
@IgnoreExtraProperties
data class StudioUser(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.ALUNO.name,
    val active: Boolean = true,
    val studioOwnerUid: String = "",
    val linkedStudentName: String = "",
    val createdByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ResolvedSession(
    val currentUid: String,
    val currentEmail: String,
    val displayName: String,
    val workspaceOwnerUid: String,
    val role: UserRole,
    val linkedStudentName: String = "",
    val isMasterAdmin: Boolean = false,
    val isActive: Boolean = true
)

enum class ClassStatus(val label: String) {
    AGENDADA("Agendada"),
    EM_ANDAMENTO("Em andamento"),
    CONCLUIDA("Concluída"),
    CANCELADA("Cancelada");

    companion object {
        fun fromRaw(raw: String): ClassStatus =
            entries.firstOrNull { it.name == raw } ?: AGENDADA
    }
}

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val modality: String = Modality.MUSCULACAO.name,
    val planName: String = "Plano Mensal",
    val monthlyFeeCents: Long = 0L,
    val status: String = StudentStatus.ATIVO.name,
    val dueDay: Long = 10L,
    val checkInsCount: Long = 0L,
    val notes: String = "",
    val enrollmentCode: String = "",
    val enrollmentDate: String = "",
    val cpf: String = "",
    val birthDate: String = "",
    val address: String = "",
    val emergencyContact: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GymClass(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val modality: String = Modality.FUNCIONAL.name,
    val instructor: String = "",
    val dayOfWeek: String = DayOfWeekBr.SEG.name,
    val timeSlot: String = "07:00",
    val room: String = "Arena Principal",
    val wodDescription: String = "",
    val enrolledCount: Long = 0L,
    val maxCapacity: Long = 16L,
    val reservedStudentNames: List<String> = emptyList(),
    val waitlistStudentNames: List<String> = emptyList(),
    val classStatus: String = ClassStatus.AGENDADA.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = TransactionCategory.MENSALIDADE.name,
    val type: String = TransactionType.RECEITA.name,
    val amountCents: Long = 0L,
    val status: String = TransactionStatus.PAGO.name,
    val paymentMethod: String = PaymentMethod.PIX.name,
    val studentName: String = "",
    val dueDate: String = "",
    val competenceMonth: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Comanda(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val itemsSummary: String = "",
    val itemsCount: Long = 1L,
    val totalCents: Long = 0L,
    val status: String = ComandaStatus.ABERTA.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkoutPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val studentName: String = "",
    val modality: String = WorkoutModality.HIPERTROFIA.name,
    val level: String = WorkoutLevel.INTERMEDIARIO.name,
    val exercisesText: String = "",
    val durationMinutes: Long = 50L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PhysicalAssessment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val weightKg: Double = 70.0,
    val heightCm: Double = 170.0,
    val bodyFatPercent: Double = 18.0,
    val waistCm: Double = 78.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val bmi: Double
        get() {
            val hMeters = (heightCm / 100.0).coerceAtLeast(0.8)
            return weightKg / hMeters.pow(2.0)
        }
}

enum class PartnerServiceType(
    val label: String,
    val shortLabel: String,
    val defaultSpace: String,
    val defaultSharePercent: Long
) {
    MASSOTERAPIA("Massoterapia", "Massoterapia", "Sala Massoterapia", 30L),
    TREINO_FUNCIONAL("Treino Funcional", "Funcional", "Arena Funcional", 30L),
    MUSCULACAO("Musculação", "Musculação", "Salão Musculação", 25L),
    OUTROS("Outros Serviços", "Outros", "Espaço Integrado", 30L);

    companion object {
        fun fromRaw(raw: String): PartnerServiceType =
            entries.firstOrNull { it.name == raw } ?: MASSOTERAPIA
    }
}

enum class PartnerSettlementStatus(val label: String) {
    PENDENTE("Pendente"),
    ACERTADO("Acertado");

    companion object {
        fun fromRaw(raw: String): PartnerSettlementStatus =
            entries.firstOrNull { it.name == raw } ?: PENDENTE
    }
}

@Keep
@IgnoreExtraProperties
data class PartnerServiceAttendance(
    @DocumentId val id: String = "",
    val userId: String = "",
    val providerName: String = "",
    val serviceType: String = PartnerServiceType.MASSOTERAPIA.name,
    val clientName: String = "",
    val serviceDate: String = "",
    val competenceMonth: String = "",
    val timeSlot: String = "",
    val roomOrSpace: String = "",
    val grossAmountCents: Long = 0L,
    val studioSharePercent: Long = 30L,
    val studioFeeCents: Long = 0L,
    val settlementStatus: String = PartnerSettlementStatus.PENDENTE.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val providerNetCents: Long
        get() = (grossAmountCents - studioFeeCents).coerceAtLeast(0L)
}

fun formatCentsBrl(cents: Long): String {
    val format = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))
    return format.format(cents / 100.0)
}

fun parseBrlInputToCents(raw: String): Long? {
    val sanitized = raw.trim()
        .replace("R$", "")
        .replace(" ", "")
        .let { text ->
            if (text.contains(",") && text.contains(".")) {
                text.replace(".", "").replace(",", ".")
            } else {
                text.replace(",", ".")
            }
        }
    val value = sanitized.toDoubleOrNull() ?: return null
    if (value < 0.0) return null
    return (value * 100.0).roundToInt().toLong()
}

fun bmiClassification(bmi: Double): String = when {
    bmi < 18.5 -> "Abaixo do peso"
    bmi < 25.0 -> "Peso adequado"
    bmi < 30.0 -> "Sobrepeso"
    else -> "Obesidade"
}
