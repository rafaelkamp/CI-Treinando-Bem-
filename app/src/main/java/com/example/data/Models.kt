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
