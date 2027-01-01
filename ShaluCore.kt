package com.shalu.assistant.core

enum class LeadStatus { HOT, WARM, COLD }

data class RealEstateLead(
    val name: String,
    val phone: String,
    val budget: String,
    val location: String,
    val status: LeadStatus
)

data class PendingAction(
    val id: String,
    val platform: String,
    val summary: String,
    val draftMessage: String
)

data class AuditEntry(
    val timestampMs: Long,
    val action: String,
    val approved: Boolean
)

object ShaluCore {
    var killSwitchActive: Boolean = false
    val auditLog = mutableListOf<AuditEntry>()

    val sampleLeads = listOf(
        RealEstateLead("Karthik", "+91 98765 43210", "45 Lakhs", "Trichy West", LeadStatus.HOT),
        RealEstateLead("Priya", "+91 91234 56789", "32 Lakhs", "Srirangam", LeadStatus.WARM)
    )

    val pendingActions = listOf(
        PendingAction(
            id = "act_1",
            platform = "WhatsApp",
            summary = "Share Trichy West 2BHK site brochure with Karthik",
            draftMessage = "Vanakkam Karthik! Trichy West site brochure & location pin attached."
        ),
        PendingAction(
            id = "act_2",
            platform = "Instagram Ad Draft",
            summary = "Draft-only ad for weekend plot visit (Budget cap: ₹500/day)",
            draftMessage = "Dream plot in Trichy West! Book your free weekend site visit today."
        )
    )

    fun greet(): String =
        "Vanakkam da! Naan Shalu. Un approvals, site leads & reminders ready-ah irukku."

    fun logDecision(action: String, approved: Boolean) {
        auditLog.add(AuditEntry(System.currentTimeMillis(), action, approved))
    }
}
